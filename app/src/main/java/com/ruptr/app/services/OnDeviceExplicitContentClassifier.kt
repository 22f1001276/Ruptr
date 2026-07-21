package com.ruptr.app.services

/**
 * Runs RUPTR's compact local query-risk model without a general-purpose native runtime.
 * The parameters mirror the bundled ONNX feasibility export, while direct evaluation keeps
 * the app package and inference overhead appropriate for this 48-feature linear model.
 */
internal class OnDeviceExplicitContentClassifier {
    fun riskScore(query: String): Float? {
        val featureVector = ExplicitQueryFeatureExtractor.features(query)
        val logits = featureVector.indices.sumOf { index ->
            (featureVector[index] * MODEL_WEIGHTS[index]).toDouble()
        }.toFloat() + BIAS
        return (1f / (1f + kotlin.math.exp(-logits))).coerceIn(0f, 1f)
    }

    fun isHighConfidenceRisk(query: String): Boolean = riskScore(query)?.let { it >= BLOCK_THRESHOLD } == true

    companion object {
        const val BLOCK_THRESHOLD = 0.86f
        private const val BIAS = -5.25f

        private val MODEL_WEIGHTS = FloatArray(ExplicitQueryFeatureExtractor.FEATURE_COUNT).apply {
            this[0] = 0.12f
            this[1] = 0.08f
            this[2] = 7.1f
            this[3] = 5.7f
            this[4] = 1.2f
            this[5] = 0.95f
            this[6] = 0.65f
            this[7] = 0.75f
            this[8] = 0.85f
            this[9] = -2.6f
            this[10] = -2.4f
            this[11] = -1.3f
            mapOf(
                "ero" to 0.55f, "rot" to 0.40f, "tic" to 0.25f, "nud" to 1.2f,
                "ude" to 0.7f, "hen" to 1.1f, "nta" to 0.65f, "tai" to 0.55f,
                "cam" to 0.35f, "fan" to 0.25f, "nsf" to 0.45f, "sfw" to -0.25f,
                "edu" to -0.45f, "med" to -0.45f,
            ).forEach { (trigram, weight) ->
                this[trigramBucket(trigram)] += weight
            }
        }

        private fun trigramBucket(value: String): Int {
            var hash = 0x811C9DC5.toInt()
            value.forEach { character ->
                hash = hash xor character.code
                hash *= 0x01000193
            }
            return 12 + ((hash and Int.MAX_VALUE) % 36)
        }
    }
}
