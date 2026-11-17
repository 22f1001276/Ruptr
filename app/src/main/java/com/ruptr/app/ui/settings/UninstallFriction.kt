package com.ruptr.app.ui.settings

import java.util.Locale

/**
 * The checks between "uninstall" and Android's uninstall prompt. Each one is local and can be
 * finished by anyone who means it; together they turn an automatic tap into a decision.
 */
internal object UninstallFriction {
    enum class Step { MATH, SENTENCE, GOAL, CONFIRM }

    /** Shown on screen as plain text, so it has to be typed rather than pasted. */
    const val COMMITMENT_SENTENCE =
        "I am choosing to remove my protection and I accept that this is my decision"

    const val MIN_REASON_WORDS = 5
    const val MIN_REASON_LENGTH = 25

    /** Typed text matches the expected text, ignoring case, spacing and end punctuation. */
    fun matches(typed: String, expected: String): Boolean {
        val wanted = normalize(expected)
        return wanted.isNotEmpty() && normalize(typed) == wanted
    }

    /** Without a saved goal the user writes their own reason; it has to be an actual sentence. */
    fun isMeaningfulReason(text: String): Boolean {
        val trimmed = text.trim()
        val words = trimmed.split(Regex("\\s+")).filter { word -> word.any(Char::isLetter) }
        return trimmed.length >= MIN_REASON_LENGTH && words.size >= MIN_REASON_WORDS &&
            words.distinct().size >= MIN_REASON_WORDS - 1
    }

    private fun normalize(value: String): String = value
        .lowercase(Locale.ROOT)
        .replace(Regex("[\\s\\p{Punct}’‘“”]+"), " ")
        .trim()
}
