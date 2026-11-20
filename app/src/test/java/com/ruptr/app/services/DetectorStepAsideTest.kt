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
    fun `unmarked apps never switch the detector off`() {
        val marked = setOf("com.canarabank.mobility")
        assertFalse(DetectorStepAside.isMarked(marked, "in.org.npci.upiapp"))
        assertFalse(DetectorStepAside.isMarked(emptySet(), "com.canarabank.mobility"))
        assertFalse(DetectorStepAside.isMarked(marked, "com.canarabank"))
    }
}
