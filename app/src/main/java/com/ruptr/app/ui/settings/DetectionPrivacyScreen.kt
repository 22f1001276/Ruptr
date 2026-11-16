package com.ruptr.app.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ruptr.app.data.BlocklistManager
import com.ruptr.app.services.ProtectionPreferences
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import java.util.Locale

@Composable
fun DetectionPrivacyScreen(
    onBack: () -> Unit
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
            Text("Detection & privacy", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.headlineLarge)
            FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
            Spacer(Modifier.height(28.dp))
            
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
                    savedMessage = "Protected apps saved"
                },
            )
            Spacer(Modifier.height(12.dp))
            DetectionRuleEditor(
                title = "Blocked websites",
                helper = "Add a website you personally want RUPTR to block. Paste a domain or full URL; subdomains are covered too.",
                fieldLabel = "Website or URL",
                addLabel = "Add website",
                tokens = blockedDomains,
                minimumTokens = 0,
                normalize = BlocklistManager::normalizeDomainInput,
                onAdd = { domain ->
                    val updated = (blockedDomains + domain).distinct().sorted()
                    ProtectionPreferences.saveBlockedDomains(context, updated.toSet())
                    blockedDomains = updated
                    savedMessage = "Personal website block saved"
                },
                onRemove = { domain ->
                    val updated = blockedDomains - domain
                    ProtectionPreferences.saveBlockedDomains(context, updated.toSet())
                    blockedDomains = ProtectionPreferences.blockedDomains(context).sorted()
                    savedMessage = "Personal website block saved"
                },
            )
            Spacer(Modifier.height(12.dp))
            DetectionRuleEditor(
                title = "Keyword triggers",
                helper = "RUPTR looks for these words in visible text from monitored browsers.",
                fieldLabel = "Keyword or phrase",
                addLabel = "Add keyword",
                tokens = blockedKeywords,
                minimumTokens = 1,
                normalize = ::normalizeKeyword,
                onAdd = { keyword ->
                    val updated = (blockedKeywords + keyword).distinct().sorted()
                    ProtectionPreferences.saveBlockedKeywords(context, updated.toSet())
                    blockedKeywords = updated
                    savedMessage = "Keyword list saved"
                },
                onRemove = { keyword ->
                    val updated = blockedKeywords - keyword
                    ProtectionPreferences.saveBlockedKeywords(context, updated.toSet())
                    blockedKeywords = ProtectionPreferences.blockedKeywords(context).sorted()
                    savedMessage = "Keyword list saved"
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
                text = "Restore default detection rules",
                onClick = {
                    ProtectionPreferences.restoreDefaults(context)
                    monitoredPackages = ProtectionPreferences.monitoredPackages(context).sorted()
                    blockedKeywords = ProtectionPreferences.blockedKeywords(context).sorted()
                    blockedDomains = ProtectionPreferences.blockedDomains(context).sorted()
                    savedMessage = "Default rules restored"
                },
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CommunityBlocklistCard() {
    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Community adult-domain lists",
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
                text = "On-device query-risk model",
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
                Text(text = title, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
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

private fun normalizeKeyword(value: String): String? {
    val normalized = value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    return normalized.takeIf { it.length in 2..64 }
}
