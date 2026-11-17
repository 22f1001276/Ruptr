package com.ruptr.app.services

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppSearchGuardTest {
    @Test
    fun `recognises app search boxes by view id`() {
        listOf(
            "com.google.android.youtube:id/search_edit_text",
            "com.reddit.frontpage:id/search",
            "com.twitter.android:id/query_view",
            "org.telegram.messenger:id/search_src_text",
        ).forEach { id -> assertTrue(id, InAppSearchGuard.isSearchField(id, null, null)) }
    }

    @Test
    fun `recognises a search box by its hint when the app exposes no view id`() {
        assertTrue(InAppSearchGuard.isSearchField(null, "Search Reddit", null))
        assertTrue(InAppSearchGuard.isSearchField(null, null, "Search and explore"))
        assertTrue(InAppSearchGuard.isSearchField(null, "खोजें", null))
    }

    @Test
    fun `does not treat a message or note field as a search box`() {
        assertFalse(InAppSearchGuard.isSearchField("com.whatsapp:id/entry", "Message", null))
        assertFalse(InAppSearchGuard.isSearchField("com.example.notes:id/body", "Start writing", null))
        assertFalse(InAppSearchGuard.isSearchField(null, null, null))
        // Only the id's own name counts, never the package it belongs to.
        assertFalse(InAppSearchGuard.isSearchField("com.searchapp.mail:id/compose_body", "Compose email", null))
    }

    @Test
    fun `bounds the typed query`() {
        assertEquals("adult videos", InAppSearchGuard.typedQuery(listOf(" adult videos ")))
        assertNull(InAppSearchGuard.typedQuery(listOf("ab")))
        assertNull(InAppSearchGuard.typedQuery(listOf("x".repeat(400))))
        assertNull(InAppSearchGuard.typedQuery(null))
    }

    @Test
    fun `enforces DuckDuckGo and Yandex through their filtered hosts`() {
        assertEquals("safe.duckduckgo.com", SafeSearchHosts.engineFor("duckduckgo.com")?.alias)
        assertEquals("safe.duckduckgo.com", SafeSearchHosts.engineFor("www.duckduckgo.com")?.alias)
        assertEquals("familysearch.yandex.ru", SafeSearchHosts.engineFor("yandex.com")?.alias)
        assertEquals("familysearch.yandex.ru", SafeSearchHosts.engineFor("www.ya.ru")?.alias)
        // The filtered hosts themselves must resolve normally, or the alias lookup would loop.
        assertNull(SafeSearchHosts.engineFor("safe.duckduckgo.com"))
        assertNull(SafeSearchHosts.engineFor("familysearch.yandex.ru"))
        assertNull(SafeSearchHosts.engineFor("links.duckduckgo.com"))
    }

    @Test
    fun `builds an alias query that keeps the transaction id`() {
        val original = byteArrayOf(0x12, 0x34, 0x01, 0x00)
        val query = DnsPackets.buildQuery(original, "safe.duckduckgo.com", type = 1)

        assertNotNull(query)
        assertEquals(0x12, query!![0].toInt())
        assertEquals(0x34, query[1].toInt())
        assertEquals("safe.duckduckgo.com", DnsPackets.parseQuestion(query)?.domain)
        assertNull(DnsPackets.buildQuery(original, "bad..name", type = 1))
    }

    @Test
    fun `reads address answers past a compressed name and a CNAME record`() {
        val query = DnsPackets.buildQuery(byteArrayOf(0x12, 0x34), "safe.duckduckgo.com", type = 1)!!
        val pointerToQuestion = byteArrayOf(0xC0.toByte(), 0x0C)
        val cname = pointerToQuestion + byteArrayOf(0, 5, 0, 1, 0, 0, 0, 60, 0, 2) + pointerToQuestion
        val address = pointerToQuestion + byteArrayOf(0, 1, 0, 1, 0, 0, 0, 60, 0, 4, 52, 1, 2, 3)
        val reply = (query + cname + address).also { bytes ->
            bytes[2] = 0x81.toByte()
            bytes[3] = 0x80.toByte()
            bytes[7] = 2
        }

        val answers = DnsPackets.parseAddressAnswers(reply, type = 1)

        assertEquals(1, answers.size)
        assertArrayEquals(byteArrayOf(52, 1, 2, 3), answers.single())
        assertTrue(DnsPackets.parseAddressAnswers(reply, type = 28).isEmpty())
    }

    @Test
    fun `ignores a failed or truncated reply`() {
        val query = DnsPackets.buildQuery(byteArrayOf(0x12, 0x34), "safe.duckduckgo.com", type = 1)!!
        val nxdomain = query.copyOf().also { it[3] = 0x83.toByte() }

        assertTrue(DnsPackets.parseAddressAnswers(nxdomain, type = 1).isEmpty())
        assertTrue(DnsPackets.parseAddressAnswers(byteArrayOf(1, 2, 3), type = 1).isEmpty())
        val claimsAnAnswer = query.copyOf().also { it[7] = 1 }
        assertTrue(DnsPackets.parseAddressAnswers(claimsAnAnswer, type = 1).isEmpty())
    }
}
