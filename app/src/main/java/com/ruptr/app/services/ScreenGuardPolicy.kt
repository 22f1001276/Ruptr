package com.ruptr.app.services

import java.nio.ByteBuffer

/**
 * Turns a stream of per-frame scores into a decision.
 *
 * The Open NSFW model over-scores close-ups, skin and bedroom scenes that are not explicit, so:
 * - a frame counts only when the whole screen and its centre both score high, because a zoomed
 *   crop of faces alone is a common false alarm; a near-certain score in either still counts;
 * - only frames that changed are evidence (the caller skips unchanged ones), so a paused video
 *   cannot add up hits on its own;
 * - mainstream video apps, whose catalogues are moderated, need more and stronger frames;
 * - after an interruption the same app waits a full minute before it can trigger again.
 */
internal class ScreenGuardPolicy(
    private val cooldownMs: Long = COOLDOWN_MS,
) {
    data class Rules(val threshold: Float, val certain: Float, val hitsNeeded: Int, val window: Int)

    private val recent = ArrayDeque<Boolean>()
    private var lastPackage = ""
    private var lastTriggeredAt = Long.MIN_VALUE / 2

    /**
     * Records one new frame's scores and returns true when the interruption should open now.
     * [centreScore] is the centred square of the same frame; pass [wholeScore] again if unknown.
     */
    @Synchronized
    fun record(packageName: String, wholeScore: Float, centreScore: Float = wholeScore, nowMs: Long): Boolean {
        if (packageName != lastPackage) {
            recent.clear()
            lastPackage = packageName
        }
        if (nowMs - lastTriggeredAt < cooldownMs) return false
        val rules = rulesFor(packageName)
        val hit = minOf(wholeScore, centreScore) >= rules.threshold
        val certain = maxOf(wholeScore, centreScore) >= rules.certain
        recent.addLast(hit || certain)
        while (recent.size > rules.window) recent.removeFirst()
        if (!certain && recent.count { it } < rules.hitsNeeded) return false
        recent.clear()
        lastTriggeredAt = nowMs
        return true
    }

    @Synchronized
    fun reset() {
        recent.clear()
        lastPackage = ""
    }

    companion object {
        /** Open NSFW's guidance treats 0.8 as likely explicit; RUPTR asks for more before acting. */
        const val EXPLICIT_THRESHOLD = 0.85f
        const val COOLDOWN_MS = 60_000L

        val DEFAULT_RULES = Rules(threshold = EXPLICIT_THRESHOLD, certain = 0.97f, hitsNeeded = 2, window = 3)

        /** Moderated video apps: three of the last four distinct frames, or a near-certain one. */
        val VIDEO_APP_RULES = Rules(threshold = 0.90f, certain = 0.985f, hitsNeeded = 3, window = 4)

        private val VIDEO_APPS = setOf(
            "com.google.android.youtube",
            "com.google.android.apps.youtube.music",
            "com.google.android.youtube.tv",
            "com.netflix.mediaclient",
            "in.startv.hotstar",
            "com.jio.media.ondemand",
            "com.amazon.avod.thirdpartyclient",
            "com.sonyliv",
            "com.graymatrix.did", // ZEE5
            "com.mxtech.videoplayer.ad",
            "com.disney.disneyplus",
        )

        fun rulesFor(packageName: String): Rules {
            val pkg = packageName.lowercase()
            // Modified YouTube clients (ReVanced, Morphe, Vanced) carry "youtube" in their name.
            return if (pkg in VIDEO_APPS || pkg.contains("youtube")) VIDEO_APP_RULES else DEFAULT_RULES
        }

        private val SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.incallui",
        )

        /** RUPTR itself, the home screen and system surfaces are never sampled. */
        fun isExcludedPackage(packageName: String, ownPackage: String, homePackages: Set<String>): Boolean =
            packageName.isBlank() ||
                packageName == ownPackage ||
                packageName in homePackages ||
                packageName in SYSTEM_PACKAGES
    }
}

/** Converts screen pixels into the exact input the bundled Open NSFW model was trained on. */
internal object ScreenFramePreprocessor {
    const val INPUT_SIZE = 224
    const val SCALED_SIZE = 256
    const val INPUT_BYTES = INPUT_SIZE * INPUT_SIZE * 3 * 4

    /** Per-channel training mean, in the model's blue, green, red order. */
    private val MEAN_BGR = floatArrayOf(103.939f, 116.779f, 123.68f)

    fun fill(argbPixels: IntArray, into: ByteBuffer) {
        require(argbPixels.size == INPUT_SIZE * INPUT_SIZE) { "Expected a 224 x 224 frame" }
        into.rewind()
        for (color in argbPixels) {
            into.putFloat((color and 0xFF) - MEAN_BGR[0])
            into.putFloat(((color shr 8) and 0xFF) - MEAN_BGR[1])
            into.putFloat(((color shr 16) and 0xFF) - MEAN_BGR[2])
        }
        into.rewind()
    }
}

/**
 * A coarse fingerprint of a frame. When the screen has not changed since the last sample, the
 * previous score is reused instead of running the model again, which is what keeps Screen Guard
 * cheap while someone reads a page or leaves the phone on a table.
 */
internal object FrameSignature {
    private const val GRID = 8

    fun of(argbPixels: IntArray, width: Int, height: Int): Long {
        require(width >= GRID && height >= GRID && argbPixels.size == width * height)
        var signature = 1125899906842597L
        val cellWidth = width / GRID
        val cellHeight = height / GRID
        for (cellY in 0 until GRID) {
            for (cellX in 0 until GRID) {
                var sum = 0L
                for (y in cellY * cellHeight until (cellY + 1) * cellHeight) {
                    val row = y * width
                    for (x in cellX * cellWidth until (cellX + 1) * cellWidth) {
                        val color = argbPixels[row + x]
                        sum += ((color shr 16) and 0xFF) * 3 + ((color shr 8) and 0xFF) * 6 + (color and 0xFF)
                    }
                }
                // 16 brightness levels per cell: tolerant of compression noise, not of a new scene.
                val level = sum / (cellWidth * cellHeight * 10L) / 16L
                signature = signature * 31L + level
            }
        }
        return signature
    }
}
