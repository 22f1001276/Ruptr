package com.ruptr.app.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UninstallFrictionTest {
    @Test
    fun `typed sentence must match, forgiving case, spacing and end punctuation`() {
        val sentence = UninstallFriction.COMMITMENT_SENTENCE
        assertTrue(UninstallFriction.matches(sentence, sentence))
        assertTrue(UninstallFriction.matches("  ${sentence.uppercase()}. ", sentence))
        assertTrue(UninstallFriction.matches(sentence.replace(" ", "   "), sentence))
        assertFalse(UninstallFriction.matches("I am choosing to remove my protection", sentence))
        assertFalse(UninstallFriction.matches("", sentence))
    }

    @Test
    fun `goal must be written out again`() {
        val goal = "Stay clean for 90 days and sleep before midnight"
        assertTrue(UninstallFriction.matches("stay clean for 90 days and sleep before midnight", goal))
        assertFalse(UninstallFriction.matches("stay clean", goal))
        // An empty goal can never be matched, so it cannot be skipped by typing nothing.
        assertFalse(UninstallFriction.matches("", ""))
    }

    @Test
    fun `a reason has to be a real sentence`() {
        assertTrue(UninstallFriction.isMeaningfulReason("I want to try managing this without an app"))
        assertFalse(UninstallFriction.isMeaningfulReason("just because"))
        assertFalse(UninstallFriction.isMeaningfulReason("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"))
        assertFalse(UninstallFriction.isMeaningfulReason("no no no no no no no no"))
    }
}
