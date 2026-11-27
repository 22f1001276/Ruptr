package com.ruptr.app.data

import android.content.Context
import java.time.LocalDate

enum class DailyReflectionOutcome { PEACEFUL, OVERCAME, RELAPSE }

data class DailyReflectionSignals(
    val explicitIntervention: Boolean,
    val panicUsed: Boolean,
    val outcome: DailyReflectionOutcome?,
) {
    val hasRelapseEvidence: Boolean get() = outcome == DailyReflectionOutcome.RELAPSE
    val canReportPeaceful: Boolean get() = !explicitIntervention && !panicUsed && !hasRelapseEvidence

    /**
     * Room is the durable source for a submitted evening reflection. Preferences still retain a
     * same-day direct relapse signal, which must take precedence if it happened after reflection.
     */
    fun withRecordedEveningOutcome(recordedOutcome: DailyReflectionOutcome?): DailyReflectionSignals = copy(
        outcome = when {
            outcome == DailyReflectionOutcome.RELAPSE -> DailyReflectionOutcome.RELAPSE
            recordedOutcome != null -> recordedOutcome
            else -> outcome
        },
    )
}

/**
 * Compact local evidence used to make a nightly reflection more honest. These markers describe
 * only RUPTR events; they never claim to know what happened outside the app's protection layers.
 */
object DailyReflectionPreferences {
    private const val PREFERENCES_NAME = "ruptr_daily_reflection"
    private const val KEY_EXPLICIT_DAY = "explicit_intervention_day"
    private const val KEY_PANIC_DAY = "panic_used_day"
    private const val KEY_OUTCOME_DAY = "outcome_day"
    private const val KEY_OUTCOME = "outcome"
    private const val KEY_TRIGGER_DAYS = "trigger_days"

    /** How far back trigger days are kept; older days are long settled. */
    private const val TRIGGER_DAYS_KEPT = 90

    fun markExplicitIntervention(context: Context) {
        val today = todayKey()
        val prefs = preferences(context)
        // Every day RUPTR stepped in is kept, so a day that ended without a reflection can be
        // settled correctly later, even if the app was not opened that evening.
        val days = prefs.getStringSet(KEY_TRIGGER_DAYS, null).orEmpty()
            .mapNotNull(String::toLongOrNull)
            .filter { it > today - TRIGGER_DAYS_KEPT }
            .toSet() + today
        prefs.edit()
            .putLong(KEY_EXPLICIT_DAY, today)
            .putStringSet(KEY_TRIGGER_DAYS, days.mapTo(mutableSetOf(), Long::toString))
            .apply()
    }

    /** Epoch days on which RUPTR stepped in (an explicit-content interruption). */
    fun triggerDays(context: Context): Set<Long> {
        val prefs = preferences(context)
        val stored = prefs.getStringSet(KEY_TRIGGER_DAYS, null).orEmpty().mapNotNull(String::toLongOrNull)
        val legacy = prefs.getLong(KEY_EXPLICIT_DAY, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }
        return (stored + listOfNotNull(legacy)).toSet()
    }

    fun markPanicUsed(context: Context) = preferences(context).edit()
        .putLong(KEY_PANIC_DAY, todayKey())
        .apply()

    fun markOutcome(context: Context, outcome: DailyReflectionOutcome) = preferences(context).edit()
        .putLong(KEY_OUTCOME_DAY, todayKey())
        .putString(KEY_OUTCOME, outcome.name)
        .apply()

    fun todaySignals(context: Context): DailyReflectionSignals {
        val preferences = preferences(context)
        val today = todayKey()
        val outcome = if (preferences.getLong(KEY_OUTCOME_DAY, Long.MIN_VALUE) == today) {
            preferences.getString(KEY_OUTCOME, null)
                ?.let { value -> runCatching { DailyReflectionOutcome.valueOf(value) }.getOrNull() }
        } else {
            null
        }
        return DailyReflectionSignals(
            explicitIntervention = preferences.getLong(KEY_EXPLICIT_DAY, Long.MIN_VALUE) == today,
            panicUsed = preferences.getLong(KEY_PANIC_DAY, Long.MIN_VALUE) == today,
            outcome = outcome,
        )
    }

    /**
     * Remind until today has been reflected on. A day RUPTR stepped in is not skipped: that is
     * the day "I overcame it" can be recorded and the streak kept.
     */
    fun shouldSendReminder(context: Context): Boolean = todaySignals(context).outcome == null

    private fun todayKey(): Long = LocalDate.now().toEpochDay()

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
