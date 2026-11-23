package com.ruptr.app.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.ruptr.app.services.SafeSearchHosts
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.ruptr.app.services.ProtectionPreferences
import com.ruptr.app.services.ScreenContentClassifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ruptr.app.services.DeviceIdleProtection
import com.ruptr.app.services.DnsShieldConnectionState
import com.ruptr.app.services.DnsShieldStatus
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import android.content.Intent
import android.provider.Settings
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.StatusDot

@Composable
fun ProtectionSettingsScreen(
    coordinatorActive: Boolean,
    accessibilityActive: Boolean,
    vpnActive: Boolean,
    safeSearchEnabled: Boolean,
    safeSearchActive: Boolean,
    dnsShieldStatus: DnsShieldStatus,
    idleProtectionActive: Boolean,
    onBack: () -> Unit,
    onStartCoordinator: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestIdleProtection: () -> Unit,
    onOpenAlwaysOnVpnSettings: () -> Unit,
    onToggleVpn: () -> Unit,
    onToggleSafeSearch: () -> Unit,
) {
    val vpnRunning = dnsShieldStatus.state !in setOf(
        DnsShieldConnectionState.OFF,
        DnsShieldConnectionState.ERROR,
    )
    // Stopping a running shield is the one action here that removes protection, so it goes
    // through a short deliberate pause instead of a single tap.
    var confirmingStop by rememberSaveable { mutableStateOf(false) }
    if (confirmingStop) {
        FrictionFlowScreen(
            onSuccess = {
                confirmingStop = false
                onToggleVpn()
            },
            onCancel = { confirmingStop = false },
        )
        return
    }

    val settingsContext = LocalContext.current
    var tamperGuard by remember { mutableStateOf(ProtectionPreferences.tamperGuardEnabled(settingsContext)) }
    // Turning Tamper Guard off is the same kind of decision as stopping the shield.
    var confirmingTamperOff by rememberSaveable { mutableStateOf(false) }
    if (confirmingTamperOff) {
        FrictionFlowScreen(
            onSuccess = {
                confirmingTamperOff = false
                tamperGuard = false
                ProtectionPreferences.setTamperGuardEnabled(settingsContext, false)
            },
            onCancel = { confirmingTamperOff = false },
        )
        return
    }
    var imageSearchBlock by remember {
        mutableStateOf(ProtectionPreferences.imageSearchBlockEnabled(settingsContext))
    }
    var youTubeMode by remember {
        mutableStateOf(ProtectionPreferences.youTubeRestrictedMode(settingsContext))
    }
    var strictDns by remember { mutableStateOf(ProtectionPreferences.strictDnsEnabled(settingsContext)) }
    val privateDnsMessage = dnsShieldStatus.privateDnsMessage(strictDns)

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
            Text("Protection", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.headlineLarge)
            FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
            Spacer(Modifier.height(28.dp))
            
            SectionLabel("Protection layers")
            Spacer(Modifier.height(12.dp))
            
            LayerCard(
                marker = "A",
                title = "Accessibility",
                detail = "Watches browser address bars for blocked sites and searches",
                isActive = accessibilityActive,
            )
            Spacer(Modifier.height(10.dp))
            LayerCard(
                marker = "V",
                title = "Local VPN",
                detail = "DNS-only shield that follows your validated network",
                isActive = vpnActive,
            )
            Spacer(Modifier.height(10.dp))
            LayerCard(
                marker = "S",
                title = "Search guard",
                detail = "Stops explicit searches in browsers and in app search boxes",
                isActive = safeSearchActive,
            )
            Spacer(Modifier.height(10.dp))
            ScreenGuardSetting()
            Spacer(Modifier.height(10.dp))
            DnsShieldStatusCard(dnsShieldStatus)
            if (privateDnsMessage != null) {
                Spacer(Modifier.height(10.dp))
                RuptrPrimaryButton(
                    text = "Open Android network settings",
                    onClick = {
                        runCatching {
                            settingsContext.startActivity(
                                Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            StrictDnsSetting(
                enabled = strictDns,
                onChange = { checked ->
                    strictDns = checked
                    ProtectionPreferences.setStrictDnsEnabled(settingsContext, checked)
                },
            )
            Spacer(Modifier.height(10.dp))
            ProtectionSwitchCard(
                title = "Block image & video search",
                checked = imageSearchBlock,
                detail = "Blocks the Images and Videos tabs of Google, Bing, DuckDuckGo, Yandex, " +
                    "Yahoo and Brave in your browsers. SafeSearch filters them, but thumbnail " +
                    "grids are still where most explicit images are found. Ordinary web results " +
                    "keep working.",
                onChange = { checked ->
                    imageSearchBlock = checked
                    ProtectionPreferences.setImageSearchBlockEnabled(settingsContext, checked)
                },
            )
            Spacer(Modifier.height(10.dp))
            YouTubeRestrictedModeSetting(
                mode = youTubeMode,
                onChange = { mode ->
                    youTubeMode = mode
                    ProtectionPreferences.setYouTubeRestrictedMode(settingsContext, mode)
                },
            )
            Spacer(Modifier.height(10.dp))
            ProtectionSwitchCard(
                title = "Tamper Guard",
                checked = tamperGuard,
                enabled = accessibilityActive || tamperGuard,
                detail = "Also sends you back from the detector's own page in Android's " +
                    "accessibility settings, where it can be switched off. Uninstalling, Force " +
                    "stop and clearing RUPTR's data always go through the pause first, with or without this. " +
                    "The rest of Settings works as usual. To leave on purpose, use Pause or " +
                    "remove RUPTR in Appearance & Account. Needs the accessibility detector.",
                onChange = { checked ->
                    if (checked) {
                        tamperGuard = true
                        ProtectionPreferences.setTamperGuardEnabled(settingsContext, true)
                    } else {
                        confirmingTamperOff = true
                    }
                },
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = when {
                    privateDnsMessage != null -> privateDnsMessage
                    vpnActive -> "DNS Shield is filtering standard DNS while normal traffic stays on your existing network. It also blocks the public Secure DNS providers that browsers use to go around DNS filtering, so keep browser Secure DNS and Android Private DNS off or on Automatic."
                    vpnRunning -> dnsShieldStatus.detail
                    coordinatorActive -> "Coordinator is running. Enable each detector separately so its indicator can turn active."
                    else -> "Start the coordinator first, then enable the browser detector in Android settings. It never stores page content."
                },
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            
            RuptrPrimaryButton(
                text = if (coordinatorActive) "Coordinator running" else "Start protection coordinator",
                enabled = !coordinatorActive,
                onClick = onStartCoordinator,
            )
            Spacer(Modifier.height(12.dp))
            RuptrSecondaryButton(
                text = if (accessibilityActive) "Accessibility detector: active" else "Enable accessibility detector",
                onClick = onOpenAccessibilitySettings,
            )
            Spacer(Modifier.height(12.dp))
            RuptrSecondaryButton(
                text = if (vpnRunning) "Stop DNS Shield" else "Enable DNS Shield",
                onClick = { if (vpnRunning) confirmingStop = true else onToggleVpn() },
            )
            Spacer(Modifier.height(12.dp))
            RuptrSecondaryButton(
                text = "Keep VPN on after restart",
                onClick = onOpenAlwaysOnVpnSettings,
            )
            Text(
                text = "In Android VPN settings, select RUPTR and turn on Always-on VPN. Android then restores the approved shield after reboot without another prompt.",
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            RuptrSecondaryButton(
                text = if (idleProtectionActive) "Idle protection: on" else "Keep RUPTR ready when idle",
                onClick = onRequestIdleProtection,
            )
            Text(
                text = "Android asks once before exempting RUPTR from battery optimization. This helps Vivo and other OEM idle policies keep the live detector connected.",
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            RuptrSecondaryButton(
                text = if (safeSearchEnabled) "Search Guard: on" else "Search Guard: off",
                onClick = onToggleSafeSearch,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Screen Guard is the only layer that takes screenshots, so it is off until the person reads
 * what it does here and turns it on. It sits with the other layers, not at the end of the page.
 */
@Composable
private fun ScreenGuardSetting() {
    val context = LocalContext.current.applicationContext
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    val modelInstalled = remember { ScreenContentClassifier.isModelBundled(context) }
    val available = supported && modelInstalled
    var enabled by remember { mutableStateOf(ProtectionPreferences.screenGuardEnabled(context)) }
    RuptrCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Screen Guard",
                        color = RuptrColor.PrimaryText,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = when {
                            !supported -> "Needs Android 11 or newer"
                            !modelInstalled -> "Not included in this build"
                            enabled -> "On"
                            else -> "Off. Turn on to catch explicit video and images."
                        },
                        color = if (available && enabled) RuptrColor.Win else RuptrColor.MutedText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(
                    checked = available && enabled,
                    enabled = available,
                    onCheckedChange = { checked ->
                        enabled = checked
                        ProtectionPreferences.setScreenGuardEnabled(context, checked)
                    },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = RuptrColor.Fire,
                        checkedThumbColor = RuptrColor.OnAccent,
                    ),
                )
            }
            Text(
                text = "Checks what is on screen every few seconds with a model on this phone, so " +
                    "explicit video and images are caught even when no search led to them. Each " +
                    "screenshot is discarded straight after it is checked; none is saved or sent. " +
                    "Private tabs and protected video look blank to it, and it uses more battery.",
                modifier = Modifier.padding(top = 10.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * YouTube's Restricted Mode, forced through DNS Shield. Both levels hide live streams, which is
 * why Off is the default and the trade is written next to the choice.
 */
@Composable
private fun YouTubeRestrictedModeSetting(
    mode: SafeSearchHosts.YouTubeMode,
    onChange: (SafeSearchHosts.YouTubeMode) -> Unit,
) {
    RuptrCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = "YouTube Restricted Mode",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    SafeSearchHosts.YouTubeMode.OFF to "Off",
                    SafeSearchHosts.YouTubeMode.MODERATE to "Moderate",
                    SafeSearchHosts.YouTubeMode.STRICT to "Strict",
                ).forEach { (option, label) ->
                    FilterChip(
                        selected = mode == option,
                        onClick = { onChange(option) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RuptrColor.Fire,
                            selectedLabelColor = RuptrColor.OnAccent,
                        ),
                    )
                }
            }
            Text(
                text = "Forces YouTube's own filter through DNS Shield. It hides mature videos, " +
                    "but YouTube also hides live streams (news, music, radio) from search in " +
                    "both modes. Explicit searches inside YouTube are still stopped by Search " +
                    "Guard when this is off. Restart YouTube after changing it.",
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** An opt-in rule with what it does written under the switch. */
@Composable
private fun ProtectionSwitchCard(
    title: String,
    checked: Boolean,
    detail: String,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    RuptrCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.titleMedium,
                )
                Switch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = onChange,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = RuptrColor.Fire,
                        checkedThumbColor = RuptrColor.OnAccent,
                    ),
                )
            }
            Text(
                text = detail,
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * Strict mode trades reliability for coverage, and can take the connection down, so it is a
 * choice with its consequence written next to the switch.
 */
@Composable
private fun StrictDnsSetting(enabled: Boolean, onChange: (Boolean) -> Unit) {
    RuptrCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Strict DNS mode",
                    modifier = Modifier.weight(1f),
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.titleMedium,
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = onChange,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = RuptrColor.Fire,
                        checkedThumbColor = RuptrColor.OnAccent,
                    ),
                )
            }
            Text(
                text = "Blocks secure-DNS providers so a browser or Android Private DNS cannot go " +
                    "around the shield. If either is set to a provider, the internet stops " +
                    "working until you set it to Automatic.",
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
fun LayerCard(marker: String, title: String, detail: String, isActive: Boolean) {
    RuptrCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = marker,
                modifier = Modifier.width(28.dp),
                color = RuptrColor.Fire,
                style = MaterialTheme.typography.titleLarge,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
                Text(text = detail, color = RuptrColor.MutedText, style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.End) {
                StatusDot(isActive = isActive)
                Text(
                    text = if (isActive) "Active" else "Off",
                    modifier = Modifier.padding(top = 4.dp),
                    color = if (isActive) RuptrColor.Win else RuptrColor.Fail,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
fun DnsShieldStatusCard(status: DnsShieldStatus) {
    val isActive = status.state == DnsShieldConnectionState.ACTIVE
    RuptrCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DNS network path",
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = status.detail,
                    modifier = Modifier.padding(top = 4.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                StatusDot(
                    isActive = isActive,
                    inactiveColor = when (status.state) {
                        DnsShieldConnectionState.STARTING,
                        DnsShieldConnectionState.WAITING_FOR_NETWORK -> RuptrColor.Warning
                        DnsShieldConnectionState.ERROR -> RuptrColor.Fail
                        DnsShieldConnectionState.OFF -> RuptrColor.Dim
                        DnsShieldConnectionState.ACTIVE -> RuptrColor.Win
                    },
                )
                Text(
                    text = when (status.state) {
                        DnsShieldConnectionState.ACTIVE -> "Active"
                        DnsShieldConnectionState.WAITING_FOR_NETWORK -> "Waiting"
                        DnsShieldConnectionState.STARTING -> "Starting"
                        DnsShieldConnectionState.OFF -> "Off"
                        DnsShieldConnectionState.ERROR -> "Retry"
                    },
                    modifier = Modifier.padding(top = 4.dp),
                    color = if (isActive) RuptrColor.Win else RuptrColor.MutedText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
