package com.ruptr.app.services

/**
 * Decides which DNS names are answered with a search engine's enforced-SafeSearch address.
 *
 * Matching is on exact hosts and dot-bounded suffixes. A plain `endsWith("google.com")` also
 * captured unrelated names such as `notgoogle.com` and every other Google service, while missing
 * the country domains (`google.co.in`, `google.de`) that serve the same unfiltered results.
 */
internal object SafeSearchHosts {
    enum class Engine(val ipv4: ByteArray, val ipv6: ByteArray) {
        /** forcesafesearch.google.com */
        GOOGLE(
            byteArrayOf(216.toByte(), 239.toByte(), 38, 120),
            byteArrayOf(0x20, 0x01, 0x48, 0x60, 0x48, 0x02, 0x00, 0x32, 0, 0, 0, 0, 0, 0, 0, 0x78),
        ),

        /** strict.bing.com */
        BING(
            byteArrayOf(204.toByte(), 79, 197.toByte(), 220.toByte()),
            byteArrayOf(0x26, 0x20, 0x01, 0xec.toByte(), 0x0c, 0x11, 0, 0, 0, 0, 0, 0, 0, 0, 0x02, 0x00),
        ),

        /** restrict.youtube.com */
        YOUTUBE(
            byteArrayOf(216.toByte(), 239.toByte(), 38, 120),
            byteArrayOf(0x20, 0x01, 0x48, 0x60, 0x48, 0x02, 0x00, 0x32, 0, 0, 0, 0, 0, 0, 0, 0x78),
        ),
    }

    fun engineFor(domain: String): Engine? {
        val host = domain.lowercase().trimEnd('.')
        return when {
            GOOGLE_SEARCH_HOST.matches(host) -> Engine.GOOGLE
            host == "bing.com" || host == "www.bing.com" -> Engine.BING
            YOUTUBE_SUFFIXES.any { suffix -> host == suffix || host.endsWith(".$suffix") } -> Engine.YOUTUBE
            else -> null
        }
    }

    /** google.com, google.de, google.co.in, google.com.br and their www. forms. */
    private val GOOGLE_SEARCH_HOST = Regex("^(?:www\\.)?google\\.(?:com|[a-z]{2}|com?\\.[a-z]{2})$")

    private val YOUTUBE_SUFFIXES = listOf(
        "youtube.com",
        "youtube-nocookie.com",
        "youtubei.googleapis.com",
        "youtube.googleapis.com",
    )
}
