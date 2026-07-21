package com.ruptr.app.ui.overlay

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ruptr.app.data.SupportPlan
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import kotlinx.coroutines.delay

enum class UrgeStrength { GONE, WEAKER, STILL_STRONG }

enum class InterventionKind { CALL_FRIEND, PERSONAL_REMINDER, WORKOUT, WALK, JOURNAL }

data class SecondIntervention(
    val id: String,
    val kind: InterventionKind,
    val title: String,
    val detail: String,
    val durationSeconds: Int = 0,
)

object SecondInterventionCatalog {
    fun available(plan: SupportPlan): List<SecondIntervention> = buildList {
        if (plan.hasTrustedFriend) {
            add(
                SecondIntervention(
                    id = "call_friend",
                    kind = InterventionKind.CALL_FRIEND,
                    title = "CALL ${plan.friendName.uppercase()}",
                    detail = "A real voice can interrupt the loop. You only need to say: I need a quick reset.",
                ),
            )
        }
        if (plan.hasPersonalReminder) {
            add(
                SecondIntervention(
                    id = "personal_reminder",
                    kind = InterventionKind.PERSONAL_REMINDER,
                    title = "READ YOUR REMINDER",
                    detail = "Return to the words you wrote for this exact moment.",
                ),
            )
        }
        add(
            SecondIntervention(
                id = "workout",
                kind = InterventionKind.WORKOUT,
                title = "10-MINUTE WORKOUT",
                detail = "Choose squats, push-ups, lunges, or a fast circuit. Change your physical state.",
                durationSeconds = 10 * 60,
            ),
        )
        add(
            SecondIntervention(
                id = "walk",
                kind = InterventionKind.WALK,
                title = "5-MINUTE WALK",
                detail = "Leave the screen and walk with purpose. Notice five things around you.",
                durationSeconds = 5 * 60,
            ),
        )
        add(
            SecondIntervention(
                id = "journal",
                kind = InterventionKind.JOURNAL,
                title = "2-MINUTE JOURNAL",
                detail = "Write: what am I feeling, what do I need, and what will help in the next ten minutes?",
                durationSeconds = 2 * 60,
            ),
        )
    }
}

