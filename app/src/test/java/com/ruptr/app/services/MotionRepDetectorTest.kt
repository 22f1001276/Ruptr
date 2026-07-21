package com.ruptr.app.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionRepDetectorTest {
    @Test
    fun `counts a complete rise and return once`() {
        val detector = MotionRepDetector()

        assertFalse(detector.onAccelerometerSample(sample(9.81f), 0L))
        assertFalse(detector.onAccelerometerSample(sample(11.6f), 250_000_000L))
        assertTrue(detector.onAccelerometerSample(sample(8.6f), 600_000_000L))
        assertFalse(detector.onAccelerometerSample(sample(8.5f), 620_000_000L))
    }

    @Test
    fun `ignores an incomplete movement`() {
        val detector = MotionRepDetector()

        assertFalse(detector.onAccelerometerSample(sample(11.6f), 0L))
        assertFalse(detector.onAccelerometerSample(sample(10.0f), 2_100_000_000L))
    }

    private fun sample(z: Float): FloatArray = floatArrayOf(0f, 0f, z)
}
