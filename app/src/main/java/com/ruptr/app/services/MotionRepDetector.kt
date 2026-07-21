package com.ruptr.app.services

import kotlin.math.sqrt

/**
 * A small, on-device movement-cycle detector for a phone's accelerometer. It deliberately counts
 * only a clear rise-and-return movement and has a manual fallback in the UI, because a phone's
 * placement makes it unsuitable as a medical- or fitness-grade rep counter.
 */
class MotionRepDetector {
    private var gravityBaseline = EARTH_GRAVITY
    private var riseStartedAtMs: Long? = null
    private var lastRepAtMs = Long.MIN_VALUE

    fun reset() {
        gravityBaseline = EARTH_GRAVITY
        riseStartedAtMs = null
        lastRepAtMs = Long.MIN_VALUE
    }

    /** Returns true once for each detected, deliberate movement cycle. */
    fun onAccelerometerSample(values: FloatArray, timestampNanos: Long): Boolean {
        if (values.size < 3) return false

        val magnitude = sqrt(values[0] * values[0] + values[1] * values[1] + values[2] * values[2])
        val timestampMs = timestampNanos / NANOS_PER_MILLISECOND
        val deviation = magnitude - gravityBaseline
        gravityBaseline += (magnitude - gravityBaseline) * BASELINE_SMOOTHING

        val riseAt = riseStartedAtMs
        if (riseAt == null) {
            if (
                deviation >= RISE_THRESHOLD &&
                    (lastRepAtMs == Long.MIN_VALUE || timestampMs - lastRepAtMs >= REP_COOLDOWN_MS)
            ) {
                riseStartedAtMs = timestampMs
            }
            return false
        }

        val riseAgeMs = timestampMs - riseAt
        if (riseAgeMs > MAX_CYCLE_MS) {
            riseStartedAtMs = null
            return false
        }
        if (riseAgeMs >= MIN_CYCLE_MS && deviation <= RETURN_THRESHOLD) {
            riseStartedAtMs = null
            lastRepAtMs = timestampMs
            return true
        }
        return false
    }

    private companion object {
        const val EARTH_GRAVITY = 9.81f
        const val BASELINE_SMOOTHING = 0.025f
        const val RISE_THRESHOLD = 1.35f
        const val RETURN_THRESHOLD = -0.75f
        const val MIN_CYCLE_MS = 140L
        const val MAX_CYCLE_MS = 2_000L
        const val REP_COOLDOWN_MS = 550L
        const val NANOS_PER_MILLISECOND = 1_000_000L
    }
}
