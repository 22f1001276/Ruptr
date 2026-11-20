package com.ruptr.app.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ruptr.app.services.EveningReflectionScheduler
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor

/**
 * Settings opens on what matters most, whether protection is actually running, then groups the
 * rest by who it serves: the layers that keep you protected, and the settings about you.
 */
@Composable
fun SettingsMenuScreen(
    accessibilityActive: Boolean,
    vpnActive: Boolean,
    safeSearchActive: Boolean,
    onBack: () -> Unit,
    onNavigateToProtection: () -> Unit,
    onNavigateToFocus: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onNavigateToDetection: () -> Unit,
    onNavigateToSafeApps: () -> Unit,
    onNavigateToAppearance: () -> Unit,
) {
    val context = LocalContext.current
    var reminder by remember { mutableStateOf(ReminderHealth.of(context)) }
    // Permissions change in Android's own settings; re-read them whenever the user returns.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reminder = ReminderHealth.of(context)
        EveningReflectionScheduler.scheduleNext(context.applicationContext)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void),
    ) {
        Surface(color = RuptrColor.Void) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBack, role = Role.Button)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = RuptrColor.PrimaryText)
                Text(
                    text = "Dashboard",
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
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        ) {
            Text(
                text = "Settings",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(20.dp))

            ProtectionSummary(
                layers = listOf(
                    "Detector" to accessibilityActive,
                    "DNS Shield" to vpnActive,
                    "Search Guard" to safeSearchActive,
                ),
                onClick = onNavigateToProtection,
            )

            Spacer(Modifier.height(28.dp))
            SectionLabel("Staying protected")
            Spacer(Modifier.height(10.dp))
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Rounded.Shield,
                    tint = RuptrColor.Fire,
                    title = "Protection",
                    summary = "Detector, DNS Shield, Search and Tamper Guard",
                    onClick = onNavigateToProtection,
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.AutoMirrored.Rounded.ManageSearch,
                    tint = RuptrColor.Fire,
                    title = "Detection & privacy",
                    summary = "Blocked sites, keywords and the on-device model",
                    onClick = onNavigateToDetection,
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    tint = RuptrColor.Fire,
                    title = "Safe apps",
                    summary = "Banking, UPI and shopping apps RUPTR stays out of",
                    onClick = onNavigateToSafeApps,
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    tint = RuptrColor.Fire,
                    title = "Focus tools",
                    summary = "Panic widget, Block Mode and allowed apps",
                    onClick = onNavigateToFocus,
                )
            }

            Spacer(Modifier.height(28.dp))
            SectionLabel("You")
            Spacer(Modifier.height(10.dp))
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Rounded.NightsStay,
                    tint = RuptrColor.Streak,
                    title = "Daily reflection",
                    summary = reminder.summary,
                    summaryColor = if (reminder.needsAction) RuptrColor.Warning else RuptrColor.MutedText,
                    onClick = reminder.fixIntent(context)?.let { intent -> { runCatching { context.startActivity(intent) } } },
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.VolunteerActivism,
                    tint = RuptrColor.Streak,
                    title = "Personal support",
                    summary = "Your goal, a trusted friend and a reminder to yourself",
                    onClick = onNavigateToSupport,
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.Palette,
                    tint = RuptrColor.Streak,
                    title = "Appearance & account",
                    summary = "Theme, Premium and removing RUPTR",
                    onClick = onNavigateToAppearance,
                )
            }
        }
    }
}

/** Whether protection is running, layer by layer. Tapping it opens Protection. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtectionSummary(layers: List<Pair<String, Boolean>>, onClick: () -> Unit) {
    val activeCount = layers.count { it.second }
    val allOn = activeCount == layers.size
    val accent = if (allOn) RuptrColor.Fire else RuptrColor.Warning
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(accent.copy(alpha = 0.12f))
            .clickable(onClick = onClick, role = Role.Button)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (allOn) Icons.Rounded.VerifiedUser else Icons.Rounded.GppMaybe,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(30.dp),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
            ) {
                Text(
                    text = when (activeCount) {
                        layers.size -> "You're protected"
                        0 -> "Protection is off"
                        else -> "$activeCount of ${layers.size} layers on"
                    },
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = if (allOn) "Every layer is running" else "Tap to turn the rest on",
                    modifier = Modifier.padding(top = 2.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = RuptrColor.MutedText)
        }
        FlowRow(
            modifier = Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            layers.forEach { (name, active) -> LayerChip(name, active) }
        }
    }
}

@Composable
private fun LayerChip(name: String, active: Boolean) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(RuptrColor.Surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(if (active) RuptrColor.Win else RuptrColor.Fail, CircleShape),
        )
        Text(
            text = name,
            modifier = Modifier.padding(start = 6.dp),
            color = if (active) RuptrColor.PrimaryText else RuptrColor.MutedText,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** One panel per group; its rows share it and are separated by inset dividers. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = RuptrColor.Surface,
        shape = RoundedCornerShape(22.dp),
    ) {
        Column { content() }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 72.dp),
        thickness = 1.dp,
        color = RuptrColor.Dim.copy(alpha = 0.7f),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    summary: String,
    onClick: (() -> Unit)?,
    summaryColor: Color = RuptrColor.MutedText,
) {
    val clickable = if (onClick != null) Modifier.clickable(onClick = onClick, role = Role.Button) else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(clickable)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.titleMedium)
            Text(
                text = summary,
                modifier = Modifier.padding(top = 2.dp),
                color = summaryColor,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (onClick != null) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = RuptrColor.MutedText)
        }
    }
}

/** Whether the 8 PM reminder can actually reach the user, and what to fix if not. */
private data class ReminderHealth(val notificationsAllowed: Boolean, val exactAllowed: Boolean) {
    val needsAction: Boolean get() = !notificationsAllowed || !exactAllowed

    val summary: String
        get() = when {
            !notificationsAllowed -> "Notifications are off. Tap to allow them"
            !exactAllowed -> "May arrive a few minutes late. Tap to allow exact timing"
            else -> "Every day at 8:00 PM"
        }

    fun fixIntent(context: Context): Intent? = when {
        !notificationsAllowed -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        !exactAllowed -> EveningReflectionScheduler.exactAlarmSettingsIntent(context)
        else -> null
    }

    companion object {
        fun of(context: Context) = ReminderHealth(
            notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            exactAllowed = EveningReflectionScheduler.canScheduleExact(context),
        )
    }
}
