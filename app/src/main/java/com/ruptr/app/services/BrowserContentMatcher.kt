package com.ruptr.app.services

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Preference normalization and text matching used by the accessibility detector.
 *
 * This intentionally works on short-lived values only. Browser text is never logged,
 * persisted, or sent off-device.
 */
internal object BrowserContentMatcher {
    fun normalizedSet(entries: Set<String>?, fallback: Set<String>): Set<String> {
        val values = entries.orEmpty()
            .asSequence()
            .flatMap { it.split(',').asSequence() }
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        return values.ifEmpty { fallback }
    }

    fun findKeyword(visibleText: List<String>, keywords: Set<String>): String? {
        if (keywords.isEmpty()) return null

        val normalizedKeywords = keywords.map(::normalizeForMatching).filter(String::isNotEmpty)
        return visibleText.asSequence()
            .flatMap(::matchingForms)
            .flatMap { text ->
                normalizedKeywords.asSequence().filter { keyword -> containsWholeKeyword(text, keyword) }
            }
            .firstOrNull()
    }

    /**
     * Built-in, unambiguous explicit stems. Unlike user keywords these match inside a longer
     * token, so compounds such as "freeporn", "pornhd" or a "/porn-videos" URL path are caught
     * even though they are not whole words.
     */
    fun findExplicitStem(visibleText: List<String>): String? = visibleText.asSequence()
        .flatMap(::matchingForms)
        .flatMap { text -> EXPLICIT_STEMS.asSequence().filter(text::contains) }
        .firstOrNull()

    /**
     * A settled address is URL-encoded ("q=adult+videos", "adult%20videos", "/adult-videos").
     * Matching both the raw text and a decoded, punctuation-collapsed form lets one phrase rule
     * cover typed text and the final URL alike.
     */
    private fun matchingForms(value: String): Sequence<String> {
        val raw = normalizeForMatching(value)
        val decoded = normalizeForMatching(
            decodeAddressText(value).replace(NON_ALPHANUMERIC, " "),
        )
        return if (decoded == raw) sequenceOf(raw) else sequenceOf(raw, decoded)
    }

    private fun decodeAddressText(value: String): String = runCatching {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }.getOrDefault(value)

    private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")

    private val EXPLICIT_STEMS = setOf(
        "porn", "p0rn", "pr0n", "hentai", "xvideos", "xnxx", "xhamster", "redtube", "brazzers",
        "onlyfans", "chaturbate", "stripchat", "spankbang", "rule34", "nsfw",
    )

    /**
     * Keywords are user-facing safety cues, not arbitrary substrings. A whole-word/phrase match
     * avoids surprising triggers such as a short custom keyword appearing inside an unrelated
     * word while still matching a direct search like "xxx videos" or "adult videos".
     */
    private fun containsWholeKeyword(text: String, keyword: String): Boolean {
        var start = text.indexOf(keyword)
        while (start >= 0) {
            val end = start + keyword.length
            val hasLeftBoundary = start == 0 || !text[start - 1].isLetterOrDigit()
            val hasRightBoundary = end == text.length || !text[end].isLetterOrDigit()
            if (hasLeftBoundary && hasRightBoundary) return true
            start = text.indexOf(keyword, startIndex = start + 1)
        }
        return false
    }

    private fun normalizeForMatching(value: String): String = value
        .lowercase(Locale.ROOT)
        .trim()
        .replace(Regex("\\s+"), " ")
}