@Composable
fun UrgeCheckInScreen(
    plan: SupportPlan,
    isFollowUp: Boolean,
    onResolved: (UrgeStrength) -> Unit,
    onStillStrong: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 44.dp),
    ) {
        SectionLabel(if (isFollowUp) "Second check-in" else "Two minutes complete")
        Text(
            text = "How strong is\nthe urge now?",
            modifier = Modifier.padding(top = 12.dp),
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = "Answer honestly. RUPTR will change the next step instead of sending you through the same reset again.",
            modifier = Modifier.padding(top = 12.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (plan.personalGoal.isNotBlank()) {
            Spacer(Modifier.height(18.dp))
            RecoveryGoalCard(plan.personalGoal)
        }
        Spacer(Modifier.height(32.dp))
        StrengthOption("GONE", "I have space to choose what is next.", RuptrColor.Win) {
            onResolved(UrgeStrength.GONE)
        }
        Spacer(Modifier.height(12.dp))
        StrengthOption("WEAKER", "It is still there, but I am back in control.", RuptrColor.Focus) {
            onResolved(UrgeStrength.WEAKER)
        }
        Spacer(Modifier.height(12.dp))
        StrengthOption("STILL STRONG", "I need a different kind of support now.", RuptrColor.Warning, onStillStrong)
    }
}

@Composable
private fun StrengthOption(title: String, detail: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    RuptrCard(onClick = onClick) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(text = title, color = color, style = MaterialTheme.typography.labelLarge)
            Text(
                text = detail,
                modifier = Modifier.padding(top = 5.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
fun SecondInterventionScreen(plan: SupportPlan, onChoose: (SecondIntervention) -> Unit) {
    val options = remember(plan) { SecondInterventionCatalog.available(plan) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 44.dp),
    ) {
        SectionLabel("A different reset")
        Text(
            text = "You do not have\nto white-knuckle this.",
            modifier = Modifier.padding(top = 12.dp),
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = "Choose a second intervention. It is deliberately different from the first one.",
            modifier = Modifier.padding(top = 12.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (plan.personalGoal.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            RecoveryGoalCard(plan.personalGoal)
        }
        Spacer(Modifier.height(20.dp))
        options.forEach { option ->
            RuptrCard(onClick = { onChoose(option) }) {
                Column(modifier = Modifier.padding(15.dp)) {
                    Text(text = option.title, color = RuptrColor.Fire, style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = option.detail,
                        modifier = Modifier.padding(top = 4.dp),
                        color = RuptrColor.PrimaryText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
        }
    }
}

@Composable
private fun RecoveryGoalCard(goal: String) {
    RuptrCard {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("WHAT YOU ARE BUILDING", color = RuptrColor.Fire, style = MaterialTheme.typography.labelMedium)
            Text(
                text = goal,
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
fun InterventionScreen(
    intervention: SecondIntervention,
    plan: SupportPlan,
    onComplete: () -> Unit,
) {
    val context = LocalContext.current
    var started by remember { mutableStateOf(false) }
    var timeLeft by remember(intervention.id) { mutableIntStateOf(intervention.durationSeconds) }

    LaunchedEffect(started, timeLeft) {
        if (!started || timeLeft <= 0) return@LaunchedEffect
        delay(1_000)
        timeLeft -= 1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .padding(horizontal = 20.dp, vertical = 44.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            SectionLabel("Second intervention")
            Text(
                text = intervention.title,
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = intervention.detail,
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (intervention.kind == InterventionKind.PERSONAL_REMINDER) {
                Spacer(Modifier.height(24.dp))
                RuptrCard {
                    Text(
                        text = plan.personalReminder,
                        modifier = Modifier.padding(18.dp),
                        color = RuptrColor.PrimaryText,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
            if (intervention.durationSeconds > 0) {
                Text(
                    text = "%d:%02d".format(timeLeft / 60, timeLeft % 60),
                    modifier = Modifier.padding(top = 32.dp),
                    color = RuptrColor.Focus,
                    style = MaterialTheme.typography.displayMedium,
                )
            }
        }
        when (intervention.kind) {
            InterventionKind.CALL_FRIEND -> {
                Column {
                    RuptrPrimaryButton(
                        text = "OPEN DIALER",
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(plan.friendPhone)}")))
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    RuptrSecondaryButton("I REACHED OUT", onComplete)
                }
            }
            InterventionKind.PERSONAL_REMINDER -> RuptrPrimaryButton("I'M READY TO CONTINUE", onComplete)
            else -> {
                if (!started) {
                    RuptrPrimaryButton("START INTERVENTION", onClick = { started = true })
                } else if (timeLeft == 0) {
                    RuptrPrimaryButton("CHECK IN AGAIN", onClick = onComplete)
                } else {
                    Text(
                        text = "KEEP MOVING. THE URGE DOES NOT GET TO DECIDE THE NEXT MINUTE.",
                        color = RuptrColor.MutedText,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
fun SupportEscalationScreen(plan: SupportPlan, onFinish: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .padding(horizontal = 20.dp, vertical = 44.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            SectionLabel("Keep support close")
            Text(
                text = "You do not need\nto solve this alone.",
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = "Put the phone down, move to a shared space, and give the next ten minutes a different shape.",
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Column {
            if (plan.hasTrustedFriend) {
                RuptrPrimaryButton(
                    text = "CALL ${plan.friendName.uppercase()}",
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(plan.friendPhone)}")))
                    },
                )
                Spacer(Modifier.height(12.dp))
            }
            RuptrSecondaryButton("RETURN TO RUPTR", onFinish)
        }
    }
}
