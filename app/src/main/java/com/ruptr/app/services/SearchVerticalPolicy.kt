package com.ruptr.app.services

import java.net.URI
import java.util.Locale

/**
 * Recognises the image and video result tabs of search engines.
 *
 * SafeSearch filters these tabs but still shows suggestive thumbnails in bulk, and a thumbnail
 * grid is where most explicit images are reached from a search. The tab is identified from the
 * address alone; the query and page content are not read here.
 */
internal object SearchVerticalPolicy {
    fun isImageOrVideoSearch(address: String): Boolean {
        val uri = runCatching {
            URI(if (address.contains("://")) address.trim() else "https://${address.trim()}")
        }.getOrNull() ?: return false
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.")?.removePrefix("m.") ?: return false
        val path = uri.rawPath.orEmpty().lowercase(Locale.ROOT)
        val params = parameters(uri.rawQuery)

        return when {
            GOOGLE_HOST.matches(host) -> path.startsWith("/search") &&
                (params["tbm"] in GOOGLE_TBM_VERTICALS || params["udm"] in GOOGLE_UDM_VERTICALS)
            host == "images.google.com" -> true
            host == "bing.com" -> path.startsWith("/images/") || path.startsWith("/videos/")
            host == "duckduckgo.com" || host == "html.duckduckgo.com" ->
                params["ia"] in DUCKDUCKGO_VERTICALS || params["iax"] in DUCKDUCKGO_VERTICALS
            YANDEX_HOST.matches(host) -> path.startsWith("/images") || path.startsWith("/video")
            host == "images.search.yahoo.com" || host == "video.search.yahoo.com" -> true
            host == "search.brave.com" -> path.startsWith("/images") || path.startsWith("/videos")
            else -> false
        }
    }

    private fun parameters(rawQuery: String?): Map<String, String> = rawQuery.orEmpty()
        .split('&')
        .mapNotNull { pair ->
            val separator = pair.indexOf('=')
            if (separator <= 0) null else pair.substring(0, separator).lowercase(Locale.ROOT) to
                pair.substring(separator + 1).lowercase(Locale.ROOT)
        }
        .toMap()

    private val GOOGLE_HOST = Regex("^google\\.(?:com|[a-z]{2}|com?\\.[a-z]{2})$")
    private val YANDEX_HOST = Regex("^yandex\\.(?:com|ru|by|kz|uz|eu|com\\.tr)$")

    /** isch = Images, vid = Videos in the older tab parameter. */
    private val GOOGLE_TBM_VERTICALS = setOf("isch", "vid")

    /** 2 = Images, 7 = Videos, 39 = Short videos in the current one. */
    private val GOOGLE_UDM_VERTICALS = setOf("2", "7", "39")

    private val DUCKDUCKGO_VERTICALS = setOf("images", "videos")
}
