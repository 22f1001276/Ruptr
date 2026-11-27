package com.ruptr.app.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.Display
import androidx.annotation.RequiresApi
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Screen Guard: looks at what is actually on screen, so explicit video or images are caught
 * even when no search, address or keyword led to them (feeds, links from chats, recommendations).
 *
 * Opt-in. While it is on, a screenshot is taken every few seconds in the foreground app, scored
 * by the on-device model, and released at once. No frame is written to storage, logged or sent
 * anywhere. Windows an app marks as secure (private tabs, banking, protected video) arrive
 * black, and the home screen, system surfaces and RUPTR itself are never sampled.
 */
@RequiresApi(Build.VERSION_CODES.R)
internal class ScreenGuard(
    private val service: AccessibilityService,
    private val onExplicitContent: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val policy = ScreenGuardPolicy()
    private val inFlight = AtomicBoolean(false)
    private val powerManager = service.getSystemService(PowerManager::class.java)
    private val homePackages: Set<String> by lazy(::resolveHomePackages)

    /** Touched only on the worker thread. */
    private var classifier: ScreenContentClassifier? = null
    private var classifierLoadAttempted = false
    private var lastSignature = 0L
    private var hasLastFrame = false

    private var tickScheduled = false
    private val modelBundled: Boolean by lazy { ScreenContentClassifier.isModelBundled(service) }

    /** Set when the bundled file turned out not to be a usable model; sampling then stops. */
    @Volatile
    private var modelUnusable = false

    @Volatile
    private var stopped = false

    private val tick = Runnable {
        tickScheduled = false
        sample()
    }

    /**
     * Called for every accessibility event. Sampling starts when something happens on screen and
     * keeps itself going while an eligible app stays in front, which covers a full-screen video
     * that produces no further events.
     */
    fun onScreenActivity() {
        if (stopped || tickScheduled || modelUnusable || !modelBundled) return
        if (!ProtectionPreferences.screenGuardEnabled(service)) return
        schedule(FIRST_SAMPLE_DELAY_MS)
    }

    fun stop() {
        stopped = true
        main.removeCallbacks(tick)
        tickScheduled = false
        worker.execute {
            classifier?.close()
            classifier = null
        }
        worker.shutdown()
    }

    private fun schedule(delayMs: Long) {
        if (stopped || tickScheduled) return
        tickScheduled = true
        main.postDelayed(tick, delayMs)
    }

    private fun sample() {
        if (stopped || modelUnusable || !ProtectionPreferences.screenGuardEnabled(service)) return
        if (powerManager?.isInteractive == false) return
        val packageName = foregroundPackage() ?: return
        if (
            ScreenGuardPolicy.isExcludedPackage(packageName, service.packageName, homePackages) ||
            SafeApps.isSafe(service, packageName)
        ) {
            policy.reset()
            return
        }
        // Keep sampling for as long as this app stays in front.
        schedule(SAMPLE_INTERVAL_MS)
        if (!inFlight.compareAndSet(false, true)) return

        runCatching {
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                worker,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                        try {
                            // Null when the screen has not changed: the same frame is not new evidence.
                            val scores = score(screenshot)
                            if (scores != null) main.post { onScore(packageName, scores.first, scores.second) }
                        } catch (error: Throwable) {
                            Log.w(TAG, "Screen Guard could not score a frame", error)
                        } finally {
                            inFlight.set(false)
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        inFlight.set(false)
                    }
                },
            )
        }.onFailure { inFlight.set(false) }
    }

    /**
     * Worker thread. Scores the whole screen and its centred square, or returns null when the
     * screen is unchanged since the last frame. Every bitmap and the buffer are released first.
     */
    private fun score(screenshot: AccessibilityService.ScreenshotResult): Pair<Float, Float>? {
        val buffer = screenshot.hardwareBuffer
        try {
            val model = loadClassifier() ?: return null
            val hardware = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace) ?: return null
            val frame = hardware.copy(Bitmap.Config.ARGB_8888, false)
            hardware.recycle()
            frame ?: return null
            try {
                val whole = pixelsOf(frame, 0, 0, frame.width, frame.height)
                val signature = FrameSignature.of(whole, INPUT_SIZE, INPUT_SIZE)
                // A paused video or still page is the same evidence again, not a new frame.
                if (hasLastFrame && signature == lastSignature) return null
                lastSignature = signature
                hasLastFrame = true

                val wholeScore = model.explicitScore(whole)
                // A video rarely fills a tall screen. The centred square shows it at a truer
                // shape than the whole screen squeezed into one; the policy wants both to agree.
                val side = minOf(frame.width, frame.height)
                val centre = pixelsOf(
                    frame,
                    left = (frame.width - side) / 2,
                    top = (frame.height - side) / 2,
                    width = side,
                    height = side,
                )
                return wholeScore to model.explicitScore(centre)
            } finally {
                frame.recycle()
            }
        } finally {
            buffer.close()
        }
    }

    /** Scales a region to 256 x 256 and returns its centred 224 x 224 pixels, as the model expects. */
    private fun pixelsOf(frame: Bitmap, left: Int, top: Int, width: Int, height: Int): IntArray {
        val region = if (left == 0 && top == 0 && width == frame.width && height == frame.height) {
            frame
        } else {
            Bitmap.createBitmap(frame, left, top, width, height)
        }
        val scaled = Bitmap.createScaledBitmap(region, SCALED_SIZE, SCALED_SIZE, true)
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        val inset = (SCALED_SIZE - INPUT_SIZE) / 2
        scaled.getPixels(pixels, 0, INPUT_SIZE, inset, inset, INPUT_SIZE, INPUT_SIZE)
        if (scaled !== region) scaled.recycle()
        if (region !== frame) region.recycle()
        return pixels
    }

    private fun loadClassifier(): ScreenContentClassifier? {
        if (!classifierLoadAttempted) {
            classifierLoadAttempted = true
            classifier = ScreenContentClassifier.create(service.applicationContext)
            modelUnusable = classifier == null
        }
        return classifier
    }

    private fun onScore(packageName: String, wholeScore: Float, centreScore: Float) {
        if (stopped) return
        if (!policy.record(packageName, wholeScore, centreScore, SystemClock.elapsedRealtime())) return
        // The user may have left while the frame was being scored.
        if (foregroundPackage() != packageName) return
        // Home, not Back: Back inside a player often just hides its controls.
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        onExplicitContent()
    }

    private fun foregroundPackage(): String? {
        val root = runCatching { service.rootInActiveWindow }.getOrNull() ?: return null
        return try {
            root.packageName?.toString()?.lowercase()
        } finally {
            @Suppress("DEPRECATION")
            root.recycle()
        }
    }

    private fun resolveHomePackages(): Set<String> = runCatching {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        service.packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName?.lowercase() }
            .toSet()
    }.getOrDefault(emptySet())

    private companion object {
        const val INPUT_SIZE = ScreenFramePreprocessor.INPUT_SIZE
        const val SCALED_SIZE = ScreenFramePreprocessor.SCALED_SIZE
        const val FIRST_SAMPLE_DELAY_MS = 1_200L
        const val SAMPLE_INTERVAL_MS = 4_000L
        const val TAG = "RuptrScreenGuard"
    }
}
