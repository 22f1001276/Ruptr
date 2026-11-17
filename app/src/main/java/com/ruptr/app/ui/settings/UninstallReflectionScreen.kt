package com.ruptr.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ruptr.app.data.SupportPlan
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.settings.UninstallFriction.Step
import com.ruptr.app.ui.theme.RuptrColor

/**
 * The one way RUPTR is removed on purpose: math checks, a typed commitment, and the user's own
 * goal written out again, before Android's uninstall prompt opens. "Keep RUPTR" is always one tap.
 */
@Composable
fun UninstallReflectionScreen(
    plan: SupportPlan,
    onUninstall: () -> Unit,
    onBack: () -> Unit,
) {
    var stepName by rememberSaveable { mutableStateOf(Step.MATH.name) }
    val step = Step.valueOf(stepName)
    val hasGoal = plan.personalGoal.isNotBlank()
    val advance = { next: Step -> stepName = next.name }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 40.dp),
    ) {
        SectionLabel("Pause before removing · step ${step.ordinal + 1} of ${Step.entries.size}")
        Text(
            text = "Give yourself\none clear minute.",
            modifier = Modifier.padding(top = 12.dp),
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = plan.personalReminder.ifBlank {
                "You installed this support to protect the moments when the next tap feels " +
                    "automatic. Give the future you are building one clear minute before changing " +
                    "a safeguard you chose while calm."
            },
            modifier = Modifier.padding(top = 16.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(24.dp))

        when (step) {
            Step.MATH -> MathStep(onDone = { advance(Step.SENTENCE) })
            Step.SENTENCE -> TypeExactlyStep(
                instruction = "Type this sentence exactly:",
                expected = UninstallFriction.COMMITMENT_SENTENCE,
                onDone = { advance(Step.GOAL) },
            )
            Step.GOAL -> if (hasGoal) {
                TypeExactlyStep(
                    instruction = "This is the goal you set for yourself. Write it out again:",
                    expected = plan.personalGoal,
                    onDone = { advance(Step.CONFIRM) },
                )
            } else {
                ReasonStep(onDone = { advance(Step.CONFIRM) })
            }
            Step.CONFIRM -> Text(
                text = "You have done every step. If you still want to go, Android will ask you " +
                    "to confirm the uninstall.",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        Spacer(Modifier.height(28.dp))
        if (step == Step.CONFIRM) {
            RuptrPrimaryButton(text = "Uninstall RUPTR", onClick = onUninstall)
            Spacer(Modifier.height(12.dp))
        }
        RuptrSecondaryButton("Keep RUPTR", onBack)
    }
}

@Composable
private fun MathStep(onDone: () -> Unit) {
    val challengeSeed = rememberSaveable { System.currentTimeMillis().toInt() }
    val challenges = remember(challengeSeed) { UninstallMathChallengeFactory.createSeries(challengeSeed) }
    var answers by rememberSaveable { mutableStateOf(List(challenges.size) { "" }) }
    val solved = challenges.indices.all { index -> answers[index].toIntOrNull() == challenges[index].answer }

    Text(
        text = "Solve all three math checks:",
        color = RuptrColor.PrimaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
    challenges.forEachIndexed { index, challenge ->
        Text(
            text = "${index + 1}. ${challenge.prompt}",
            modifier = Modifier.padding(top = 14.dp),
            color = RuptrColor.Fire,
            style = MaterialTheme.typography.titleLarge,
        )
        FrictionTextField(
            value = answers[index],
            onValueChange = { value ->
                answers = answers.mapIndexed { answerIndex, answer ->
                    if (answerIndex == index) value.filter(Char::isDigit).take(4) else answer
                }
            },
            label = "Your answer",
            keyboardType = KeyboardType.Number,
        )
    }
    Spacer(Modifier.height(20.dp))
    RuptrPrimaryButton(text = "Continue", enabled = solved, onClick = onDone)
}

@Composable
private fun TypeExactlyStep(instruction: String, expected: String, onDone: () -> Unit) {
    // Keyed on the text so the sentence step's answer does not carry into the goal step.
    var typed by rememberSaveable(expected) { mutableStateOf("") }
    val matches = UninstallFriction.matches(typed, expected)

    Text(text = instruction, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.bodyMedium)
    Text(
        text = "“$expected”",
        modifier = Modifier.padding(top = 12.dp),
        color = RuptrColor.Fire,
        style = MaterialTheme.typography.titleMedium,
    )
    FrictionTextField(
        value = typed,
        onValueChange = { typed = it.take(expected.length + 40) },
        label = "Type it here",
        keyboardType = KeyboardType.Text,
        singleLine = false,
    )
    Spacer(Modifier.height(20.dp))
    RuptrPrimaryButton(text = "Continue", enabled = matches, onClick = onDone)
}

@Composable
private fun ReasonStep(onDone: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf("") }
    Text(
        text = "You have not saved a goal yet. In one honest sentence, write why you want to " +
            "remove RUPTR right now:",
        color = RuptrColor.PrimaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
    FrictionTextField(
        value = reason,
        onValueChange = { reason = it.take(300) },
        label = "Your reason (nothing is saved)",
        keyboardType = KeyboardType.Text,
        singleLine = false,
    )
    Spacer(Modifier.height(20.dp))
    RuptrPrimaryButton(
        text = "Continue",
        enabled = UninstallFriction.isMeaningfulReason(reason),
        onClick = onDone,
    )
}

@Composable
private fun FrictionTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        label = { Text(label) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = KeyboardCapitalization.Sentences,
            autoCorrectEnabled = false,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RuptrColor.Fire,
            focusedLabelColor = RuptrColor.Fire,
            unfocusedBorderColor = RuptrColor.Dim,
            cursorColor = RuptrColor.Fire,
        ),
    )
}
