package com.ruptr.app.ui.settings

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.theme.RuptrColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import com.ruptr.app.ui.components.SectionLabel

@Composable
fun SettingsMenuScreen(
    onBack: () -> Unit,
    onNavigateToProtection: () -> Unit,
    onNavigateToFocus: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onNavigateToDetection: () -> Unit,
    onNavigateToAppearance: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = RuptrColor.Void) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBack)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = RuptrColor.Fire,
                )
                Text(
                    text = "Back to dashboard",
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
            Text(
                text = "Settings",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
            Spacer(Modifier.height(28.dp))
            
            SectionLabel("Preferences")
            Spacer(Modifier.height(12.dp))

            SettingsMenuItem(
                title = "Protection",
                summary = "Accessibility, DNS, and search layers",
                onClick = onNavigateToProtection
            )
            SettingsMenuItem(
                title = "Focus Tools",
                summary = "Panic widget, Block Mode, and whitelisting",
                onClick = onNavigateToFocus
            )
            SettingsMenuItem(
                title = "Personal Support",
                summary = "Goal, trusted friend, and reminder",
                onClick = onNavigateToSupport
            )
            SettingsMenuItem(
                title = "Detection & Privacy",
                summary = "Blocklists, keywords, and local model",
                onClick = onNavigateToDetection
            )
            SettingsMenuItem(
                title = "Appearance & Account",
                summary = "Theme, Premium ad-removal, and removal limits",
                onClick = onNavigateToAppearance
            )
        }
    }
}

@Composable
private fun SettingsMenuItem(
    title: String,
    summary: String,
    onClick: () -> Unit
) {
    RuptrCard(modifier = Modifier.padding(bottom = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = summary,
                    modifier = Modifier.padding(top = 4.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = RuptrColor.MutedText
            )
        }
    }
}
