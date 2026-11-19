package com.ruptr.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyQuotesTest {
    @Test
    fun `the same day always gets the same quote`() {
        val day = LocalDate.of(2026, 11, 19)
        assertEquals(DailyQuotes.forDay(day), DailyQuotes.forDay(day))
    }

    @Test
    fun `consecutive days get different quotes and every quote is used`() {
        val start = LocalDate.of(2026, 11, 19)
        val month = (0 until DailyQuotes.QUOTES.size).map { DailyQuotes.forDay(start.plusDays(it.toLong())) }
        assertNotEquals(month[0], month[1])
        assertEquals(DailyQuotes.QUOTES.toSet(), month.toSet())
    }

    @Test
    fun `quotes are short enough for a notification and have no blanks`() {
        DailyQuotes.QUOTES.forEach { quote ->
            assertTrue(quote.text, quote.text.isNotBlank() && quote.text.length <= 140)
            assertTrue(quote.text, quote.author == null || quote.author.isNotBlank())
        }
        assertEquals(DailyQuotes.QUOTES.size, DailyQuotes.QUOTES.map { it.text }.toSet().size)
    }

    @Test
    fun `dates before 1970 still pick a quote`() {
        DailyQuotes.forDay(LocalDate.of(1960, 1, 1))
    }
}
