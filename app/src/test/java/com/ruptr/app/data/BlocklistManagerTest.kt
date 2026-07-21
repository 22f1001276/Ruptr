package com.ruptr.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocklistManagerTest {
    private val blocklist = setOf("pornhub.com", "example-adult.net")

    @Test
    fun `matches exact domains`() {
        assertTrue(BlocklistManager.isBlocked("pornhub.com", blocklist))
    }

    @Test
    fun `matches subdomains through their parent domain`() {
        assertTrue(BlocklistManager.isBlocked("cdn.video.pornhub.com", blocklist))
    }

    @Test
    fun `normalizes a URL before matching`() {
        assertTrue(BlocklistManager.isBlocked("HTTPS://www.example-adult.net/path", blocklist))
    }

    @Test
    fun `matches a blocked browser address with query and fragment`() {
        val siteList = setOf("xhamster.com")

        assertTrue(
            BlocklistManager.isBlocked(
                "https://www.xhamster.com?source=browser#top",
                siteList,
            ),
        )
        assertTrue(BlocklistManager.isBlocked("cdn.xhamster.com", siteList))
    }

    @Test
    fun `normalizes a friendly custom website entry`() {
        assertEquals(
            "example-adult.net",
            BlocklistManager.normalizeDomainInput("https://www.example-adult.net/path"),
        )
    }

    @Test
    fun `does not overmatch safe domains`() {
        assertFalse(BlocklistManager.isBlocked("cricbuzz.com", blocklist))
    }

    @Test
    fun `reads community list domain formats`() {
        assertEquals("example-adult.net", BlocklistManager.parseDomainLine("0.0.0.0 example-adult.net # note"))
        assertEquals("example-adult.net", BlocklistManager.parseDomainLine("||example-adult.net^"))
        assertEquals("xhamster.com", BlocklistManager.parseDomainLine("||xhamster.com^"))
        assertEquals("example-adult.net", BlocklistManager.parseDomainLine("*.example-adult.net"))
        assertEquals("example-adult.net", BlocklistManager.parseDomainLine("server=/example-adult.net/"))
        assertNull(BlocklistManager.parseDomainLine("||example-adult.net/banner.js"))
        assertNull(BlocklistManager.parseDomainLine("||example-adult.net^\$domain=other-site.test"))
    }

    @Test
    fun `ignores comments and host redirect entries`() {
        assertNull(BlocklistManager.parseDomainLine("# a comment"))
        assertNull(BlocklistManager.parseDomainLine("0.0.0.0"))
    }
}
