package com.ruptr.app.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RuptrRepository(private val database: RuptrDatabase) {
    private val dao = database.ruptrDao()

    fun observeStats(): Flow<UserStats> = dao.observeStats().map { it ?: UserStats() }

    fun observeSessionsSince(startMillis: Long): Flow<List<Session>> =
        dao.observeSessionsSince(startMillis)

    suspend fun recordSession(
        spaceType: String,
        challengeId: String,
        result: SessionResult,
        triggerLayer: String,
        now: Long = System.currentTimeMillis(),
    ) = database.withTransaction {
        dao.insertSession(
            Session(
                timestamp = now,
                spaceType = spaceType,
                challengeId = challengeId,
                result = result.name.lowercase(),
                triggerLayer = triggerLayer,
            ),
        )

        val previous = dao.getStats() ?: UserStats()
        val todayDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val today = dayStart(todayDate)
        val yesterday = dayStart(todayDate.minusDays(1))
        val tomorrow = dayStart(todayDate.plusDays(1))
        val previousDay = startOfDay(previous.lastSessionDate)
        val hasFailureToday = dao.hasFailureOnDay(today, tomorrow)

        val updatedStreak = StreakPolicy.updatedStreak(
            result = result,
            previousStreak = previous.currentStreak,
            previousDay = previousDay,
            today = today,
            yesterday = yesterday,
            hasFailureToday = hasFailureToday,
        )

        dao.upsertStats(
            previous.copy(
                currentStreak = updatedStreak,
                bestStreak = maxOf(previous.bestStreak, updatedStreak),
                totalWins = previous.totalWins + if (result == SessionResult.WIN) 1 else 0,
                totalSessions = previous.totalSessions + 1,
                lastSessionDate = today,
            ),
        )
    }

    /**
     * A voluntary, privacy-preserving daily check-in. RUPTR cannot and should not infer a
     * person's behaviour all day, so this records their own honest confirmation instead.
     * A day that already contains a WIN or FAIL is never counted twice.
     */
    suspend fun recordCleanDay(now: Long = System.currentTimeMillis()) = database.withTransaction {
        val previous = dao.getStats() ?: UserStats()
        val todayDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val today = dayStart(todayDate)
        if (!DailyCheckInPolicy.canLogCleanDay(previous.lastSessionDate, now)) return@withTransaction

        dao.insertSession(
            Session(
                timestamp = now,
                spaceType = "daily",
                challengeId = "clean_day_check_in",
                result = SessionResult.WIN.name.lowercase(),
                triggerLayer = "daily_check_in",
            ),
        )

        val yesterday = dayStart(todayDate.minusDays(1))
        val updatedStreak = if (startOfDay(previous.lastSessionDate) == yesterday) {
            previous.currentStreak + 1
        } else {
            1
        }
        dao.upsertStats(
            previous.copy(
                currentStreak = updatedStreak,
                bestStreak = maxOf(previous.bestStreak, updatedStreak),
                totalWins = previous.totalWins + 1,
                totalSessions = previous.totalSessions + 1,
                lastSessionDate = today,
            ),
        )
    }

    /** Records one end-of-day answer without allowing an earlier same-day WIN to inflate a streak. */
    suspend fun recordEveningReflection(
        outcome: DailyReflectionOutcome,
        now: Long = System.currentTimeMillis(),
    ) = database.withTransaction {
        val previous = dao.getStats() ?: UserStats()
        val todayDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val today = dayStart(todayDate)
        val tomorrow = dayStart(todayDate.plusDays(1))
        // A stale notification can reopen the reflection screen. Keep the database as the
        // source of truth so a second answer cannot alter stats or append another session.
        if (dao.hasEveningReflection(today, tomorrow)) return@withTransaction false
        val yesterday = dayStart(todayDate.minusDays(1))
        val todayAlreadyRecorded = startOfDay(previous.lastSessionDate) == today
        val isWin = outcome != DailyReflectionOutcome.RELAPSE
        val updatedStreak = when {
            !isWin -> 0
            todayAlreadyRecorded && previous.currentStreak > 0 -> previous.currentStreak
            todayAlreadyRecorded -> 0 // A recorded failure earlier today cannot be overwritten.
            startOfDay(previous.lastSessionDate) == yesterday -> previous.currentStreak + 1
            else -> 1
        }

        dao.insertSession(
            Session(
                timestamp = now,
                spaceType = "reflection",
                challengeId = "daily_reflection_${outcome.name.lowercase()}",
                result = if (isWin) SessionResult.WIN.name.lowercase() else SessionResult.FAIL.name.lowercase(),
                triggerLayer = "evening_reflection",
            ),
        )
        dao.upsertStats(
            previous.copy(
                currentStreak = updatedStreak,
                bestStreak = maxOf(previous.bestStreak, updatedStreak),
                totalWins = previous.totalWins + if (isWin) 1 else 0,
                totalSessions = previous.totalSessions + 1,
                lastSessionDate = today,
            ),
        )
        true
    }

    fun startOfDay(epochMillis: Long): Long = dayStart(
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate(),
    )

    private fun dayStart(date: LocalDate): Long = date
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    fun sevenDaysStart(now: Long = System.currentTimeMillis()): Long = Instant.ofEpochMilli(startOfDay(now))
        .minus(6, ChronoUnit.DAYS)
        .toEpochMilli()
}

enum class SessionResult { WIN, FAIL }
