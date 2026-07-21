package com.ruptr.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UninstallMathChallengeTest {
    @Test
    fun `creates three deterministic positive arithmetic checks for a saved seed`() {
        val first = UninstallMathChallengeFactory.createSeries(seed = 42)
        val second = UninstallMathChallengeFactory.createSeries(seed = 42)

        assertEquals(3, first.size)
        assertEquals(first, second)
        assertTrue(first.all { it.answer > 0 && it.prompt.endsWith("= ?") })
    }

    @Test
    fun `uses a fresh problem series for a different seed`() {
        assertNotEquals(
            UninstallMathChallengeFactory.createSeries(seed = 42),
            UninstallMathChallengeFactory.createSeries(seed = 43),
        )
    }
}
