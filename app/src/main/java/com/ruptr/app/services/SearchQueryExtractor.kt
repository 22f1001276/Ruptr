package com.ruptr.app.services

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.util.Locale

/**
 * Narrows accessibility text to a short search intent. URLs without an actual search
 * parameter are deliberately ignored: a hostname is better handled by the domain list.
 */
internal object SearchQueryExtractor {
    private val searchParameterNames = setOf("q", "query", "search_query", "p", "text", "k", "keyword")
    private val likelyDomain = Regex("^(?:[a-z0-9-]+\\.)+[a-z]{2,}(?::\\d+)?(?:/.*)?$", RegexOption.IGNORE_CASE)

    fun extract(rawValue: String): String? {
        val raw = normalize(rawValue) ?: return null
        extractQueryParameter(raw)?.let(::normalize)?.let { return it }

        // Address-bar text without a URL is normally a pending search. Do not treat a
        // typed hostname as natural language; the blocklist owns domain decisions.
        return raw.takeUnless(::looksLikeAddress)
    }

    /**
     * The search terms of an already-submitted results URL, or null when the address carries no
     * search parameter. Used for settled addresses, where free text is not a pending search.
     */
    fun submittedQuery(rawValue: String): String? {
        val raw = normalize(rawValue) ?: return null
        return extractQueryParameter(raw)?.let(::normalize)
    }

    fun firstSearchIntent(addressCandidates: List<String>): String? = addressCandidates
        .asSequence()
        .mapNotNull(::extract)
        .firstOrNull()

    private fun extractQueryParameter(value: String): String? {
        val uri = runCatching {
            URI(if (value.contains("://")) value else "https://$value")
        }.getOrNull() ?: return null
        val query = uri.rawQuery ?: return null

        return query.split('&')
            .asSequence()
            .mapNotNull { pair ->
                val separator = pair.indexOf('=')
                if (separator <= 0) return@mapNotNull null
                val key = decode(pair.substring(0, separator)).lowercase(Locale.ROOT)
                if (key !in searchParameterNames) return@mapNotNull null
                decode(pair.substring(separator + 1))
            }
            .firstOrNull()
    }

    private fun looksLikeAddress(value: String): Boolean =
        value.contains("://") || value.startsWith("www.", ignoreCase = true) ||
            (!value.any(Char::isWhitespace) && likelyDomain.matches(value))

    private fun decode(value: String): String = runCatching {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }.getOrDefault(value)

    private fun normalize(value: String): String? = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .trim()
        .replace(Regex("\\s+"), " ")
        .takeIf { it.length in MIN_QUERY_LENGTH..MAX_QUERY_LENGTH }

    private const val MIN_QUERY_LENGTH = 3
    private const val MAX_QUERY_LENGTH = 180
}
