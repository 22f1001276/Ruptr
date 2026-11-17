package com.ruptr.app.services

/**
 * Decides which DNS names are answered with a search engine's enforced-SafeSearch address.
 *
 * Matching is on exact hosts and dot-bounded suffixes. A plain `endsWith("google.com")` also
 * captured unrelated names such as `notgoogle.com` and every other Google service, while missing
 * the country domains (`google.co.in`, `google.de`) that serve the same unfiltered results.
 */
internal object SafeSearchHosts {
    /**
     * An engine is enforced either with fixed addresses it publishes for that purpose, or with
     * an [alias]: a hostname of its own that serves filtered results and is resolved on demand.
     */
    enum class Engine(val ipv4: ByteArray? = null, val ipv6: ByteArray? = null, val alias: String? = null) {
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

        /** restrictmoderate.youtube.com: Restricted Mode that hides mature videos. */
        YOUTUBE(
            byteArrayOf(216.toByte(), 239.toByte(), 38, 119),
            byteArrayOf(0x20, 0x01, 0x48, 0x60, 0x48, 0x02, 0x00, 0x32, 0, 0, 0, 0, 0, 0, 0, 0x77),
        ),

        /** restrict.youtube.com: strict Restricted Mode, which hides every unreviewed video. */
        YOUTUBE_STRICT(
            byteArrayOf(216.toByte(), 239.toByte(), 38, 120),
            byteArrayOf(0x20, 0x01, 0x48, 0x60, 0x48, 0x02, 0x00, 0x32, 0, 0, 0, 0, 0, 0, 0, 0x78),
        ),

        DUCKDUCKGO(alias = "safe.duckduckgo.com"),

        YANDEX(alias = "familysearch.yandex.ru"),
    }

    /**
     * How YouTube is answered. Restricted Mode at either level takes live streams out of search
     * (they are not reviewed while they are on air), so it is the user's choice and off by default.
     */
    enum class YouTubeMode { OFF, MODERATE, STRICT }

    fun engineFor(domain: String, youTubeMode: YouTubeMode = YouTubeMode.OFF): Engine? {
        val host = domain.lowercase().trimEnd('.')
        return when {
            GOOGLE_SEARCH_HOST.matches(host) -> Engine.GOOGLE
            host == "bing.com" || host == "www.bing.com" -> Engine.BING
            host in DUCKDUCKGO_HOSTS -> Engine.DUCKDUCKGO
            YANDEX_SEARCH_HOST.matches(host) -> Engine.YANDEX
            YOUTUBE_SUFFIXES.any { suffix -> host == suffix || host.endsWith(".$suffix") } -> when (youTubeMode) {
                YouTubeMode.OFF -> null
                YouTubeMode.MODERATE -> Engine.YOUTUBE
                YouTubeMode.STRICT -> Engine.YOUTUBE_STRICT
            }
            else -> null
        }
    }

    /** google.com, google.de, google.co.in, google.com.br and their www. forms. */
    private val GOOGLE_SEARCH_HOST = Regex("^(?:www\\.)?google\\.(?:com|[a-z]{2}|com?\\.[a-z]{2})$")

    /** Exact hosts only: the alias itself lives under duckduckgo.com and must resolve normally. */
    private val DUCKDUCKGO_HOSTS = setOf("duckduckgo.com", "www.duckduckgo.com", "start.duckduckgo.com")

    private val YANDEX_SEARCH_HOST = Regex("^(?:www\\.)?(?:yandex\\.(?:com|ru|by|kz|uz|eu|com\\.tr)|ya\\.ru)$")

    private val YOUTUBE_SUFFIXES = listOf(
        "youtube.com",
        "youtube-nocookie.com",
        "youtubei.googleapis.com",
        "youtube.googleapis.com",
    )
}
