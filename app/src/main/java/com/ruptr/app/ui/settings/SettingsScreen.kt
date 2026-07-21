package com.ruptr.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ruptr.app.services.ProtectionPreferences
import com.ruptr.app.services.BlockModePreferences
import com.ruptr.app.data.BlocklistManager
import com.ruptr.app.data.RecoveryPreferences
import com.ruptr.app.data.SupportPlan
import com.ruptr.app.services.DnsShieldConnectionState
import com.ruptr.app.services.DnsShieldStatus
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.components.StatusDot
import com.ruptr.app.ui.theme.RuptrColor
import com.ruptr.app.ui.theme.RuptrThemeMode
import com.ruptr.app.ui.theme.RuptrThemePreferences
import java.util.Locale

@Composable
fun SettingsScreen(
    coordinatorActive: Boolean,
    accessibilityActive: Boolean,
    vpnActive: Boolean,
    safeSearchEnabled: Boolean,
    safeSearchActive: Boolean,
    dnsShieldStatus: DnsShieldStatus,
    onBack: () -> Unit,
    onStartCoordinator: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    idleProtectionActive: Boolean,
    onRequestIdleProtection: () -> Unit,
    onOpenAlwaysOnVpnSettings: () -> Unit,
    onAddPanicWidget: () -> Boolean,
    onOpenUninstallReflection: () -> Unit,
    onToggleVpn: () -> Unit,
    onToggleSafeSearch: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    var monitoredPackages by remember {
        mutableStateOf(ProtectionPreferences.monitoredPackages(context).sorted())
    }
    var blockedKeywords by remember {
        mutableStateOf(ProtectionPreferences.blockedKeywords(context).sorted())
    }
    var blockedDomains by remember {
        mutableStateOf(ProtectionPreferences.blockedDomains(context).sorted())
    }
    var blockModeEnabled by remember { mutableStateOf(BlockModePreferences.isEnabled(context)) }
    var whitelistedPackages by remember {
        mutableStateOf(BlockModePreferences.whitelistedPackages(context).sorted())
    }
    var savedMessage by rememberSaveable { mutableStateOf("") }
    var panicWidgetMessage by rememberSaveable { mutableStateOf("") }
    val vpnRunning = dnsShieldStatus.state !in setOf(
        DnsShieldConnectionState.OFF,
        DnsShieldConnectionState.ERROR,
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = RuptrColor.Void) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onBack)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "<",
                color = RuptrColor.Fire,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "BACK TO DASHBOARD",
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
            text = "SETTINGS",
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.headlineLarge,
        )
        FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
        Text(
            text = "Protection is intentionally transparent: each layer earns its indicator when it is really active.",
            modifier = Modifier.padding(top = 24.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(28.dp))
        SettingsGroup(
            title = "Protection",
            summary = "Accessibility, DNS, and safe-search layers",
            initiallyExpanded = true,
        ) {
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
                vpnActive -> "DNS Shield is filtering standard DNS while normal traffic stays on your existing network. Browser Secure DNS and Android Private DNS can bypass DNS-only filtering, so keep them off for the strongest domain protection."
                vpnRunning -> dnsShieldStatus.detail
                coordinatorActive -> "Coordinator is running. Enable each detector separately so its indicator can turn active."
                else -> "Start the coordinator first, then enable the browser detector in Android settings. It never stores page content."
            },
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        RuptrPrimaryButton(
            text = if (coordinatorActive) "COORDINATOR RUNNING" else "START PROTECTION COORDINATOR",
            enabled = !coordinatorActive,
            onClick = onStartCoordinator,
        )
        Spacer(Modifier.height(12.dp))
        RuptrSecondaryButton(
            text = if (accessibilityActive) "ACCESSIBILITY DETECTOR: ACTIVE" else "ENABLE ACCESSIBILITY DETECTOR",
            onClick = onOpenAccessibilitySettings,
        )
        Spacer(Modifier.height(12.dp))
        RuptrSecondaryButton(
            text = if (vpnRunning) "STOP DNS SHIELD" else "ENABLE DNS SHIELD",
            onClick = onToggleVpn,
        )
        Spacer(Modifier.height(12.dp))
        RuptrSecondaryButton(
            text = "KEEP VPN ON AFTER RESTART",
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
            text = if (idleProtectionActive) "IDLE PROTECTION: ON" else "KEEP RUPTR READY WHEN IDLE",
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
            text = if (safeSearchEnabled) "SEARCH GUARD: ON" else "SEARCH GUARD: OFF",
            onClick = onToggleSafeSearch,
        )
        }

        Spacer(Modifier.height(16.dp))
        SettingsGroup(
            title = "Focus tools",
            summary = "Panic reset, Block Mode, and allowed apps",
            initiallyExpanded = true,
        ) {
        SectionLabel("Panic reset")
        Text(
            text = "Place one calm, immediate reset on your home screen before an urge arrives.",
            modifier = Modifier.padding(top = 8.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        RuptrPrimaryButton(
            text = "ADD PANIC BUTTON TO HOME SCREEN",
            onClick = {
                panicWidgetMessage = if (onAddPanicWidget()) {
                    "ANDROID IS READY TO ADD YOUR PANIC BUTTON"
                } else {
                    "LONG-PRESS YOUR HOME SCREEN, THEN ADD THE RUPTR PANIC RESET WIDGET"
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
                    text = if (blockModeEnabled) "BLOCK MODE IS ON" else "BLOCK MODE IS OFF",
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
                    text = if (blockModeEnabled) "TURN BLOCK MODE OFF" else "TURN BLOCK MODE ON",
                    modifier = Modifier.padding(top = 14.dp),
                    onClick = {
                        if (!blockModeEnabled && !accessibilityActive) {
                            savedMessage = "ENABLE THE ACCESSIBILITY DETECTOR BEFORE TURNING ON BLOCK MODE"
                            onOpenAccessibilitySettings()
                        } else {
                            blockModeEnabled = !blockModeEnabled
                            BlockModePreferences.setEnabled(context, blockModeEnabled)
                            savedMessage = if (blockModeEnabled) "BLOCK MODE IS ACTIVE" else "BLOCK MODE IS OFF"
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        WhitelistAppPicker(
            selectedPackages = whitelistedPackages,
            onSelectionChanged = { packages ->
                BlockModePreferences.saveWhitelistedPackages(context, packages)
                whitelistedPackages = BlockModePreferences.whitelistedPackages(context).sorted()
                savedMessage = "ALLOWED APPS SAVED"
            },
        )
        }

        Spacer(Modifier.height(16.dp))
        SettingsGroup(
            title = "Personal support",
            summary = "Your goal, reminder, and trusted friend",
        ) {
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
                savedMessage = "SUPPORT PLAN SAVED"
            },
        )
        }

        Spacer(Modifier.height(16.dp))
        SettingsGroup(
            title = "Detection and privacy",
            summary = "Blocklists, browser coverage, and local rules",
        ) {
        SectionLabel("Detection rules")
        Text(
            text = "Changes apply immediately and stay on this device.",
            modifier = Modifier.padding(top = 8.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        CommunityBlocklistCard()
        Spacer(Modifier.height(12.dp))
        OnDeviceModelCard()
        Spacer(Modifier.height(12.dp))
        BrowserAppPicker(
            selectedPackages = monitoredPackages,
            onSelectionChanged = { packages ->
                ProtectionPreferences.saveMonitoredPackages(context, packages)
                monitoredPackages = ProtectionPreferences.monitoredPackages(context).sorted()
                savedMessage = "PROTECTED APPS SAVED"
            },
        )
        Spacer(Modifier.height(12.dp))
        DetectionRuleEditor(
            title = "Blocked websites",
            helper = "Add a website you personally want RUPTR to block. Paste a domain or full URL; subdomains are covered too.",
            fieldLabel = "Website or URL",
            addLabel = "ADD WEBSITE",
            tokens = blockedDomains,
            minimumTokens = 0,
            normalize = BlocklistManager::normalizeDomainInput,
            onAdd = { domain ->
                val updated = (blockedDomains + domain).distinct().sorted()
                ProtectionPreferences.saveBlockedDomains(context, updated.toSet())
                blockedDomains = updated
                savedMessage = "PERSONAL WEBSITE BLOCK SAVED"
            },
            onRemove = { domain ->
                val updated = blockedDomains - domain
                ProtectionPreferences.saveBlockedDomains(context, updated.toSet())
                blockedDomains = ProtectionPreferences.blockedDomains(context).sorted()
                savedMessage = "PERSONAL WEBSITE BLOCK SAVED"
            },
        )
        Spacer(Modifier.height(12.dp))
        DetectionRuleEditor(
            title = "Keyword triggers",
            helper = "RUPTR looks for these words in visible text from monitored browsers.",
            fieldLabel = "Keyword or phrase",
            addLabel = "ADD KEYWORD",
            tokens = blockedKeywords,
            minimumTokens = 1,
            normalize = ::normalizeKeyword,
            onAdd = { keyword ->
                val updated = (blockedKeywords + keyword).distinct().sorted()
                ProtectionPreferences.saveBlockedKeywords(context, updated.toSet())
                blockedKeywords = updated
                savedMessage = "KEYWORD LIST SAVED"
            },
            onRemove = { keyword ->
                val updated = blockedKeywords - keyword
                ProtectionPreferences.saveBlockedKeywords(context, updated.toSet())
                blockedKeywords = ProtectionPreferences.blockedKeywords(context).sorted()
                savedMessage = "KEYWORD LIST SAVED"
            },
        )
        if (savedMessage.isNotBlank()) {
            Text(
                text = savedMessage,
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.Win,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Spacer(Modifier.height(12.dp))
        RuptrSecondaryButton(
            text = "RESTORE DEFAULT DETECTION RULES",
            onClick = {
                ProtectionPreferences.restoreDefaults(context)
                monitoredPackages = ProtectionPreferences.monitoredPackages(context).sorted()
                blockedKeywords = ProtectionPreferences.blockedKeywords(context).sorted()
                blockedDomains = ProtectionPreferences.blockedDomains(context).sorted()
                savedMessage = "DEFAULT RULES RESTORED"
            },
        )
        }
        Spacer(Modifier.height(16.dp))
        SettingsGroup(
            title = "Appearance and safety",
            summary = "Theme, pause, or remove RUPTR",
        ) {
        SectionLabel("Appearance")
        Spacer(Modifier.height(12.dp))
        ThemeModePicker()
        Spacer(Modifier.height(12.dp))
        RuptrSecondaryButton(text = "PAUSE OR REMOVE RUPTR", onClick = onOpenUninstallReflection)
        }
        Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    summary: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }

    RuptrCard(modifier = Modifier.animateContentSize(animationSpec = tween(220))) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(Locale.ROOT),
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
                Surface(
                    color = RuptrColor.Raised,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = if (expanded) "-" else "+",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        color = RuptrColor.Fire,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(animationSpec = tween(160)) + expandVertically(animationSpec = tween(220)),
                exit = fadeOut(animationSpec = tween(120)) + shrinkVertically(animationSpec = tween(180)),
            ) {
                Column(modifier = Modifier.padding(top = 18.dp)) {
                    content()
                }
            }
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
            Text("YOUR GOAL", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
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
                text = "TRUSTED FRIEND",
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
                text = "YOUR REMINDER",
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
                Text("SAVE SUPPORT PLAN", style = MaterialTheme.typography.labelLarge)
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

@Composable
private fun CommunityBlocklistCard() {
    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "COMMUNITY ADULT-DOMAIN LISTS",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "RUPTR starts with its bundled list and refreshes an on-device cache daily when Android has a network window. Sources: ${BlocklistManager.COMMUNITY_SOURCES_LABEL}. Keyword triggers stay entirely on-device.",
                modifier = Modifier.padding(top = 5.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun OnDeviceModelCard() {
    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "ON-DEVICE QUERY-RISK MODEL",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "A compact local model checks only short address-bar searches that are not already caught by your domain and keyword rules. It waits for a 350 ms typing pause, uses a high-confidence threshold, and never stores or sends search text.",
                modifier = Modifier.padding(top = 5.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetectionRuleEditor(
    title: String,
    helper: String,
    fieldLabel: String,
    addLabel: String,
    tokens: List<String>,
    minimumTokens: Int,
    normalize: (String) -> String?,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var draft by rememberSaveable(title) { mutableStateOf("") }
    var inputError by rememberSaveable(title) { mutableStateOf("") }

    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = title.uppercase(), color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
                Text(text = "${tokens.size} ACTIVE", color = RuptrColor.Fire, style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = helper,
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tokens.forEach { token ->
                    RuleToken(
                        text = token,
                        removable = tokens.size > minimumTokens,
                        onRemove = { onRemove(token) },
                    )
                }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    inputError = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                label = { Text(fieldLabel) },
                singleLine = true,
                isError = inputError.isNotBlank(),
                supportingText = if (inputError.isBlank()) null else { { Text(inputError) } },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RuptrColor.Fire,
                    focusedLabelColor = RuptrColor.Fire,
                    unfocusedBorderColor = RuptrColor.Dim,
                    cursorColor = RuptrColor.Fire,
                ),
            )
            Button(
                onClick = {
                    val normalized = normalize(draft)
                    when {
                        normalized == null -> inputError = "Use a valid value."
                        normalized in tokens -> inputError = "That rule is already active."
                        else -> {
                            onAdd(normalized)
                            draft = ""
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RuptrColor.Raised,
                    contentColor = RuptrColor.PrimaryText,
                ),
            ) {
                Text(addLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun RuleToken(text: String, removable: Boolean, onRemove: () -> Unit) {
    val tokenModifier = if (removable) Modifier.clickable(onClick = onRemove) else Modifier
    Surface(
        modifier = tokenModifier,
        color = RuptrColor.Raised,
        contentColor = RuptrColor.PrimaryText,
        border = BorderStroke(1.dp, RuptrColor.Dim),
        shape = RoundedCornerShape(2.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                modifier = Modifier.widthIn(max = 220.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            )
            if (removable) {
                Text(
                    text = " x",
                    color = RuptrColor.Fire,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun LayerCard(marker: String, title: String, detail: String, isActive: Boolean) {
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
                Text(text = title.uppercase(), color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
                Text(text = detail, color = RuptrColor.MutedText, style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.End) {
                StatusDot(isActive = isActive)
                Text(
                    text = if (isActive) "ACTIVE" else "OFF",
                    modifier = Modifier.padding(top = 4.dp),
                    color = if (isActive) RuptrColor.Win else RuptrColor.Fail,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun DnsShieldStatusCard(status: DnsShieldStatus) {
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
                    text = "DNS NETWORK PATH",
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
                        DnsShieldConnectionState.ACTIVE -> "ACTIVE"
                        DnsShieldConnectionState.WAITING_FOR_NETWORK -> "WAITING"
                        DnsShieldConnectionState.STARTING -> "STARTING"
                        DnsShieldConnectionState.OFF -> "OFF"
                        DnsShieldConnectionState.ERROR -> "RETRY"
                    },
                    modifier = Modifier.padding(top = 4.dp),
                    color = if (isActive) RuptrColor.Win else RuptrColor.MutedText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

private fun normalizeKeyword(value: String): String? {
    val normalized = value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    return normalized.takeIf { it.length in 2..64 }
}

@Composable
private fun ThemeModePicker() {
    val context = LocalContext.current.applicationContext
    var selectedMode by remember { mutableStateOf(RuptrThemePreferences.current(context)) }
    val options = listOf(
        ThemeOption(
            mode = RuptrThemeMode.SYSTEM,
            badge = "AUTO",
            title = "System default",
            detail = "Follows your device setting. Recommended.",
        ),
        ThemeOption(
            mode = RuptrThemeMode.LIGHT,
            badge = "LIGHT",
            title = "Light theme",
            detail = "Clear, fresh, and focused during the day.",
        ),
        ThemeOption(
            mode = RuptrThemeMode.DARK,
            badge = "DARK",
            title = "Dark theme",
            detail = "Calm and comfortable during late-night urges.",
        ),
    )

    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("DISPLAY THEME", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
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
                    text = if (selected) "SELECTED" else "SELECT",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                    color = if (selected) RuptrColor.OnPrimaryButton else RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
