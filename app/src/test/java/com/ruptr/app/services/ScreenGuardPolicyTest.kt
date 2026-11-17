package com.ruptr.app.services

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenGuardPolicyTest {
    private val app = "com.example.video"

    @Test
    fun `one likely frame is not enough but two of the last three are`() {
        val policy = ScreenGuardPolicy()

        assertFalse(policy.record(app, 0.85f, nowMs = 0))
        assertFalse(policy.record(app, 0.10f, nowMs = 4_000))
        assertTrue(policy.record(app, 0.90f, nowMs = 8_000))
    }

    @Test
    fun `one certain frame triggers at once`() {
        assertTrue(ScreenGuardPolicy().record(app, 0.97f, nowMs = 0))
    }

    @Test
    fun `ordinary frames never trigger`() {
        val policy = ScreenGuardPolicy()

        repeat(20) { index -> assertFalse(policy.record(app, 0.40f, nowMs = index * 4_000L)) }
    }

    @Test
    fun `switching apps starts the count again`() {
        val policy = ScreenGuardPolicy()

        assertFalse(policy.record(app, 0.85f, nowMs = 0))
        assertFalse(policy.record("com.example.other", 0.85f, nowMs = 4_000))
        assertTrue(policy.record("com.example.other", 0.85f, nowMs = 8_000))
    }

    @Test
    fun `stays quiet during the cooldown after an interruption`() {
        val policy = ScreenGuardPolicy()
        assertTrue(policy.record(app, 0.99f, nowMs = 0))

        assertFalse(policy.record(app, 0.99f, nowMs = 5_000))
        assertTrue(policy.record(app, 0.99f, nowMs = 20_000))
    }

    @Test
    fun `never samples RUPTR, the home screen or system surfaces`() {
        val own = "com.ruptr.app"
        val home = setOf("com.google.android.apps.nexuslauncher")

        listOf(own, "com.google.android.apps.nexuslauncher", "com.android.systemui", "com.android.settings", "")
            .forEach { name -> assertTrue(name, ScreenGuardPolicy.isExcludedPackage(name, own, home)) }
        assertFalse(ScreenGuardPolicy.isExcludedPackage("com.android.chrome", own, home))
        assertFalse(ScreenGuardPolicy.isExcludedPackage("com.reddit.frontpage", own, home))
    }

    @Test
    fun `feeds the model blue, green, red with the training mean removed`() {
        val pixels = IntArray(224 * 224) { 0xFF102030.toInt() } // red 0x10, green 0x20, blue 0x30
        val buffer = ByteBuffer.allocate(ScreenFramePreprocessor.INPUT_BYTES).order(ByteOrder.nativeOrder())

        ScreenFramePreprocessor.fill(pixels, buffer)

        assertEquals(0x30 - 103.939f, buffer.getFloat(), 0.001f)
        assertEquals(0x20 - 116.779f, buffer.getFloat(), 0.001f)
        assertEquals(0x10 - 123.68f, buffer.getFloat(), 0.001f)
        assertEquals(ScreenFramePreprocessor.INPUT_BYTES, buffer.capacity())
    }

    @Test
    fun `an unchanged screen keeps its signature and a new scene changes it`() {
        val grey = IntArray(224 * 224) { 0xFF808080.toInt() }
        val slightlyNoisy = IntArray(224 * 224) { index -> if (index % 97 == 0) 0xFF818181.toInt() else 0xFF808080.toInt() }
        val halfBright = IntArray(224 * 224) { index -> if (index % 224 < 112) 0xFFF0F0F0.toInt() else 0xFF808080.toInt() }

        assertEquals(FrameSignature.of(grey, 224, 224), FrameSignature.of(slightlyNoisy, 224, 224))
        assertNotEquals(FrameSignature.of(grey, 224, 224), FrameSignature.of(halfBright, 224, 224))
    }
}
