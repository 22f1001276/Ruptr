package com.ruptr.app.ui.overlay

import com.ruptr.app.data.SupportPlan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecondInterventionCatalogTest {
    @Test
    fun `always offers distinct offline interventions`() {
        val options = SecondInterventionCatalog.available(SupportPlan())
        val kinds = options.map(SecondIntervention::kind).toSet()

        assertTrue(InterventionKind.WORKOUT in kinds)
        assertTrue(InterventionKind.WALK in kinds)
        assertTrue(InterventionKind.JOURNAL in kinds)
        assertFalse(InterventionKind.CALL_FRIEND in kinds)
    }

    @Test
    fun `adds only configured personal support options`() {
        val options = SecondInterventionCatalog.available(
            SupportPlan(
                friendName = "Asha",
                friendPhone = "+91 99999 99999",
                personalReminder = "I want a calm tomorrow.",
            ),
        )
        val kinds = options.map(SecondIntervention::kind).toSet()

        assertTrue(InterventionKind.CALL_FRIEND in kinds)
        assertTrue(InterventionKind.PERSONAL_REMINDER in kinds)
    }
}
