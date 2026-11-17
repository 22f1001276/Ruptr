package com.ruptr.app.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SafeSearchHostsTest {
    @Test
    fun `enforces Google search on the main and country domains`() {
        listOf("google.com", "www.google.com", "www.google.co.in", "google.de", "www.google.com.br", "WWW.Google.com.")
            .forEach { host -> assertEquals(host, SafeSearchHosts.Engine.GOOGLE, SafeSearchHosts.engineFor(host)) }
    }

    @Test
    fun `leaves other Google services and lookalike names on their real addresses`() {
        listOf(
            "mail.google.com",
            "accounts.google.com",
            "play.google.com",
            "notgoogle.com",
            "google.com.evil.example",
            "fonts.googleapis.com",
            "notbing.com",
            "th.bing.com",
            "fakeyoutube.com",
        ).forEach { host -> assertNull(host, SafeSearchHosts.engineFor(host)) }
    }

    @Test
    fun `enforces Bing and YouTube hosts`() {
        assertEquals(SafeSearchHosts.Engine.BING, SafeSearchHosts.engineFor("www.bing.com"))
        assertEquals(SafeSearchHosts.Engine.BING, SafeSearchHosts.engineFor("bing.com"))
        listOf("youtube.com", "m.youtube.com", "www.youtube-nocookie.com", "youtubei.googleapis.com")
            .forEach { host ->
                assertEquals(
                    host,
                    SafeSearchHosts.Engine.YOUTUBE,
                    SafeSearchHosts.engineFor(host, SafeSearchHosts.YouTubeMode.MODERATE),
                )
            }
    }

    @Test
    fun `YouTube resolves normally unless a Restricted Mode level is chosen`() {
        // Restricted Mode hides live streams from search at both levels, so it is opt-in.
        listOf("www.youtube.com", "m.youtube.com", "youtubei.googleapis.com")
            .forEach { host -> assertNull(host, SafeSearchHosts.engineFor(host)) }
        assertEquals(
            SafeSearchHosts.Engine.YOUTUBE,
            SafeSearchHosts.engineFor("www.youtube.com", SafeSearchHosts.YouTubeMode.MODERATE),
        )
        assertEquals(
            SafeSearchHosts.Engine.YOUTUBE_STRICT,
            SafeSearchHosts.engineFor("youtubei.googleapis.com", SafeSearchHosts.YouTubeMode.STRICT),
        )
        // restrictmoderate.youtube.com is .119 / ::77, restrict.youtube.com is .120 / ::78.
        assertEquals(119, SafeSearchHosts.Engine.YOUTUBE.ipv4!![3].toInt() and 0xFF)
        assertEquals(0x77, SafeSearchHosts.Engine.YOUTUBE.ipv6!![15].toInt())
        assertEquals(120, SafeSearchHosts.Engine.YOUTUBE_STRICT.ipv4!![3].toInt() and 0xFF)
        // The choice only affects YouTube; search engines stay enforced.
        assertEquals(SafeSearchHosts.Engine.GOOGLE, SafeSearchHosts.engineFor("www.google.com"))
    }
}
