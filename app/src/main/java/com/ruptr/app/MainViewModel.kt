package com.ruptr.app

import com.ruptr.app.data.QUIET_DAY
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import com.ruptr.app.data.Session
import com.ruptr.app.data.SessionResult
import com.ruptr.app.data.UserStats
import com.ruptr.app.data.DailyReflectionOutcome
import com.ruptr.app.data.DailyReflectionPreferences
import com.ruptr.app.data.LeaderboardRepository
import com.ruptr.app.services.AccessibilityServiceStatus
import com.ruptr.app.services.DnsShieldStatus
import com.ruptr.app.services.ProtectionPreferences
import com.ruptr.app.services.RuptrAccessibilityService
import com.ruptr.app.services.RuptrForegroundService
import com.ruptr.app.services.RuptrVpnService
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as RuptrApplication).repository

    val stats: StateFlow<UserStats> = repository.observeStats().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserStats(),
    )

    private val recentSessions = repository.observeSessionsSince(repository.sevenDaysStart())

    init {
        // Days that ended since the app was last open are settled before anything is shown.
        viewModelScope.launch { repository.settleUnloggedDays() }
    }

    // Settings can remain checked after an OEM disconnects the service. Protection is green
    // only when Android's permission and the live, blocklist-ready detector both agree.
    private val accessibilityEnabled = combine(
        AccessibilityServiceStatus.observe(application),
        RuptrAccessibilityService.detectorActive,
    ) { permissionEnabled, detectorActive -> permissionEnabled && detectorActive }
    // The VPN service publishes ACTIVE only after its TUN interface and a usable upstream
    // resolver are ready. Android's separate VPN-network callback can lag that event, so using
    // it as a second gate made the in-app dot stay red until the activity was reopened.
    private val vpnStatus = RuptrVpnService.status
    private val safeSearchEnabled = ProtectionPreferences.observeSafeSearchEnabled(application)
    private val protectionStatus = combine(
        accessibilityEnabled,
        RuptrForegroundService.coordinatorActive,
        vpnStatus,
        safeSearchEnabled,
    ) { accessibilityActive, coordinatorActive, vpnStatus, safeSearchEnabled ->
        ProtectionStatus(
            coordinatorActive = coordinatorActive,
            accessibilityActive = accessibilityActive,
            vpnStatus = vpnStatus,
            safeSearchEnabled = safeSearchEnabled,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        stats,
        recentSessions,
        protectionStatus,
    ) { stats, sessions, protectionStatus ->
        HomeUiState(
            stats = stats,
            protection = protectionStatus,
            activity = buildActivity(sessions),
            reflectionStats = buildReflectionStats(sessions),
            todayReflectionOutcome = buildTodayReflectionOutcome(sessions),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun recordResult(
        space: SpaceType,
        challengeId: String,
        result: SessionResult,
        triggerLayer: String = "manual",
    ) {
        viewModelScope.launch {
            repository.recordSession(
                spaceType = space.name.lowercase(),
                challengeId = challengeId,
                result = result,
                triggerLayer = triggerLayer,
            )
            if (result == SessionResult.FAIL) {
                DailyReflectionPreferences.markOutcome(getApplication(), DailyReflectionOutcome.RELAPSE)
            }
            
            // Sync to Leaderboard after a result
            syncLeaderboard()
        }
    }

    private suspend fun syncLeaderboard() {
        try {
            val currentStats = stats.value
            val context = getApplication<Application>()
            val leaderboardRepo = LeaderboardRepository(
                Firebase.auth,
                Firebase.firestore
            )
            if (leaderboardRepo.signInAnonymously()) {
                val prefs = context.getSharedPreferences("ruptr_gamification", Context.MODE_PRIVATE)
                var name = prefs.getString("gamified_name", null)
                if (name == null) {
                    name = leaderboardRepo.generateGamifiedName()
                    prefs.edit().putString("gamified_name", name).apply()
                }
                leaderboardRepo.syncStats(currentStats.currentStreak, currentStats.totalWins, name)
            }
        } catch (e: Exception) {
            android.util.Log.e("MainViewModel", "Leaderboard sync failed", e)
        }
    }

    fun recordCleanDay() {
        viewModelScope.launch {
            repository.recordCleanDay()
        }
    }

    suspend fun saveEveningReflection(outcome: DailyReflectionOutcome) {
        if (repository.recordEveningReflection(outcome)) {
            DailyReflectionPreferences.markOutcome(getApplication(), outcome)
        }
    }

    private fun buildActivity(sessions: List<Session>): List<DayActivity> {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).toLocalDate()
        return (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val result = DailyActivityPolicy.stateFor(
                sessions.asSequence()
                    .filter { session ->
                        Instant.ofEpochMilli(session.timestamp).atZone(zone).toLocalDate() == date
                    }
                    .map(Session::result)
                    .asIterable(),
            )
            DayActivity(
                label = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()).uppercase(),
                state = if (result == ActivityState.EMPTY && date.isAfter(today)) ActivityState.FUTURE else result,
            )
        }
    }

    private fun buildReflectionStats(sessions: List<Session>): ReflectionStats {
        fun distinctDaysMatching(predicate: (Session) -> Boolean): Int = sessions
            .filter(predicate)
            .map { session -> Instant.ofEpochMilli(session.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() }
            .distinct()
            .size
        return ReflectionStats(
            peacefulDays = distinctDaysMatching { it.challengeId in PEACEFUL_REFLECTIONS },
            urgesOvercome = distinctDaysMatching {
                it.challengeId == "daily_reflection_overcame" ||
                    (it.result == "win" && it.triggerLayer in setOf("accessibility", "panic"))
            },
            relapses = distinctDaysMatching {
                it.challengeId == "daily_reflection_relapse" || it.result == "fail"
            },
        )
    }

    /** The submitted evening reflection is recovered from Room after process death or a crash. */
    private fun buildTodayReflectionOutcome(sessions: List<Session>): DailyReflectionOutcome? {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).toLocalDate()
        val latestReflection = sessions.asSequence()
            .filter { session ->
                session.triggerLayer == "evening_reflection" &&
                    Instant.ofEpochMilli(session.timestamp).atZone(zone).toLocalDate() == today
            }
            .maxByOrNull(Session::timestamp)
            ?: return null
        return when (latestReflection.challengeId) {
            "daily_reflection_peaceful" -> DailyReflectionOutcome.PEACEFUL
            "daily_reflection_overcame" -> DailyReflectionOutcome.OVERCAME
            "daily_reflection_relapse" -> DailyReflectionOutcome.RELAPSE
            else -> null
        }
    }

    private companion object {
        val PEACEFUL_REFLECTIONS = setOf("clean_day_check_in", "daily_reflection_peaceful", QUIET_DAY)
    }
}

data class HomeUiState(
    val stats: UserStats = UserStats(),
    val protection: ProtectionStatus = ProtectionStatus(),
    val activity: List<DayActivity> = emptyList(),
    val reflectionStats: ReflectionStats = ReflectionStats(),
    val todayReflectionOutcome: DailyReflectionOutcome? = null,
)

data class ReflectionStats(
    val peacefulDays: Int = 0,
    val urgesOvercome: Int = 0,
    val relapses: Int = 0,
)

data class ProtectionStatus(
    val coordinatorActive: Boolean = false,
    val accessibilityActive: Boolean = false,
    val vpnStatus: DnsShieldStatus = DnsShieldStatus(),
    val safeSearchEnabled: Boolean = false,
) {
    val vpnActive: Boolean get() = vpnStatus.isFiltering
    /** Search guarding can only operate while Android has the browser detector connected. */
    val safeSearchActive: Boolean get() = safeSearchEnabled && accessibilityActive
    val allActive: Boolean get() = coordinatorActive && accessibilityActive && vpnActive && safeSearchActive
}

data class DayActivity(val label: String, val state: ActivityState)

enum class ActivityState { WIN, FAIL, EMPTY, FUTURE }

enum class SpaceType { OPEN, CLOSED }
