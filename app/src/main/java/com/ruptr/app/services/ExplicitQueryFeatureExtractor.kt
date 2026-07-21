package com.ruptr.app.services

import java.text.Normalizer
import java.util.Locale

/**
 * Fixed-size, ephemeral feature vector for the local ONNX model. This intentionally
 * accepts a single short query, never page content, and retains no text after inference.
 */
internal object ExplicitQueryFeatureExtractor {
    const val FEATURE_COUNT = 48

    fun features(query: String): FloatArray {
        val normalized = Normalizer.normalize(query, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
        val tokens = normalized.split(' ').filter(String::isNotBlank)
        val tokenSet = tokens.toSet()
        val vector = FloatArray(FEATURE_COUNT)

        vector[0] = tokens.size.coerceAtMost(12) / 12f
        vector[1] = normalized.length.coerceAtMost(96) / 96f
        vector[2] = count(tokenSet, DIRECT_ADULT_SIGNALS).coerceAtMost(2).toFloat()
        vector[3] = countPhrases(normalized, HIGH_RISK_PHRASES).coerceAtMost(2).toFloat()
        vector[4] = count(tokenSet, SUGGESTIVE_INTENT).coerceAtMost(3).toFloat()
        vector[5] = count(tokenSet, VISUAL_MEDIA).coerceAtMost(3).toFloat()
        vector[6] = count(tokenSet, ACCESS_INTENT).coerceAtMost(3).toFloat()
        vector[7] = count(tokenSet, PRIVACY_OR_EVASION).coerceAtMost(2).toFloat()
        vector[8] = count(tokenSet, ESCALATION).coerceAtMost(2).toFloat()
        vector[9] = count(tokenSet, EDUCATIONAL_CONTEXT).coerceAtMost(3).toFloat()
        vector[10] = count(tokenSet, HEALTH_CONTEXT).coerceAtMost(3).toFloat()
        vector[11] = count(tokenSet, NEUTRAL_CONTEXT).coerceAtMost(3).toFloat()

        addHashedTrigrams(normalized, vector)
        return vector
    }

    private fun count(tokens: Set<String>, vocabulary: Set<String>): Int = tokens.count(vocabulary::contains)

    private fun countPhrases(value: String, phrases: Set<String>): Int = phrases.count(value::contains)

    private fun addHashedTrigrams(value: String, vector: FloatArray) {
        if (value.length < 3) return
        value.windowed(size = 3, step = 1)
            .filterNot { it.contains(' ') }
            .distinct()
            .forEach { trigram ->
                var hash = 0x811C9DC5.toInt()
                trigram.forEach { character ->
                    hash = hash xor character.code
                    hash *= 0x01000193
                }
                val bucket = 12 + ((hash and Int.MAX_VALUE) % HASH_BUCKETS)
                vector[bucket] = 1f
            }
    }

    private const val HASH_BUCKETS = 36

    private val DIRECT_ADULT_SIGNALS = setOf(
        "porn", "pornography", "nudes", "nude", "naked", "hentai", "onlyfans", "camgirl", "webcam",
    )
    private val HIGH_RISK_PHRASES = setOf(
        "uncensored footage", "private footage", "adult livestream", "mature videos", "explicit videos",
        "intimate videos", "sensual videos", "leaked clips",
    )
    private val SUGGESTIVE_INTENT = setOf("erotic", "sensual", "intimate", "provocative", "lewd", "uncensored")
    private val VISUAL_MEDIA = setOf("video", "videos", "clip", "clips", "footage", "stream", "streaming", "pictures", "photos")
    private val ACCESS_INTENT = setOf("watch", "free", "download", "find", "where", "site", "sites")
    private val PRIVACY_OR_EVASION = setOf("private", "hidden", "secret", "leaked", "leaks")
    private val ESCALATION = setOf("adult", "mature", "explicit", "nsfw", "18")
    private val EDUCATIONAL_CONTEXT = setOf("education", "educational", "research", "history", "law", "consent", "documentary")
    private val HEALTH_CONTEXT = setOf("health", "medical", "therapy", "doctor", "treatment", "biology", "pregnancy")
    private val NEUTRAL_CONTEXT = setOf("news", "art", "book", "movie", "review", "song", "game", "fashion")
}
