package com.ruptr.app.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import com.ruptr.app.ui.theme.RuptrThemeMode
import com.ruptr.app.ui.theme.RuptrThemePreferences
import com.ruptr.app.ui.monetization.BillingManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun AppearanceSafetyScreen(
    onBack: () -> Unit,
    onOpenUninstallReflection: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val billingManager = remember { BillingManager(context) }
    val isPremium by billingManager.isAdFree.collectAsStateWithLifecycle(initialValue = false)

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
            Text("Appearance & account", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.headlineLarge)
            FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
            Spacer(Modifier.height(28.dp))
            
            SectionLabel("Appearance")
            Spacer(Modifier.height(12.dp))
            ThemeModePicker()
            
            Spacer(Modifier.height(32.dp))
            SectionLabel("Account & Premium")
            Spacer(Modifier.height(12.dp))
            RuptrCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Ad-free premium", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = if (isPremium) "You have successfully upgraded to Premium. Ads are disabled permanently." 
                               else "Support the development of RUPTR and remove all banner ads with a one-time purchase.",
                        modifier = Modifier.padding(top = 4.dp),
                        color = RuptrColor.MutedText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!isPremium) {
                        Button(
                            onClick = { billingManager.launchPurchaseFlow(context as Activity) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).padding(top = 14.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RuptrColor.Fire,
                                contentColor = RuptrColor.OnPrimaryButton,
                            ),
                        ) {
                            Text("Upgrade to premium", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = { },
                            modifier = Modifier.fillMaxWidth().height(48.dp).padding(top = 14.dp),
                            shape = RoundedCornerShape(12.dp),
                            enabled = false,
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = RuptrColor.Raised,
                                disabledContentColor = RuptrColor.MutedText,
                            ),
                        ) {
                            Text("Premium active", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            
            Spacer(Modifier.height(32.dp))
            SectionLabel("Safety limits")
            Spacer(Modifier.height(12.dp))
            RuptrSecondaryButton(text = "Pause or remove RUPTR", onClick = onOpenUninstallReflection)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ThemeModePicker() {
    val context = LocalContext.current.applicationContext
    var selectedMode by remember { mutableStateOf(RuptrThemePreferences.current(context)) }
    val options = listOf(
        ThemeOption(
            mode = RuptrThemeMode.SYSTEM,
            badge = "Auto",
            title = "System default",
            detail = "Follows your device setting. Recommended.",
        ),
        ThemeOption(
            mode = RuptrThemeMode.LIGHT,
            badge = "Light",
            title = "Light theme",
            detail = "Clear, fresh, and focused during the day.",
        ),
        ThemeOption(
            mode = RuptrThemeMode.DARK,
            badge = "Dark",
            title = "Dark theme",
            detail = "Calm and comfortable during late-night urges.",
        ),
    )

    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Display theme", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "Choose the atmosphere that helps you stay focused.",
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            options.forEachIndexed { index, option ->
                Spacer(Modifier.height(if (index == 0) 16.dp else 10.dp))
                ThemeOptionButton(
                    option = option,
                    selected = option.mode == selectedMode,
                    onSelect = {
                        RuptrThemePreferences.save(context, option.mode)
                        selectedMode = option.mode
                    },
                )
            }
        }
    }
}

private data class ThemeOption(
    val mode: RuptrThemeMode,
    val badge: String,
    val title: String,
    val detail: String,
)

@Composable
private fun ThemeOptionButton(
    option: ThemeOption,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) RuptrColor.Raised else RuptrColor.Surface,
        animationSpec = tween(160),
        label = "themeOptionContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) RuptrColor.Fire else RuptrColor.Dim,
        animationSpec = tween(160),
        label = "themeOptionBorder",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = if (selected) RuptrColor.Fire else RuptrColor.Raised,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = option.badge,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    color = if (selected) RuptrColor.OnPrimaryButton else RuptrColor.MutedText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    text = option.title,
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = option.detail,
                    modifier = Modifier.padding(top = 3.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Surface(
                color = if (selected) RuptrColor.Fire else RuptrColor.Raised,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = if (selected) "Selected" else "Select",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                    color = if (selected) RuptrColor.OnPrimaryButton else RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
