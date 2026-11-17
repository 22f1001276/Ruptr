package com.ruptr.app.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ruptr.app.R
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.StatusDot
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

    when (page) {
        OnboardingPage.WELCOME -> WelcomeScreen(onStart = { pageName = OnboardingPage.PROBLEM.name })

        OnboardingPage.PROBLEM -> OnboardingLayout(
            step = "01 / 04",
            title = "Why blockers\nfail you",
            actionLabel = "Continue",
            onAction = { pageName = OnboardingPage.METHOD.name },
        ) {
            Text(
                text = "When an urge peaks, a generic block is easy to work around. RUPTR changes the next two minutes instead.",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(28.dp))
            FrictionCard("Generic blockers", "They can interrupt harmless browsing or miss the moment that matters.")
            Spacer(Modifier.height(10.dp))
            FrictionCard("Screen limits", "I can disable this.")
            Spacer(Modifier.height(10.dp))
            FrictionCard(
                title = "RUPTR",
                detail = "Interrupt the loop and redirect the energy.",
                highlighted = true,
            )
        }

        OnboardingPage.METHOD -> OnboardingLayout(
            step = "02 / 04",
            title = "How RUPTR\nworks",
            actionLabel = "Make it personal",
            onAction = { pageName = OnboardingPage.GOAL.name },
        ) {
            Text(
                text = "When a browser trigger is detected, the goal is not shame. It is a fast, physical change of state.",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(28.dp))
            TimelineStep("1", "Trigger detected", "A browser match raises the interruption; DNS blocks quietly.")
            TimelineStep("2", "Pick your space", "Open room or closed space sets the challenge context.")
            TimelineStep("3", "Two minutes", "A physical or mental reset breaks the momentum.")
            TimelineStep("4", "Log the result", "A win or reset becomes useful data, not a verdict.", isLast = true)
        }

        OnboardingPage.GOAL -> OnboardingLayout(
            step = "03 / 04",
            title = "What are you\nbuilding toward?",
            actionLabel = if (personalGoal.isBlank()) "Skip for now" else "Save goal",
            onAction = {
                onSaveGoal(personalGoal)
                pageName = OnboardingPage.SETUP.name
            },
        ) {
            Text(
                text = "Optional. A goal can make the Urge Hit screen feel like a reminder of what matters, not a restriction.",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
            OutlinedTextField(
                value = personalGoal,
                onValueChange = { personalGoal = it.take(180) },
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                label = { Text("My goal (optional)") },
                placeholder = { Text("For example: I want calm, focus, and a better tomorrow.") },
                minLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RuptrColor.Fire,
                    focusedLabelColor = RuptrColor.Fire,
                    unfocusedBorderColor = RuptrColor.Dim,
                    cursorColor = RuptrColor.Fire,
                ),
            )
            Text(
                text = "You can add or change this later in Settings.",
                modifier = Modifier.padding(top = 10.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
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
            OnboardingLayout(
                step = "04 / 04",
                title = "BUILD YOUR\nSHIELD",
                actionLabel = when {
                    setupComplete -> "Enter RUPTR"
                    setupNeedsVpnRetry -> "Retry VPN permission"
                    setupWaitingForNetwork -> "Retry DNS Shield"
                    setupRequested -> "Continue in Android settings"
                    else -> "Enable all protection"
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
            ) {
            Text(
                text = "One first-run action asks Android for notifications, private VPN access, and browser detector access in sequence. RUPTR keeps each choice until you change it in Android settings.",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (verifyingProtection) {
                SetupVerificationCard()
            } else if (setupNeedsVpnRetry) {
                Text(
                    text = "VPN permission was not granted. Retry it when you are ready; Android needs this one confirmation to run the local DNS shield.",
                    modifier = Modifier.padding(top = 12.dp),
                    color = RuptrColor.Warning,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (setupWaitingForNetwork) {
                Text(
                    text = "DNS Shield is paused while Android finishes validating this connection. Complete any Wi-Fi sign-in, then retry.",
                    modifier = Modifier.padding(top = 12.dp),
                    color = RuptrColor.Warning,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (setupRequested && !setupComplete) {
                Text(
                    text = "Complete Android's remaining approval, then return here. RUPTR will verify each live layer automatically.",
                    modifier = Modifier.padding(top = 12.dp),
                    color = RuptrColor.Win,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(20.dp))
            SetupCard(
                number = "1",
                title = "Protection coordinator",
                detail = "Keeps RUPTR's visible protection notification available for interruptions.",
                isActive = coordinatorActive,
                actionLabel = if (coordinatorActive) "Coordinator running" else "Start coordinator",
                onAction = onStartCoordinator,
            )
            Spacer(Modifier.height(10.dp))
            SetupCard(
                number = "2",
                title = "Browser detector",
                detail = "Checks browser address bars and app search boxes for explicit searches. Nothing you type is stored.",
                isActive = accessibilityActive,
                actionLabel = if (accessibilityActive) "Manage access" else "Enable detector",
                onAction = onOpenAccessibilitySettings,
            )
            Spacer(Modifier.height(10.dp))
            SetupCard(
                number = "3",
                title = "DNS Shield",
                detail = "Connects the IPv4 and IPv6 DNS layer to the active network. Your normal traffic stays on its current network.",
                isActive = dnsShieldReady,
                actionLabel = when {
                    vpnActive -> "DNS Shield active"
                    dnsShieldReady -> "DNS Shield ready"
                    dnsShieldWaitingForNetwork -> "Retry DNS Shield"
                    else -> "Enable DNS Shield"
                },
                actionEnabled = !dnsShieldReady,
                onAction = onToggleVpn,
            )
            Text(
                text = "RUPTR has no browsing-data server. Your rules and interruption records stay on this device.",
                modifier = Modifier.padding(top = 20.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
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
                .systemBarsPadding()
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
                text = "When an urge hits, RUPTR steps in and gives you two minutes to choose differently.",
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
                Text(text = "Get started", style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun OnboardingLayout(
    step: String,
    title: String,
    actionLabel: String,
    actionLoading: Boolean = false,
    onAction: () -> Unit,
    content: @Composable () -> Unit,
) {
    var contentVisible by remember(step) { mutableStateOf(false) }
    LaunchedEffect(step) { contentVisible = true }

    Scaffold(
        containerColor = RuptrColor.Void,
        bottomBar = {
            Surface(color = RuptrColor.Void) {
                if (actionLoading) {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = RuptrColor.Raised,
                            disabledContentColor = RuptrColor.PrimaryText,
                        ),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = RuptrColor.Fire,
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Verifying protection",
                            modifier = Modifier.padding(start = 10.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    RuptrPrimaryButton(
                        text = actionLabel,
                        onClick = onAction,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        height = 56.dp,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
            .padding(padding)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            OnboardingHeader(step)
            Text(
                text = title,
                modifier = Modifier.padding(top = 28.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            FireRule(Modifier.padding(top = 16.dp), width = 40.dp)
            Spacer(Modifier.height(28.dp))
            AnimatedVisibility(
                visible = contentVisible,
                enter = fadeIn(animationSpec = tween(180, delayMillis = 50)) +
                    expandVertically(animationSpec = tween(260, delayMillis = 50)),
                exit = fadeOut(animationSpec = tween(100)) +
                    shrinkVertically(animationSpec = tween(160)),
            ) {
                Column {
                    content()
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SetupVerificationCard() {
    RuptrCard(modifier = Modifier.padding(top = 16.dp)) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = RuptrColor.Fire,
                strokeWidth = 2.5.dp,
            )
            Column(modifier = Modifier.padding(start = 14.dp)) {
                Text(
                    text = "Permission confirmed",
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = "Checking the live DNS shield and protection coordinator. This usually takes a moment.",
                    modifier = Modifier.padding(top = 3.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun OnboardingHeader(step: String) {
    val currentStep = step.substringBefore(" /").toIntOrNull()?.coerceIn(1, 4) ?: 1
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(RuptrColor.Raised, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ruptr_mark),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = Color.Unspecified,
            )
        }
        Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
            Text(
                text = "RUPTR",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "A calmer next step",
                modifier = Modifier.padding(top = 2.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Surface(
            color = RuptrColor.Raised,
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "Step $currentStep of 4",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                color = RuptrColor.Fire,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .background(
                        color = if (index < currentStep) RuptrColor.Fire else RuptrColor.Dim,
                        shape = RoundedCornerShape(50),
                    ),
            )
        }
    }
}

@Composable
private fun FrictionCard(title: String, detail: String, highlighted: Boolean = false) {
    RuptrCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (highlighted) RuptrColor.Raised else RuptrColor.Surface)
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(if (highlighted) RuptrColor.Fire else RuptrColor.Dim, RoundedCornerShape(50)),
            )
            Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                text = title,
                color = if (highlighted) RuptrColor.Fire else RuptrColor.PrimaryText,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = detail,
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            }
        }
    }
}

@Composable
private fun TimelineStep(number: String, title: String, detail: String, isLast: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(RuptrColor.Fire, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(number, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelMedium)
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(RuptrColor.Dim),
                )
            }
        }
        Column(modifier = Modifier.padding(start = 14.dp, top = 2.dp, bottom = if (isLast) 0.dp else 12.dp)) {
            Text(text = title, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
            Text(
                text = detail,
                modifier = Modifier.padding(top = 3.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SetupCard(
    number: String,
    title: String,
    detail: String,
    isActive: Boolean,
    actionLabel: String,
    actionEnabled: Boolean = true,
    onAction: () -> Unit,
) {
    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = number,
                    modifier = Modifier.width(28.dp),
                    color = RuptrColor.Fire,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelLarge,
                )
                StatusDot(isActive)
            }
            Text(
                text = detail,
                modifier = Modifier.padding(top = 10.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onAction,
                enabled = actionEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) RuptrColor.Raised else RuptrColor.PrimaryButton,
                    contentColor = if (isActive) RuptrColor.PrimaryText else RuptrColor.OnPrimaryButton,
                ),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private enum class OnboardingPage { WELCOME, PROBLEM, METHOD, GOAL, SETUP }
