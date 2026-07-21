package com.ruptr.app.services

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

        return visibleText.asSequence()
            .map(::normalizeForMatching)
            .flatMap { text ->
                keywords.asSequence()
                    .map(::normalizeForMatching)
                    .filter { keyword -> keyword.isNotEmpty() && containsWholeKeyword(text, keyword) }
            }
            .firstOrNull()
    }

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
