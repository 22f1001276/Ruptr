package com.ruptr.app.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserContentMatcherTest {
    @Test
    fun `uses the default monitored packages when the preference is missing`() {
        val packages = BrowserContentMatcher.normalizedSet(
            entries = null,
            fallback = ProtectionPreferences.defaultMonitoredPackages,
        )

        assertTrue("com.android.chrome" in packages)
    }

    @Test
    fun `normalizes custom preference values`() {
        val packages = BrowserContentMatcher.normalizedSet(
            entries = setOf(" Com.Example.Browser , org.example.second "),
            fallback = emptySet(),
        )

        assertEquals(setOf("com.example.browser", "org.example.second"), packages)
    }

    @Test
    fun `finds keywords without case sensitivity`() {
        val match = BrowserContentMatcher.findKeyword(
            visibleText = listOf("Search results for XNXX videos"),
            keywords = ProtectionPreferences.defaultBlockedKeywords,
        )

        assertEquals("xnxx", match)
    }

    @Test
    fun `does not report a keyword for ordinary browsing text`() {
        val match = BrowserContentMatcher.findKeyword(
            visibleText = listOf("Cricket scores and automotive news"),
            keywords = ProtectionPreferences.defaultBlockedKeywords,
        )

        assertNull(match)
    }

    @Test
    fun `does not treat an incognito welcome message as an explicit search`() {
        val match = BrowserContentMatcher.findKeyword(
            visibleText = listOf("You've gone incognito. Browse privately with Chrome."),
            keywords = ProtectionPreferences.defaultBlockedKeywords,
        )

        assertNull(match)
    }

    @Test
    fun `does not match a keyword embedded inside an unrelated word`() {
        val match = BrowserContentMatcher.findKeyword(
            visibleText = listOf("Sussex cricket fixtures"),
            keywords = setOf("sex"),
        )

        assertNull(match)
    }

    @Test
    fun `matches a whole keyword in a browser search`() {
        val match = BrowserContentMatcher.findKeyword(
            visibleText = listOf("Search results for adult videos"),
            keywords = setOf("adult videos"),
        )

        assertEquals("adult videos", match)
    }
}
