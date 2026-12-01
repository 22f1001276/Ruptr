package com.ruptr.app.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectorStepAsideTest {
    @Test
    fun `marked apps match whatever case Android reports`() {
        val marked = setOf("in.amazon.mShop.android.shopping", "com.canarabank.mobility")
        assertTrue(DetectorStepAside.isMarked(marked, "in.amazon.mshop.android.shopping"))
        assertTrue(DetectorStepAside.isMarked(marked, "com.canarabank.mobility"))
    }

    @Test
    fun `finance apps step aside by default until the user turns one off`() {
        val defaults = setOf("com.google.android.apps.nbu.paisa.user", "in.org.npci.upiapp")
        val resolved = DetectorStepAside.resolve(defaults, marked = emptySet(), unmarked = setOf("IN.ORG.NPCI.UPIAPP"))
        assertTrue(DetectorStepAside.isMarked(resolved, "com.google.android.apps.nbu.paisa.user"))
        assertFalse(DetectorStepAside.isMarked(resolved, "in.org.npci.upiapp"))
    }

    @Test
    fun `other safe apps step aside only when the user marks them`() {
        val defaults = setOf("com.google.android.apps.nbu.paisa.user")
        assertFalse(DetectorStepAside.isMarked(DetectorStepAside.resolve(defaults, emptySet(), emptySet()), "com.flipkart.android"))
        assertTrue(
            DetectorStepAside.isMarked(DetectorStepAside.resolve(defaults, setOf("com.flipkart.android"), emptySet()), "com.flipkart.android"),
        )
    }

    @Test
    fun `unmarked apps never switch the detector off`() {
        val marked = setOf("com.canarabank.mobility")
        assertFalse(DetectorStepAside.isMarked(marked, "in.org.npci.upiapp"))
        assertFalse(DetectorStepAside.isMarked(emptySet(), "com.canarabank.mobility"))
        assertFalse(DetectorStepAside.isMarked(marked, "com.canarabank"))
    }
}
