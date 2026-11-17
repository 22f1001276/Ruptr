package com.ruptr.app.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchVerticalPolicyTest {
    @Test
    fun `recognises Google image and video tabs in both parameter styles`() {
        listOf(
            "https://www.google.com/search?q=cats&udm=2",
            "google.co.in/search?q=cats&tbm=isch",
            "https://www.google.de/search?tbm=vid&q=cats",
            "google.com/search?q=cats&udm=7",
            "google.com/search?q=cats&udm=39",
            "https://images.google.com/",
            "m.google.com/search?q=cats&udm=2",
        ).forEach { assertTrue(it, SearchVerticalPolicy.isImageOrVideoSearch(it)) }
    }

    @Test
    fun `recognises the other engines' image and video tabs`() {
        listOf(
            "https://www.bing.com/images/search?q=cats",
            "bing.com/videos/search?q=cats",
            "https://duckduckgo.com/?q=cats&ia=images&iax=images",
            "duckduckgo.com/?q=cats&iax=videos&ia=videos",
            "https://yandex.ru/images/search?text=cats",
            "yandex.com/video/search?text=cats",
            "https://images.search.yahoo.com/search/images?p=cats",
            "https://search.brave.com/images?q=cats",
        ).forEach { assertTrue(it, SearchVerticalPolicy.isImageOrVideoSearch(it)) }
    }

    @Test
    fun `leaves web results, other sites and plain text alone`() {
        listOf(
            "https://www.google.com/search?q=cats",
            "google.com/search?q=cats&udm=14",
            "https://www.bing.com/search?q=images",
            "duckduckgo.com/?q=cats&ia=web",
            "https://notgoogle.com/search?udm=2",
            "https://example.com/images/cats",
            "cat pictures",
            "",
        ).forEach { assertFalse(it, SearchVerticalPolicy.isImageOrVideoSearch(it)) }
    }
}
