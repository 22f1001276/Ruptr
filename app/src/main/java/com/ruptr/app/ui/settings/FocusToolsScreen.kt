package com.ruptr.app.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ruptr.app.services.BlockModePreferences
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor

@Composable
fun FocusToolsScreen(
    accessibilityActive: Boolean,
    onBack: () -> Unit,
    onAddPanicWidget: () -> Boolean,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    var blockModeEnabled by remember { mutableStateOf(BlockModePreferences.isEnabled(context)) }
    var whitelistedPackages by remember {
        mutableStateOf(BlockModePreferences.whitelistedPackages(context).sorted())
    }
    var savedMessage by rememberSaveable { mutableStateOf("") }
    var panicWidgetMessage by rememberSaveable { mutableStateOf("") }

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
            Text("Focus tools", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.headlineLarge)
            FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
            Spacer(Modifier.height(28.dp))
            
            SectionLabel("Panic reset")
            Text(
                text = "Place one calm, immediate reset on your home screen before an urge arrives.",
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            RuptrPrimaryButton(
                text = "Add panic button to home screen",
                onClick = {
                    panicWidgetMessage = if (onAddPanicWidget()) {
                        "Android is ready to add your panic button"
                    } else {
                        "Long-press your home screen, then add the RUPTR panic reset widget"
                    }
                },
            )
            if (panicWidgetMessage.isNotBlank()) {
                Text(
                    text = panicWidgetMessage,
                    modifier = Modifier.padding(top = 10.dp),
                    color = RuptrColor.Win,
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Spacer(Modifier.height(32.dp))
            SectionLabel("Block mode")
            Text(
                text = "Allow only the tools you choose during a focused stretch. RUPTR covers every other app with a calm return screen.",
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            RuptrCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (blockModeEnabled) "Block mode is on" else "Block mode is off",
                        color = if (blockModeEnabled) RuptrColor.Win else RuptrColor.MutedText,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "Preselected essentials include phone, messages, Gmail, YouTube, calculator, PDF/files, and common productivity apps when installed.",
                        modifier = Modifier.padding(top = 5.dp),
                        color = RuptrColor.MutedText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    RuptrPrimaryButton(
                        text = if (blockModeEnabled) "Turn block mode off" else "Turn block mode on",
                        modifier = Modifier.padding(top = 14.dp),
                        onClick = {
                            if (!blockModeEnabled && !accessibilityActive) {
                                savedMessage = "Enable the accessibility detector before turning on block mode"
                                onOpenAccessibilitySettings()
                            } else {
                                blockModeEnabled = !blockModeEnabled
                                BlockModePreferences.setEnabled(context, blockModeEnabled)
                                savedMessage = if (blockModeEnabled) "Block mode is active" else "Block mode is off"
                            }
                        },
                    )
                }
            }
            if (savedMessage.isNotBlank()) {
                Text(
                    text = savedMessage,
                    modifier = Modifier.padding(top = 10.dp),
                    color = RuptrColor.Win,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.height(12.dp))
            WhitelistAppPicker(
                selectedPackages = whitelistedPackages,
                onSelectionChanged = { packages ->
                    BlockModePreferences.saveWhitelistedPackages(context, packages)
                    whitelistedPackages = BlockModePreferences.whitelistedPackages(context).sorted()
                    savedMessage = "Allowed apps saved"
                },
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
