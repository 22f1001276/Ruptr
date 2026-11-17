package com.ruptr.app.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruptr.app.ActivityState
import com.ruptr.app.DayActivity
import com.ruptr.app.HomeUiState
import com.ruptr.app.MainViewModel
import com.ruptr.app.ProtectionStatus
import com.ruptr.app.ReflectionStats
import com.ruptr.app.data.DailyCheckInPolicy
import com.ruptr.app.data.DailyReflectionOutcome
import com.ruptr.app.data.DailyReflectionPreferences
import com.ruptr.app.data.UserStats
import android.os.Build
import com.ruptr.app.services.BlockModePreferences
import com.ruptr.app.services.ProtectionPreferences
import com.ruptr.app.services.ScreenContentClassifier
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.RuptrUrgeButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.components.StatusDot
import com.ruptr.app.ui.components.calmCase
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
            // Always within thumb reach, and the only warm-colored control on the screen.
            Surface(color = RuptrColor.Void) {
                RuptrUrgeButton(
                    text = "I feel an urge",
                    onClick = onTrigger,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 22.dp),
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
            DawnHero(state.stats)
            BadgeNote(state.stats)
            ProtectionRow(state.protection, onOpenSettings)
            ScreenGuardPrompt()
            WeekSection(state.activity, state.stats.bestStreak)
            DailyCheckInCard(
                recordedOutcome = state.todayReflectionOutcome,
                onOpenReflection = onOpenReflection,
            )
            ReflectionSummary(state.reflectionStats)
            BlockModeCard(
                enabled = blockModeEnabled,
                detectorReady = state.protection.accessibilityActive,
                onClick = onToggleBlockMode,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "RUPTR",
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.headlineMedium,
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

/**
 * The streak as a sunrise. The sun starts on the horizon at each badge and is fully up by the
 * next one, so progress is something that rises instead of a number that can only be lost.
 */
@Composable
private fun DawnHero(stats: UserStats) {
    val days = stats.currentStreak
    val badge = StreakBadges.earnedFor(days) ?: StreakBadges.SEED
    val next = StreakBadges.nextAfter(days)
    val target = StreakBadges.progressToNext(days)
    var risen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { risen = true }
    val progress by animateFloatAsState(
        targetValue = if (risen) target else 0f,
        animationSpec = tween(durationMillis = 1_100, easing = FastOutSlowInEasing),
        label = "sunrise",
    )
    val sky = Brush.verticalGradient(
        0f to RuptrColor.SkyTop,
        0.62f to RuptrColor.SkyMid,
        1f to RuptrColor.SkyLow,
    )
    val sun = RuptrColor.Sun
    val ground = RuptrColor.Ground
    val unit = if (days == 1) "day clear" else "days clear"
    val nextLine = when {
        next == null -> "Every day here is yours"
        next.thresholdDays - days == 1 -> "1 day to ${next.title.calmCase()}"
        else -> "${next.thresholdDays - days} days to ${next.title.calmCase()}"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(264.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(sky)
            .clearAndSetSemantics {
                contentDescription = "$days $unit. ${badge.title.calmCase()} badge. $nextLine."
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val hill = 64.dp.toPx()
            val horizon = size.height - hill * 0.72f
            val radius = 58.dp.toPx()
            val center = Offset(
                x = size.width * 0.74f,
                y = horizon + radius * 0.45f - progress * radius * 1.55f,
            )
            drawCircle(sun.copy(alpha = 0.10f), radius * 1.7f, center)
            drawCircle(sun.copy(alpha = 0.18f), radius * 1.32f, center)
            drawCircle(sun, radius, center)
            drawOval(
                color = ground,
                topLeft = Offset(-size.width * 0.2f, size.height - hill),
                size = Size(size.width * 1.4f, hill * 2.4f),
            )
        }
        Column(modifier = Modifier.padding(start = 22.dp, top = 14.dp)) {
            Text(
                text = days.toString(),
                color = RuptrColor.OnSky,
                style = MaterialTheme.typography.displayLarge,
            )
            Text(
                text = unit,
                color = RuptrColor.OnSkyMuted,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = badge.title.calmCase(),
                color = OnGround,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = nextLine,
                color = OnGround.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Light text for the hill in both themes; the hill is a deep green in each. */
private val OnGround = Color(0xFFF3F8F3)

@Composable
private fun BadgeNote(stats: UserStats) {
    val badge = StreakBadges.earnedFor(stats.currentStreak) ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GrowthBadgeIllustration(stage = badge.growthStage, modifier = Modifier.size(44.dp))
        Text(
            text = badge.message,
            modifier = Modifier.padding(start = 12.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ProtectionRow(status: ProtectionStatus, onOpenSettings: () -> Unit) {
    val layersOn = listOf(status.accessibilityActive, status.vpnActive, status.safeSearchActive).count { it }
    RuptrCard(modifier = Modifier.padding(top = 16.dp), onClick = onOpenSettings) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(isActive = status.allActive, inactiveColor = RuptrColor.Warning)
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    text = if (status.allActive) "Protection is on" else "Finish setting up protection",
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!status.allActive) {
                    Text(
                        text = "Tap to turn on the remaining layers.",
                        color = RuptrColor.MutedText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Text(
                text = "$layersOn of 3 layers",
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * Screen Guard takes screenshots, so it is never switched on silently. Until the person turns
 * it on, the home screen says so and explains what turning it on means.
 */
@Composable
private fun ScreenGuardPrompt() {
    val context = LocalContext.current.applicationContext
    val available = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ScreenContentClassifier.isModelBundled(context)
    }
    var enabled by remember { mutableStateOf(ProtectionPreferences.screenGuardEnabled(context)) }
    if (!available || enabled) return
    RuptrCard(modifier = Modifier.padding(top = 12.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                text = "Screen Guard is off",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Turn it on to catch explicit video and images on screen, even when no search " +
                    "led to them. RUPTR checks a screenshot every few seconds on this phone and " +
                    "discards it straight away. Nothing is saved or sent.",
                modifier = Modifier.padding(top = 6.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            RuptrSecondaryButton(
                text = "Turn on Screen Guard",
                onClick = {
                    ProtectionPreferences.setScreenGuardEnabled(context, true)
                    enabled = true
                },
                modifier = Modifier.padding(top = 14.dp),
            )
        }
    }
}

@Composable
private fun WeekSection(days: List<DayActivity>, bestStreak: Int) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("This week")
            Text(
                text = if (bestStreak == 1) "Best streak: 1 day" else "Best streak: $bestStreak days",
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            days.forEach { day -> DayMark(day) }
        }
    }
}

/**
 * A clear day is a filled green mark. A reset day is an open dusk ring: visible and honest,
 * but never a red cross.
 */
@Composable
private fun DayMark(day: DayActivity) {
    val shape = CircleShape
    val mark = when (day.state) {
        ActivityState.WIN -> Modifier.background(RuptrColor.Fire, shape)
        ActivityState.FAIL -> Modifier.border(2.dp, RuptrColor.Reset, shape)
        ActivityState.EMPTY, ActivityState.FUTURE -> Modifier.background(RuptrColor.Raised, shape)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(34.dp).then(mark))
        Text(
            text = day.label.calmCase(),
            modifier = Modifier.padding(top = 6.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun DailyCheckInCard(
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
    RuptrCard(modifier = Modifier.padding(top = 24.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                text = when {
                    signals.outcome == DailyReflectionOutcome.PEACEFUL -> "A peaceful day"
                    signals.outcome == DailyReflectionOutcome.OVERCAME -> "You overcame an urge"
                    signals.outcome == DailyReflectionOutcome.RELAPSE -> "Today is a reset"
                    !checkInOpen -> "Reflection opens at 8 PM"
                    else -> "How was today?"
                },
                color = when (signals.outcome) {
                    DailyReflectionOutcome.PEACEFUL, DailyReflectionOutcome.OVERCAME -> RuptrColor.Win
                    DailyReflectionOutcome.RELAPSE -> RuptrColor.Reset
                    null -> RuptrColor.PrimaryText
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = when {
                    signals.outcome == DailyReflectionOutcome.PEACEFUL -> "A calm close to the day. Your streak continues."
                    signals.outcome == DailyReflectionOutcome.OVERCAME -> "You felt the urge and chose a healthier next step. Your streak continues."
                    signals.outcome == DailyReflectionOutcome.RELAPSE -> "Honesty protects the next decision. Tomorrow starts a new streak."
                    !checkInOpen -> "A short, private check-in. It uses only what RUPTR saw on this phone, never your browsing history."
                    else -> "Choose the honest answer. RUPTR checks today's protection signals before it counts the day."
                },
                modifier = Modifier.padding(top = 6.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (checkInOpen && signals.outcome == null) {
                RuptrPrimaryButton(
                    text = "Reflect on today",
                    onClick = onOpenReflection,
                    modifier = Modifier.padding(top = 16.dp),
                    height = 50.dp,
                )
            }
        }
    }
}

/** Three plain figures, not three cards: the week reads as one sentence about the person. */
@Composable
private fun ReflectionSummary(stats: ReflectionStats) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        SectionLabel("Last 7 days of reflection")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReflectionFigure(stats.peacefulDays, "peaceful", RuptrColor.Win, Modifier.weight(1f))
            ReflectionFigure(stats.urgesOvercome, "urges overcome", RuptrColor.Focus, Modifier.weight(1f))
            ReflectionFigure(
                value = stats.relapses,
                label = if (stats.relapses == 1) "reset" else "resets",
                color = RuptrColor.Reset,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ReflectionFigure(value: Int, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = value.toString(), color = color, style = MaterialTheme.typography.displayMedium)
        Text(text = label, color = RuptrColor.MutedText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BlockModeCard(
    enabled: Boolean,
    detectorReady: Boolean,
    onClick: () -> Unit,
) {
    RuptrCard(modifier = Modifier.padding(top = 24.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                text = if (enabled) "Block mode is on" else "Block mode",
                color = if (enabled) RuptrColor.Win else RuptrColor.PrimaryText,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = when {
                    enabled -> "Only your chosen apps are available right now."
                    detectorReady -> "Keep only your chosen apps available during a focused stretch."
                    else -> "Turn on the browser detector first, then choose your allowed apps."
                },
                modifier = Modifier.padding(top = 6.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            RuptrSecondaryButton(
                text = when {
                    enabled -> "End block mode"
                    detectorReady -> "Start block mode"
                    else -> "Set up block mode"
                },
                onClick = onClick,
                modifier = Modifier.padding(top = 14.dp),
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
