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
    fun `matches a phrase keyword inside an encoded results URL`() {
        listOf(
            "google.com/search?q=adult+videos&sca_esv=1",
            "duckduckgo.com/?q=adult%20videos",
            "example.com/tags/adult-videos",
        ).forEach { address ->
            assertEquals(
                address,
                "adult videos",
                BrowserContentMatcher.findKeyword(listOf(address), setOf("adult videos")),
            )
        }
    }

    @Test
    fun `finds an explicit stem inside a compound token`() {
        assertEquals("porn", BrowserContentMatcher.findExplicitStem(listOf("freepornhd")))
        assertEquals("porn", BrowserContentMatcher.findExplicitStem(listOf("bing.com/search?q=best+PornSites")))
        assertEquals("hentai", BrowserContentMatcher.findExplicitStem(listOf("example.org/hentaiworld")))
    }

    @Test
    fun `does not report an explicit stem for ordinary addresses`() {
        assertNull(
            BrowserContentMatcher.findExplicitStem(
                listOf("google.com/search?q=popcorn+recipe", "en.wikipedia.org/wiki/Sussex", "airport parking"),
            ),
        )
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
