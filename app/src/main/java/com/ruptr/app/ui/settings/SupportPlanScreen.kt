package com.ruptr.app.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ruptr.app.data.RecoveryPreferences
import com.ruptr.app.data.SupportPlan
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor

@Composable
fun SupportPlanScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    var savedMessage by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = RuptrColor.Void) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBack)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = RuptrColor.Fire)
                Text(
                    "Back to settings",
                    modifier = Modifier.padding(start = 10.dp),
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text("Personal support", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.headlineLarge)
            FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
            Spacer(Modifier.height(28.dp))
            
            SectionLabel("Your support plan")
            Text(
                text = "Optional. These details only appear if an urge is still strong after a reset, and stay on this device.",
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            SupportPlanEditor(
                plan = RecoveryPreferences.supportPlan(context),
                onSave = { plan ->
                    RecoveryPreferences.saveSupportPlan(context, plan)
                    savedMessage = "Support plan saved"
                },
            )
            if (savedMessage.isNotBlank()) {
                Text(
                    text = savedMessage,
                    modifier = Modifier.padding(top = 10.dp),
                    color = RuptrColor.Win,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SupportPlanEditor(plan: SupportPlan, onSave: (SupportPlan) -> Unit) {
    var goal by rememberSaveable { mutableStateOf(plan.personalGoal) }
    var friendName by rememberSaveable { mutableStateOf(plan.friendName) }
    var friendPhone by rememberSaveable { mutableStateOf(plan.friendPhone) }
    var reminder by rememberSaveable { mutableStateOf(plan.personalReminder) }

    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Your goal", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "Optional. This appears during an Urge Hit and before a second intervention.",
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it.take(180) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                label = { Text("What are you building toward?") },
                minLines = 3,
                colors = supportFieldColors(),
            )
            Text(
                text = "Trusted friend",
                modifier = Modifier.padding(top = 18.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "A name and phone number are optional. RUPTR opens your dialer; it never places a call itself.",
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = friendName,
                onValueChange = { friendName = it.take(48) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                label = { Text("Friend's name") },
                singleLine = true,
                colors = supportFieldColors(),
            )
            OutlinedTextField(
                value = friendPhone,
                onValueChange = { friendPhone = it.take(32) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { Text("Phone number") },
                singleLine = true,
                colors = supportFieldColors(),
            )
            Text(
                text = "Your reminder",
                modifier = Modifier.padding(top = 18.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.labelLarge,
            )
            OutlinedTextField(
                value = reminder,
                onValueChange = { reminder = it.take(280) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { Text("What do you want to remember during an urge?") },
                minLines = 3,
                colors = supportFieldColors(),
            )
            Button(
                onClick = {
                    onSave(
                        SupportPlan(
                            friendName = friendName,
                            friendPhone = friendPhone,
                            personalReminder = reminder,
                            personalGoal = goal,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RuptrColor.PrimaryButton,
                    contentColor = RuptrColor.OnPrimaryButton,
                ),
            ) {
                Text("Save support plan", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun supportFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RuptrColor.Fire,
    focusedLabelColor = RuptrColor.Fire,
    unfocusedBorderColor = RuptrColor.Dim,
    cursorColor = RuptrColor.Fire,
)
