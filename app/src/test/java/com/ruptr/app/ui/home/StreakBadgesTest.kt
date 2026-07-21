package com.ruptr.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakBadgesTest {
    @Test
    fun `maps each milestone to its earned badge`() {
        assertEquals("SEED", StreakBadges.earnedFor(0)?.title)
        assertEquals("SEED", StreakBadges.earnedFor(6)?.title)
        assertEquals("SPARK", StreakBadges.earnedFor(7)?.title)
        assertEquals("FORGE", StreakBadges.earnedFor(15)?.title)
        assertEquals("ANCHOR", StreakBadges.earnedFor(30)?.title)
        assertEquals("VANGUARD", StreakBadges.earnedFor(50)?.title)
        assertEquals("SUMMIT", StreakBadges.earnedFor(100)?.title)
        assertEquals("SUMMIT", StreakBadges.earnedFor(180)?.title)
        assertEquals(GrowthStage.SPROUT, StreakBadges.earnedFor(7)?.growthStage)
        assertEquals(GrowthStage.CANOPY, StreakBadges.earnedFor(100)?.growthStage)
    }
}
