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
import androidx.compose.runtime.Composable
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
                detail = "Detects configured-browser domain and keyword triggers",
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
                detail = "Stops protected explicit terms as they are entered",
                isActive = safeSearchActive,
            )
            Spacer(Modifier.height(10.dp))
            DnsShieldStatusCard(dnsShieldStatus)
            
            Spacer(Modifier.height(24.dp))
            Text(
                text = when {
                    dnsShieldStatus.privateDnsWarning != null -> dnsShieldStatus.detail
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
