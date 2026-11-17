package com.ruptr.app.services

import java.util.Locale

/**
 * Decides whether a text field outside a browser is a search box.
 *
 * Explicit video and image content is mostly reached through an app's own search (YouTube,
 * Reddit, X, Telegram, Instagram), which never touches a browser address bar. Only fields that
 * identify themselves as search are checked, so an ordinary message to a friend or an
 * accountability partner is never inspected for the same words.
 */
internal object InAppSearchGuard {
    const val MIN_QUERY_LENGTH = 3
    const val MAX_QUERY_LENGTH = 180

    fun isSearchField(viewId: String?, hint: String?, description: String?): Boolean {
        val id = viewId.orEmpty().substringAfterLast('/').lowercase(Locale.ROOT)
        if (SEARCH_ID_MARKERS.any(id::contains)) return true
        val label = listOfNotNull(hint, description).joinToString(" ").lowercase(Locale.ROOT)
        return SEARCH_LABEL_MARKERS.any(label::contains)
    }

    /** The typed text as one bounded query, or null when it is too short or too long to judge. */
    fun typedQuery(parts: List<CharSequence>?): String? = parts.orEmpty()
        .joinToString(" ")
        .trim()
        .takeIf { it.length in MIN_QUERY_LENGTH..MAX_QUERY_LENGTH }

    private val SEARCH_ID_MARKERS = listOf("search", "query", "omnibox")

    /** "Search" as apps label it in English and the most common Indian and European locales. */
    private val SEARCH_LABEL_MARKERS = listOf(
        "search", "find", "explore", "खोज", "सर्च", "buscar", "recherch", "suche", "cerca", "pesquis", "поиск",
    )
}
