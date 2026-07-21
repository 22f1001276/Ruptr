package com.ruptr.app.ui.settings

import kotlin.random.Random

/** Fresh local arithmetic checks add a small pause without a network CAPTCHA or copyable phrase. */
internal data class UninstallMathChallenge(
    val prompt: String,
    val answer: Int,
)

internal object UninstallMathChallengeFactory {
    fun createSeries(seed: Int, count: Int = 3): List<UninstallMathChallenge> {
        val random = Random(seed)
        return List(count) {
            val first = random.nextInt(18, 48)
            val second = random.nextInt(12, 39)
            val multiplier = random.nextInt(3, 8)
            val subtract = random.nextInt(16, 72)
            UninstallMathChallenge(
                prompt = "($first + $second) × $multiplier − $subtract = ?",
                answer = (first + second) * multiplier - subtract,
            )
        }
    }
}
