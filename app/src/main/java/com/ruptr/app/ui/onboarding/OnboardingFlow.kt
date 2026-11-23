package com.ruptr.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruptr.app.R
import com.ruptr.app.ui.theme.RuptrColor

@Composable
fun RuptrSplash() {
    var revealed by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(200),
        label = "splashReveal",
    )
    LaunchedEffect(Unit) { revealed = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ruptr_mark),
                contentDescription = "RUPTR logo",
                modifier = Modifier.size(68.dp),
                tint = Color.Unspecified,
            )
            Text(
                text = "RUPTR",
                modifier = Modifier.padding(top = 16.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.displayMedium,
            )
            Text(
                text = "Rupture the loop",
                modifier = Modifier.padding(top = 6.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
fun OnboardingFlow(
    coordinatorActive: Boolean,
    accessibilityActive: Boolean,
    vpnActive: Boolean,
    dnsShieldReady: Boolean,
    dnsShieldWaitingForNetwork: Boolean,
    vpnPermissionCancelled: Boolean,
    onStartCoordinator: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleVpn: () -> Unit,
    onBeginProtectionSetup: () -> Unit,
    onSaveGoal: (String) -> Unit,
    onComplete: () -> Unit,
) {
    var pageName by rememberSaveable { mutableStateOf(OnboardingPage.WELCOME.name) }
    val page = OnboardingPage.valueOf(pageName)
    var personalGoal by rememberSaveable { mutableStateOf("") }
    var setupRequested by rememberSaveable { mutableStateOf(false) }
    val goBack = { pageName = OnboardingPage.entries[(page.ordinal - 1).coerceAtLeast(0)].name }
    val goNext = { pageName = OnboardingPage.entries[(page.ordinal + 1).coerceAtMost(OnboardingPage.entries.lastIndex)].name }

    // Android's Back steps through the pages instead of leaving the app half set up.
    BackHandler(enabled = page != OnboardingPage.WELCOME, onBack = goBack)

    when (page) {
        OnboardingPage.WELCOME -> WelcomeScreen(onStart = goNext)

        OnboardingPage.NOTICES -> OnboardingPageLayout(
            page = page,
            title = "It notices before you do",
            lead = "Most slips start with one search late at night. RUPTR watches for that moment, on this phone and nowhere else.",
            actionLabel = "Next",
            onAction = goNext,
            onBack = goBack,
        ) {
            FeatureRow(
                icon = Icons.Rounded.Search,
                title = "Search Guard",
                detail = "Catches explicit searches as you type, in browsers and in app search boxes like YouTube or Instagram.",
            )
            FeatureRow(
                icon = Icons.Rounded.Shield,
                title = "DNS Shield",
                detail = "Blocks more than 160,000 adult sites for every app, quietly. Your banking and UPI apps are left alone.",
            )
            FeatureRow(
                icon = Icons.Rounded.Visibility,
                title = "Screen Guard, if you want it",
                detail = "Checks what's on screen with a model on your phone. No screenshot is ever saved or sent.",
            )
        }

        OnboardingPage.INTERVENES -> OnboardingPageLayout(
            page = page,
            title = "Then it gives you two minutes",
            lead = "No lecture and no shame. When RUPTR steps in, it helps you change your state before the urge peaks.",
            actionLabel = "Next",
            onAction = goNext,
            onBack = goBack,
        ) {
            FeatureRow(
                icon = Icons.Rounded.MeetingRoom,
                title = "Pick your space",
                detail = "Tell RUPTR whether you're in an open room or somewhere private, and the reset fits where you are.",
            )
            FeatureRow(
                icon = Icons.Rounded.Timer,
                title = "A two-minute reset",
                detail = "A short physical or mental challenge that breaks the momentum. Most urges fade inside it.",
            )
            FeatureRow(
                icon = Icons.Rounded.TouchApp,
                title = "\"I feel an urge\"",
                detail = "One button on your home screen starts a reset any time, before anything has been searched.",
            )
        }

        OnboardingPage.REMEMBERS -> OnboardingPageLayout(
            page = page,
            title = "And it remembers the good days",
            lead = "Progress you can see makes the next good day easier to choose.",
            actionLabel = "Next",
            onAction = goNext,
            onBack = goBack,
        ) {
            FeatureRow(
                icon = Icons.Rounded.WbSunny,
                title = "Your streak",
                detail = "Every clear day counts, and badges mark the milestones along the way.",
                tint = RuptrColor.Streak,
            )
            FeatureRow(
                icon = Icons.Rounded.NightsStay,
                title = "A minute at 8 PM",
                detail = "An evening check-in with a thought for the day. Overcoming an urge still keeps your streak.",
                tint = RuptrColor.Streak,
            )
            FeatureRow(
                icon = Icons.Rounded.Lock,
                title = "Hard to undo on a bad night",
                detail = "Removing RUPTR takes a short pause first, so the decision is made calmly, not in the moment.",
                tint = RuptrColor.Streak,
            )
        }

        OnboardingPage.GOAL -> OnboardingPageLayout(
            page = page,
            title = "What are you doing this for?",
            lead = "RUPTR shows your answer back to you in the hardest moments. Optional, private, and easy to change later.",
            actionLabel = if (personalGoal.isBlank()) "Skip for now" else "Save and continue",
            onAction = {
                onSaveGoal(personalGoal)
                goNext()
            },
            onBack = goBack,
        ) {
            OutlinedTextField(
                value = personalGoal,
                onValueChange = { personalGoal = it.take(180) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("For example: to wake up clear-headed and be present for the people I love.")
                },
                minLines = 4,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RuptrColor.Fire,
                    unfocusedBorderColor = RuptrColor.Dim,
                    cursorColor = RuptrColor.Fire,
                    focusedContainerColor = RuptrColor.Surface,
                    unfocusedContainerColor = RuptrColor.Surface,
                ),
            )
            Text(
                text = "${personalGoal.length} / 180",
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End,
            )
        }

        OnboardingPage.SETUP -> {
            // STARTING means the local TUN and validated upstream are ready; waiting for the
            // first browser lookup before letting a person finish onboarding made the setup look
            // frozen even though protection was ready to handle that lookup.
            val setupComplete = coordinatorActive && accessibilityActive && dnsShieldReady
            val setupNeedsVpnRetry = setupRequested && vpnPermissionCancelled && !dnsShieldReady
            val setupWaitingForNetwork = setupRequested && dnsShieldWaitingForNetwork && !dnsShieldReady
            // Accessibility is the last Android-owned permission in the first-run flow. Once it
            // confirms, Android may still need a moment to bind the service and establish DNS.
            // Make that real verification visible instead of leaving stale red indicators.
            val verifyingProtection = setupRequested && accessibilityActive && !setupComplete &&
                !setupNeedsVpnRetry && !setupWaitingForNetwork
            OnboardingPageLayout(
                page = page,
                title = if (setupComplete) "You're protected" else "Turn on protection",
                lead = if (setupComplete) {
                    "Everything is running. RUPTR will stay quiet until it's needed."
                } else {
                    "Android will ask you three times. Here is what each one is for, in plain words."
                },
                actionLabel = when {
                    setupComplete -> "Enter RUPTR"
                    setupNeedsVpnRetry -> "Try the VPN request again"
                    setupWaitingForNetwork -> "Retry DNS Shield"
                    setupRequested -> "Open Android settings"
                    else -> "Turn on protection"
                },
                actionLoading = verifyingProtection,
                onAction = when {
                    setupComplete -> onComplete
                    setupNeedsVpnRetry -> onBeginProtectionSetup
                    setupWaitingForNetwork -> onToggleVpn
                    setupRequested -> onOpenAccessibilitySettings
                    else -> {
                        {
                            setupRequested = true
                            onBeginProtectionSetup()
                        }
                    }
                },
                onBack = goBack,
            ) {
                PermissionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Runs in the background",
                    detail = "A small notification keeps RUPTR awake, and brings the 8 PM check-in.",
                    done = coordinatorActive,
                    onClick = onStartCoordinator.takeIf { !coordinatorActive },
                )
                PermissionRow(
                    icon = Icons.Rounded.Shield,
                    title = "DNS Shield",
                    detail = "Android calls this a VPN. It only filters website names on this phone; your traffic is never sent anywhere.",
                    done = dnsShieldReady,
                    onClick = onToggleVpn.takeIf { !dnsShieldReady },
                )
                PermissionRow(
                    icon = Icons.Rounded.Search,
                    title = "Search Guard",
                    detail = "Android calls this accessibility. It reads address bars and search boxes only to spot explicit searches. Nothing is stored.",
                    done = accessibilityActive,
                    onClick = onOpenAccessibilitySettings,
                )
                val status = when {
                    verifyingProtection -> "Permission given. Checking that everything is running…" to RuptrColor.MutedText
                    setupNeedsVpnRetry -> "The VPN request was declined. RUPTR needs it once to run DNS Shield." to RuptrColor.Warning
                    setupWaitingForNetwork -> "Waiting for your network. Finish any Wi-Fi sign-in, then retry." to RuptrColor.Warning
                    setupRequested && !setupComplete -> "Finish the approval in Android settings, then come back here." to RuptrColor.MutedText
                    else -> null
                }
                status?.let { (message, color) ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(top = 4.dp),
                        color = color,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    text = "RUPTR has no servers that see your browsing. Your rules, records and goal stay on this phone.",
                    modifier = Modifier.padding(top = 20.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/**
 * The first thing a new person sees: the same dawn the home screen uses for the streak, at full
 * size. The sun comes up once as the screen opens, and the promise is stated in one sentence.
 */
@Composable
private fun WelcomeScreen(onStart: () -> Unit) {
    var risen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { risen = true }
    val rise by animateFloatAsState(
        targetValue = if (risen) 1f else 0f,
        animationSpec = tween(durationMillis = 1_400, easing = FastOutSlowInEasing),
        label = "welcomeSunrise",
    )
    val sky = Brush.verticalGradient(
        0f to RuptrColor.SkyTop,
        0.58f to RuptrColor.SkyMid,
        0.78f to RuptrColor.SkyLow,
    )
    val sun = RuptrColor.Sun
    val ground = RuptrColor.Ground
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(sky),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val hillTop = size.height * 0.64f
            val radius = size.width * 0.29f
            val center = Offset(
                x = size.width * 0.66f,
                y = hillTop + radius * 0.9f - rise * radius * 1.25f,
            )
            drawCircle(sun.copy(alpha = 0.09f), radius * 1.62f, center)
            drawCircle(sun.copy(alpha = 0.17f), radius * 1.28f, center)
            drawCircle(sun, radius, center)
            drawOval(
                color = ground,
                topLeft = Offset(-size.width * 0.25f, hillTop),
                size = Size(size.width * 1.5f, size.height * 0.9f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_ruptr_mark),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = Color.Unspecified,
                )
                Text(
                    text = "RUPTR",
                    modifier = Modifier.padding(start = 10.dp),
                    color = RuptrColor.OnSky,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Spacer(Modifier.height(44.dp))
            Text(
                text = "A clearer morning starts tonight.",
                color = RuptrColor.OnSky,
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp, lineHeight = 44.sp),
            )
            Text(
                text = "RUPTR steps in at the moment an urge hits, and gives you two minutes to choose differently.",
                modifier = Modifier
                    .padding(top = 16.dp)
                    .widthIn(max = 300.dp),
                color = RuptrColor.OnSkyMuted,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WelcomeOnGround,
                    contentColor = WelcomeInk,
                ),
            ) {
                Text(text = "Begin", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Private. Everything stays on this phone.",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                color = WelcomeOnGround.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The hill is a deep green in both themes, so what sits on it is the same in both. */
private val WelcomeOnGround = Color(0xFFF3F8F3)
private val WelcomeInk = Color(0xFF12332D)

/**
 * Every page after the welcome: a thin dawn horizon on top, where the sun sits a little higher on
 * each page. It is the progress indicator, so the pages need no step counters or bars.
 */
@Composable
private fun OnboardingPageLayout(
    page: OnboardingPage,
    title: String,
    lead: String,
    actionLabel: String,
    onAction: () -> Unit,
    onBack: () -> Unit,
    actionLoading: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val stepCount = OnboardingPage.entries.size - 1
    val step = page.ordinal
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .imePadding(),
    ) {
        DawnProgress(
            progress = step / stepCount.toFloat(),
            modifier = Modifier.semantics { contentDescription = "Step $step of $stepCount" },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.padding(top = 28.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp, lineHeight = 38.sp),
            )
            Text(
                text = lead,
                modifier = Modifier.padding(top = 12.dp).widthIn(max = 340.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(30.dp))
            Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                content()
            }
            Spacer(Modifier.height(24.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) {
                Text("Back", color = RuptrColor.MutedText, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.width(8.dp))
            if (actionLoading) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .background(RuptrColor.Raised, RoundedCornerShape(50)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = RuptrColor.Fire, strokeWidth = 2.dp)
                    Text(
                        text = "Checking protection",
                        modifier = Modifier.padding(start = 10.dp),
                        color = RuptrColor.PrimaryText,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RuptrColor.PrimaryButton,
                        contentColor = RuptrColor.OnPrimaryButton,
                    ),
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** A strip of the welcome dawn. The sun rises from behind the hill as [progress] goes 0 to 1. */
@Composable
private fun DawnProgress(progress: Float, modifier: Modifier = Modifier) {
    val rise by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "dawnProgress",
    )
    val sky = Brush.verticalGradient(
        0f to RuptrColor.SkyTop,
        0.7f to RuptrColor.SkyMid,
        1f to RuptrColor.SkyLow,
    )
    val sun = RuptrColor.Sun
    val ground = RuptrColor.Ground
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            // Canvas does not clip: without this the hill spills down over the page title.
            .clipToBounds()
            .background(sky),
    ) {
        val hillTop = size.height * 0.72f
        val radius = size.height * 0.2f
        val low = hillTop + radius * 0.6f
        val high = size.height * 0.28f
        val center = Offset(x = size.width * 0.74f, y = low + (high - low) * rise)
        drawCircle(sun.copy(alpha = 0.12f), radius * 1.9f, center)
        drawCircle(sun.copy(alpha = 0.22f), radius * 1.4f, center)
        drawCircle(sun, radius, center)
        drawOval(
            color = ground,
            topLeft = Offset(-size.width * 0.2f, hillTop),
            size = Size(size.width * 1.4f, size.height * 1.2f),
        )
    }
}

/** One feature, said plainly: what it is, and what it does for you. */
@Composable
private fun FeatureRow(
    icon: ImageVector,
    title: String,
    detail: String,
    tint: Color = RuptrColor.Fire,
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(tint.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Text(title, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.titleMedium)
            Text(
                text = detail,
                modifier = Modifier.padding(top = 3.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** A permission Android will ask for, why, and whether it is done. Tapping retries an open one. */
@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    done: Boolean,
    onClick: (() -> Unit)?,
) {
    val clickable = if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(clickable)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(RuptrColor.Fire.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = RuptrColor.Fire, modifier = Modifier.size(22.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 12.dp),
        ) {
            Text(title, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.titleMedium)
            Text(
                text = detail,
                modifier = Modifier.padding(top = 3.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (done) "On" else "Not on yet",
            tint = if (done) RuptrColor.Win else RuptrColor.Dim,
            modifier = Modifier.padding(top = 10.dp).size(24.dp),
        )
    }
}

private enum class OnboardingPage { WELCOME, NOTICES, INTERVENES, REMEMBERS, GOAL, SETUP }
