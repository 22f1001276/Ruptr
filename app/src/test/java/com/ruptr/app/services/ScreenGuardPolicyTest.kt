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

        assertFalse(policy.record(app, 0.88f, nowMs = 0))
        assertFalse(policy.record(app, 0.10f, nowMs = 4_000))
        assertTrue(policy.record(app, 0.90f, nowMs = 8_000))
    }

    @Test
    fun `one certain frame triggers at once`() {
        assertTrue(ScreenGuardPolicy().record(app, 0.98f, nowMs = 0))
    }

    @Test
    fun `ordinary frames never trigger`() {
        val policy = ScreenGuardPolicy()

        repeat(20) { index -> assertFalse(policy.record(app, 0.40f, nowMs = index * 4_000L)) }
    }

    @Test
    fun `scores just above the old 0_80 bar no longer trigger`() {
        val policy = ScreenGuardPolicy()

        repeat(6) { index -> assertFalse(policy.record(app, 0.82f, nowMs = index * 4_000L)) }
    }

    @Test
    fun `a zoomed centre alone does not count when the whole screen disagrees`() {
        val policy = ScreenGuardPolicy()

        // Close-ups of faces and skin: the centre crop scores high, the whole screen does not.
        repeat(6) { index -> assertFalse(policy.record(app, 0.55f, 0.93f, nowMs = index * 4_000L)) }
    }

    @Test
    fun `a near-certain score in either view still counts`() {
        assertTrue(ScreenGuardPolicy().record(app, 0.40f, 0.98f, nowMs = 0))
    }

    @Test
    fun `YouTube, including modified clients, needs three strong frames of four`() {
        listOf("com.google.android.youtube", "app.morphe.android.youtube", "app.revanced.android.youtube")
            .forEach { youtube ->
                val policy = ScreenGuardPolicy()
                // A drama's close-up scoring 0.88 twice is not enough on YouTube.
                assertFalse(youtube, policy.record(youtube, 0.88f, nowMs = 0))
                assertFalse(youtube, policy.record(youtube, 0.88f, nowMs = 4_000))
                assertFalse(youtube, policy.record(youtube, 0.97f, nowMs = 8_000))
                // Three of the last four at 0.90 or more is.
                assertFalse(youtube, policy.record(youtube, 0.92f, nowMs = 12_000))
                assertTrue(youtube, policy.record(youtube, 0.93f, nowMs = 16_000))
            }
        assertEquals(ScreenGuardPolicy.VIDEO_APP_RULES, ScreenGuardPolicy.rulesFor("com.netflix.mediaclient"))
        assertEquals(ScreenGuardPolicy.DEFAULT_RULES, ScreenGuardPolicy.rulesFor("com.reddit.frontpage"))
    }

    @Test
    fun `switching apps starts the count again`() {
        val policy = ScreenGuardPolicy()

        assertFalse(policy.record(app, 0.88f, nowMs = 0))
        assertFalse(policy.record("com.example.other", 0.88f, nowMs = 4_000))
        assertTrue(policy.record("com.example.other", 0.88f, nowMs = 8_000))
    }

    @Test
    fun `stays quiet for a minute after an interruption`() {
        val policy = ScreenGuardPolicy()
        assertTrue(policy.record(app, 0.99f, nowMs = 0))

        assertFalse(policy.record(app, 0.99f, nowMs = 20_000))
        assertFalse(policy.record(app, 0.99f, nowMs = 59_000))
        assertTrue(policy.record(app, 0.99f, nowMs = 61_000))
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
