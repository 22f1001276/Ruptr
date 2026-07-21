package com.ruptr.app.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockModeBarrierGateTest {
    @Test
    fun `only coalesces duplicate posts while the same barrier is pending`() {
        val gate = BlockModeBarrierGate()

        assertTrue(gate.shouldSchedule("com.example.blocked"))
        assertFalse(gate.shouldSchedule("com.example.blocked"))

        gate.complete("com.example.blocked")

        assertTrue(gate.shouldSchedule("com.example.blocked"))
    }
}
