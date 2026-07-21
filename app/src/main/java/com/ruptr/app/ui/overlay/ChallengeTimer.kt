package com.ruptr.app.ui.overlay

/** Timestamp-based countdown math so a configuration change cannot restart a completed reset. */
internal object ChallengeTimer {
    const val DURATION_SECONDS = 120
    private const val MILLIS_PER_SECOND = 1_000L

    fun endAt(startedAtMillis: Long): Long = startedAtMillis + DURATION_SECONDS * MILLIS_PER_SECOND

    fun remainingSeconds(endAtMillis: Long, nowMillis: Long): Int =
        ((endAtMillis - nowMillis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND)
            .toInt()
            .coerceIn(0, DURATION_SECONDS)
}
