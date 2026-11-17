package com.ruptr.app.services

import java.nio.ByteBuffer

/**
 * Turns a stream of per-frame scores into a decision. One high score is not enough: a single
 * frame of a film, an advert or a beach photo can score high, so the same app has to score high
 * on [hitsNeeded] of its last [window] frames before Screen Guard interrupts. A frame the model
 * is all but certain about does not wait for a second look.
 */
internal class ScreenGuardPolicy(
    private val threshold: Float = EXPLICIT_THRESHOLD,
    private val certainThreshold: Float = 0.95f,
    private val hitsNeeded: Int = 2,
    private val window: Int = 3,
    private val cooldownMs: Long = 15_000L,
) {
    private val recent = ArrayDeque<Boolean>()
    private var lastPackage = ""
    private var lastTriggeredAt = Long.MIN_VALUE / 2

    /** Records one frame and returns true when the interruption should open now. */
    @Synchronized
    fun record(packageName: String, score: Float, nowMs: Long): Boolean {
        if (packageName != lastPackage) {
            recent.clear()
            lastPackage = packageName
        }
        if (nowMs - lastTriggeredAt < cooldownMs) return false
        recent.addLast(score >= threshold)
        while (recent.size > window) recent.removeFirst()
        if (score < certainThreshold && recent.count { it } < hitsNeeded) return false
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
        /** Open NSFW's own guidance: scores above 0.8 are very likely explicit. */
        const val EXPLICIT_THRESHOLD = 0.80f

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
