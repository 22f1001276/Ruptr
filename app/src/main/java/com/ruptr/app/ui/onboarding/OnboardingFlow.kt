package com.ruptr.app.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
                contentDescription = "RUPTR shield",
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
                text = "RUPTURE THE LOOP",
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
    var pageName by rememberSaveable { mutableStateOf(OnboardingPage.PROBLEM.name) }
    val page = OnboardingPage.valueOf(pageName)
    var personalGoal by rememberSaveable { mutableStateOf("") }
    var setupRequested by rememberSaveable { mutableStateOf(false) }

    when (page) {
        OnboardingPage.PROBLEM -> OnboardingLayout(
            step = "01 / 04",
            title = "WHY BLOCKERS\nFAIL YOU",
            actionLabel = "CONTINUE",
            onAction = { pageName = OnboardingPage.METHOD.name },
        ) {
            Text(
                text = "When an urge peaks, a generic block is easy to work around. RUPTR changes the next two minutes instead.",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(28.dp))
            FrictionCard("GENERIC BLOCKERS", "They can interrupt harmless browsing or miss the moment that matters.")
            Spacer(Modifier.height(10.dp))
            FrictionCard("SCREEN LIMITS", "I can disable this.")
            Spacer(Modifier.height(10.dp))
            FrictionCard(
                title = "RUPTR",
                detail = "Interrupt the loop and redirect the energy.",
                highlighted = true,
            )
        }

        OnboardingPage.METHOD -> OnboardingLayout(
            step = "02 / 04",
            title = "HOW RUPTR\nWORKS",
            actionLabel = "MAKE IT PERSONAL",
            onAction = { pageName = OnboardingPage.GOAL.name },
        ) {
            Text(
                text = "When a browser trigger is detected, the goal is not shame. It is a fast, physical change of state.",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(28.dp))
            TimelineStep("1", "TRIGGER DETECTED", "A browser match raises the interruption; DNS blocks quietly.")
            TimelineStep("2", "PICK YOUR SPACE", "Open room or closed space sets the challenge context.")
            TimelineStep("3", "TWO MINUTES", "A physical or mental reset breaks the momentum.")
            TimelineStep("4", "LOG THE RESULT", "A win or reset becomes useful data, not a verdict.", isLast = true)
        }

        OnboardingPage.GOAL -> OnboardingLayout(
            step = "03 / 04",
            title = "WHAT ARE YOU\nBUILDING TOWARD?",
            actionLabel = if (personalGoal.isBlank()) "SKIP FOR NOW" else "SAVE GOAL",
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
                    setupComplete -> "ENTER RUPTR"
                    setupNeedsVpnRetry -> "RETRY VPN PERMISSION"
                    setupWaitingForNetwork -> "RETRY DNS SHIELD"
                    setupRequested -> "CONTINUE IN ANDROID SETTINGS"
                    else -> "ENABLE ALL PROTECTION"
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
                title = "PROTECTION COORDINATOR",
                detail = "Keeps RUPTR's visible protection notification available for interruptions.",
                isActive = coordinatorActive,
                actionLabel = if (coordinatorActive) "COORDINATOR RUNNING" else "START COORDINATOR",
                onAction = onStartCoordinator,
            )
            Spacer(Modifier.height(10.dp))
            SetupCard(
                number = "2",
                title = "BROWSER DETECTOR",
                detail = "Checks selected browsers as an explicit search is entered. No page text is stored.",
                isActive = accessibilityActive,
                actionLabel = if (accessibilityActive) "MANAGE ACCESS" else "ENABLE DETECTOR",
                onAction = onOpenAccessibilitySettings,
            )
            Spacer(Modifier.height(10.dp))
            SetupCard(
                number = "3",
                title = "DNS SHIELD",
                detail = "Connects the IPv4 and IPv6 DNS layer to the active network. Your normal traffic stays on its current network.",
                isActive = dnsShieldReady,
                actionLabel = when {
                    vpnActive -> "DNS SHIELD ACTIVE"
                    dnsShieldReady -> "DNS SHIELD READY"
                    dnsShieldWaitingForNetwork -> "RETRY DNS SHIELD"
                    else -> "ENABLE DNS SHIELD"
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
                            text = "VERIFYING PROTECTION",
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
                    text = "PERMISSION CONFIRMED",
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
                text = "STEP $currentStep OF 4",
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

private enum class OnboardingPage { PROBLEM, METHOD, GOAL, SETUP }
