package com.ruptr.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ruptr.app.data.SupportPlan
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor

/** A deliberate in-app off-ramp; Android's own launcher uninstall cannot be intercepted. */
@Composable
fun UninstallReflectionScreen(
    plan: SupportPlan,
    onOpenAndroidAppSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val challengeSeed = rememberSaveable { System.currentTimeMillis().toInt() }
    val challenges = remember(challengeSeed) { UninstallMathChallengeFactory.createSeries(challengeSeed) }
    var answers by rememberSaveable { mutableStateOf(List(challenges.size) { "" }) }
    val canContinue = challenges.indices.all { index ->
        answers[index].toIntOrNull() == challenges[index].answer
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .padding(horizontal = 20.dp, vertical = 40.dp),
    ) {
        SectionLabel("Pause before removing")
        Text(
            text = "Give yourself\nten seconds.",
            modifier = Modifier.padding(top = 12.dp),
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = plan.personalReminder.ifBlank {
                "You installed this support to protect the moments when the next tap feels automatic. Give the future you are building one clear minute before changing a safeguard you chose while calm."
            },
            modifier = Modifier.padding(top = 16.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = "Solve all three local math checks before opening Android's app settings:",
            modifier = Modifier.padding(top = 28.dp),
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
            OutlinedTextField(
                value = answers[index],
                onValueChange = { value ->
                    answers = answers.mapIndexed { answerIndex, answer ->
                        if (answerIndex == index) value.filter(Char::isDigit).take(4) else answer
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                label = { Text("Your answer") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RuptrColor.Fire,
                    focusedLabelColor = RuptrColor.Fire,
                    unfocusedBorderColor = RuptrColor.Dim,
                    cursorColor = RuptrColor.Fire,
                ),
            )
        }
        Spacer(Modifier.weight(1f))
        RuptrPrimaryButton(
            text = "Open Android app settings",
            enabled = canContinue,
            onClick = onOpenAndroidAppSettings,
        )
        Spacer(Modifier.height(12.dp))
        RuptrSecondaryButton("Keep RUPTR", onBack)
    }
}
