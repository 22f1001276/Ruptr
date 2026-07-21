package com.ruptr.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruptr.app.ActivityState
import com.ruptr.app.DayActivity
import com.ruptr.app.HomeUiState
import com.ruptr.app.MainViewModel
import com.ruptr.app.ProtectionStatus
import com.ruptr.app.ReflectionStats
import com.ruptr.app.data.DailyReflectionOutcome
import com.ruptr.app.data.DailyReflectionPreferences
import com.ruptr.app.data.UserStats
import com.ruptr.app.data.DailyCheckInPolicy
import com.ruptr.app.services.BlockModePreferences
import com.ruptr.app.ui.components.ProtectionChip
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.components.StatusDot
import com.ruptr.app.ui.reflection.EveningReflectionActivity
import com.ruptr.app.ui.theme.RuptrColor
import kotlinx.coroutines.delay

@Composable
fun HomeRoute(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    onTrigger: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current.applicationContext
    var blockModeEnabled by remember { mutableStateOf(BlockModePreferences.isEnabled(context)) }
    HomeScreen(
        state = state,
        onOpenSettings = onOpenSettings,
        onTrigger = onTrigger,
        onOpenReflection = { context.startActivity(EveningReflectionActivity.intent(context)) },
        blockModeEnabled = blockModeEnabled,
        onToggleBlockMode = {
            if (!blockModeEnabled && !state.protection.accessibilityActive) {
                onOpenSettings()
            } else {
                blockModeEnabled = !blockModeEnabled
                BlockModePreferences.setEnabled(context, blockModeEnabled)
            }
        },
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onOpenSettings: () -> Unit,
    onTrigger: () -> Unit,
    onOpenReflection: () -> Unit,
    blockModeEnabled: Boolean,
    onToggleBlockMode: () -> Unit,
) {
    Scaffold(
        containerColor = RuptrColor.Void,
        bottomBar = {
            Surface(color = RuptrColor.Void) {
                RuptrPrimaryButton(
                    text = "ϟ  URGE HIT — TAP NOW",
                    onClick = onTrigger,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Header(onOpenSettings)
            ProtectionCard(state.protection, onOpenSettings)
            BlockModeButton(
                enabled = blockModeEnabled,
                detectorReady = state.protection.accessibilityActive,
                onClick = onToggleBlockMode,
            )
            StreakHero(state.stats)
            DailyCheckInCard(
                stats = state.stats,
                recordedOutcome = state.todayReflectionOutcome,
                onOpenReflection = onOpenReflection,
            )
            ReflectionStatsCard(state.reflectionStats)
            ActivitySection(state.activity, state.stats.bestStreak)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun DailyCheckInCard(
    stats: UserStats,
    recordedOutcome: DailyReflectionOutcome?,
    onOpenReflection: () -> Unit,
) {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            delay(60_000L - (now % 60_000L))
            nowMillis = System.currentTimeMillis()
        }
    }
    val context = LocalContext.current.applicationContext
    val signals = DailyReflectionPreferences.todaySignals(context)
        .withRecordedEveningOutcome(recordedOutcome)
    val checkInOpen = DailyCheckInPolicy.isCheckInWindowOpen(nowMillis)
    Column(modifier = Modifier.padding(top = 20.dp)) {
        SectionLabel("Evening reflection")
        RuptrCard(modifier = Modifier.padding(top = 10.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = when {
                        signals.outcome == DailyReflectionOutcome.PEACEFUL -> "PEACEFUL DAY"
                        signals.outcome == DailyReflectionOutcome.OVERCAME -> "URGE OVERCOME"
                        signals.outcome == DailyReflectionOutcome.RELAPSE -> "TODAY IS A RESET"
                        !checkInOpen -> "DAILY CHECK-IN OPENS AT 8 PM"
                        else -> "HOW WAS TODAY?"
                    },
                    color = when (signals.outcome) {
                        DailyReflectionOutcome.PEACEFUL -> RuptrColor.Win
                        DailyReflectionOutcome.OVERCAME -> RuptrColor.Warning
                        DailyReflectionOutcome.RELAPSE -> RuptrColor.Fail
                        null -> RuptrColor.PrimaryText
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = when {
                        signals.outcome == DailyReflectionOutcome.PEACEFUL -> "A calm close to the day. Your streak continues."
                        signals.outcome == DailyReflectionOutcome.OVERCAME -> "You felt the urge and chose a healthier next step. Your streak continues."
                        signals.outcome == DailyReflectionOutcome.RELAPSE -> "Honesty protects the next decision. Tomorrow starts a new streak."
                        !checkInOpen -> "A calm, private reflection opens after 8 PM. It uses only RUPTR's local signals, never browsing history."
                        else -> "Choose an honest reflection. RUPTR checks today’s local protection signals before it counts the day."
                    },
                    modifier = Modifier.padding(top = 5.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
                RuptrPrimaryButton(
                    text = when {
                        signals.outcome != null -> "REFLECTION LOGGED FOR TODAY"
                        !checkInOpen -> "AVAILABLE AFTER 8 PM"
                        else -> "REFLECT ON TODAY"
                    },
                    onClick = onOpenReflection,
                    enabled = checkInOpen && signals.outcome == null,
                    modifier = Modifier.padding(top = 14.dp),
                    height = 48.dp,
                )
            }
        }
    }
}

@Composable
private fun ReflectionStatsCard(stats: ReflectionStats) {
    Column(modifier = Modifier.padding(top = 22.dp)) {
        SectionLabel("7-day reflection")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReflectionStat(
                value = stats.peacefulDays,
                label = "PEACEFUL",
                color = RuptrColor.Win,
                modifier = Modifier.weight(1f),
            )
            ReflectionStat(
                value = stats.urgesOvercome,
                label = "OVERCOME",
                color = RuptrColor.Warning,
                modifier = Modifier.weight(1f),
            )
            ReflectionStat(
                value = stats.relapses,
                label = "RELAPSE",
                color = RuptrColor.Fail,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = "Based on private reflections and completed RUPTR resets.",
            modifier = Modifier.padding(top = 9.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ReflectionStat(value: Int, label: String, color: Color, modifier: Modifier = Modifier) {
    RuptrCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 13.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value.toString(),
                color = color,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = label,
                color = color,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BlockModeButton(
    enabled: Boolean,
    detectorReady: Boolean,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.padding(top = 12.dp)) {
        RuptrPrimaryButton(
            text = when {
                enabled -> "BLOCK MODE IS ON - TAP TO END"
                detectorReady -> "START BLOCK MODE"
                else -> "SET UP BLOCK MODE"
            },
            onClick = onClick,
        )
        Text(
            text = when {
                enabled -> "Only your chosen apps are available right now."
                detectorReady -> "Keep only your chosen apps available during a focused stretch."
                else -> "Enable the Accessibility detector first, then choose your allowed apps."
            },
            modifier = Modifier.padding(top = 8.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "RUPTR",
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.titleLarge,
            letterSpacing = MaterialTheme.typography.labelLarge.letterSpacing,
        )
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Open settings",
                tint = RuptrColor.MutedText,
            )
        }
    }
}

@Composable
private fun ProtectionCard(status: ProtectionStatus, onOpenSettings: () -> Unit) {
    RuptrCard(onClick = onOpenSettings) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(status.allActive)
            Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
                Text(
                    text = if (status.allActive) "PROTECTION ACTIVE" else "PROTECTION SETUP NEEDED",
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = if (status.allActive) "Three layers are watching." else "Finish setup to turn on protection.",
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ProtectionChip("A", status.accessibilityActive)
                ProtectionChip("V", status.vpnActive)
                ProtectionChip("S", status.safeSearchActive)
            }
        }
    }
}

@Composable
private fun StreakHero(stats: UserStats) {
    val badge = StreakBadges.earnedFor(stats.currentStreak)
    Column(modifier = Modifier.padding(top = 28.dp)) {
        SectionLabel("Current streak")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stats.currentStreak.toString(),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.displayLarge,
            )
            Text(
                text = " ϟ",
                color = RuptrColor.Fire,
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        Text(
            text = "days of choosing the next right move",
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (badge != null) {
            StreakBadgeCard(badge, stats.currentStreak)
        }
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(RuptrColor.Raised),
        )
    }
}

@Composable
private fun StreakBadgeCard(badge: StreakBadge, streakDays: Int) {
    RuptrCard(modifier = Modifier.padding(top = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GrowthBadgeIllustration(
                stage = badge.growthStage,
                modifier = Modifier.size(58.dp),
            )
            Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
                Text(
                    text = "${badge.title} BADGE",
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = badge.message,
                    modifier = Modifier.padding(top = 3.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = if (streakDays >= 100) "100+" else if (badge.thresholdDays == 0) "START" else "${badge.thresholdDays}+",
                color = RuptrColor.Streak,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun GrowthBadgeIllustration(stage: GrowthStage, modifier: Modifier = Modifier) {
    val growth = RuptrColor.Fire
    val soil = RuptrColor.Streak
    val trunk = RuptrColor.MutedText
    val leafHighlight = RuptrColor.Win
    val ground = RuptrColor.Dim
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val groundY = height * 0.82f
        val centerX = width / 2f
        drawLine(
            color = ground,
            start = Offset(width * 0.12f, groundY),
            end = Offset(width * 0.88f, groundY),
            strokeWidth = width * 0.045f,
        )
        when (stage) {
            GrowthStage.SEED -> drawCircle(
                color = soil,
                radius = width * 0.12f,
                center = Offset(centerX, groundY - width * 0.06f),
            )

            GrowthStage.SPROUT -> {
                drawLine(growth, Offset(centerX, groundY), Offset(centerX, height * 0.43f), width * 0.07f)
                drawOval(growth, Offset(centerX, height * 0.39f), Size(width * 0.23f, height * 0.14f))
                drawOval(growth, Offset(centerX - width * 0.23f, height * 0.48f), Size(width * 0.23f, height * 0.14f))
            }

            GrowthStage.SAPLING -> {
                drawLine(trunk, Offset(centerX, groundY), Offset(centerX, height * 0.30f), width * 0.09f)
                drawOval(growth, Offset(centerX - width * 0.08f, height * 0.18f), Size(width * 0.34f, height * 0.25f))
                drawOval(leafHighlight, Offset(centerX - width * 0.29f, height * 0.35f), Size(width * 0.30f, height * 0.20f))
            }

            GrowthStage.YOUNG_TREE -> drawTree(
                trunk = trunk,
                foliage = growth,
                highlight = leafHighlight,
                canopyScale = 0.72f,
            )

            GrowthStage.STRONG_TREE -> drawTree(
                trunk = trunk,
                foliage = growth,
                highlight = leafHighlight,
                canopyScale = 0.92f,
            )

            GrowthStage.CANOPY -> drawTree(
                trunk = trunk,
                foliage = growth,
                highlight = leafHighlight,
                canopyScale = 1.12f,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTree(
    trunk: Color,
    foliage: Color,
    highlight: Color,
    canopyScale: Float,
) {
    val width = size.width
    val height = size.height
    val groundY = height * 0.82f
    val centerX = width / 2f
    drawLine(trunk, Offset(centerX, groundY), Offset(centerX, height * 0.28f), width * 0.12f)
    drawLine(trunk, Offset(centerX, height * 0.58f), Offset(width * 0.27f, height * 0.43f), width * 0.075f)
    drawLine(trunk, Offset(centerX, height * 0.52f), Offset(width * 0.72f, height * 0.35f), width * 0.075f)
    val canopy = width * 0.30f * canopyScale
    drawCircle(foliage, canopy, Offset(centerX, height * 0.31f))
    drawCircle(foliage, canopy * 0.86f, Offset(width * 0.32f, height * 0.43f))
    drawCircle(foliage, canopy * 0.86f, Offset(width * 0.69f, height * 0.43f))
    if (canopyScale >= 1f) {
        drawCircle(highlight, canopy * 0.45f, Offset(width * 0.44f, height * 0.19f))
        drawCircle(highlight, canopy * 0.38f, Offset(width * 0.76f, height * 0.28f))
    }
}

@Composable
private fun ActivitySection(days: List<DayActivity>, bestStreak: Int) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        SectionLabel("Last 7 days")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            days.forEach { day ->
                ActivityCell(day, Modifier.weight(1f))
            }
        }
        Text(
            text = "BEST STREAK: $bestStreak days",
            modifier = Modifier.padding(top = 12.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ActivityCell(day: DayActivity, modifier: Modifier = Modifier) {
    val fill = when (day.state) {
        ActivityState.WIN -> RuptrColor.Fire
        ActivityState.FAIL -> RuptrColor.Dim
        ActivityState.EMPTY -> RuptrColor.Raised
        ActivityState.FUTURE -> RuptrColor.Raised
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(fill),
            contentAlignment = Alignment.Center,
        ) {
            if (day.state == ActivityState.FAIL) {
                Text("×", color = RuptrColor.MutedText, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Text(
            text = day.label,
            modifier = Modifier.padding(top = 6.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
