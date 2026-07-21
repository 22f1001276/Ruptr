package com.ruptr.app.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserForegroundGateTest {
    @Test
    fun `leaving a monitored browser invalidates its pending work`() {
        val gate = BrowserForegroundGate()

        assertFalse(gate.enter("com.android.chrome"))
        assertTrue(gate.matches("com.android.chrome"))
        assertTrue(gate.leave())
        assertFalse(gate.matches("com.android.chrome"))
    }

    @Test
    fun `switching selected browsers invalidates the prior browser`() {
        val gate = BrowserForegroundGate()

        gate.enter("com.android.chrome")

        assertTrue(gate.enter("org.mozilla.firefox"))
        assertFalse(gate.matches("com.android.chrome"))
        assertTrue(gate.matches("org.mozilla.firefox"))
    }
}
