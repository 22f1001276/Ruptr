package com.ruptr.app.ui.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ruptr.app.services.DetectorStepAside
import com.ruptr.app.services.SafeApps
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledApp(val label: String, val packageName: String, val icon: ImageBitmap?)

/**
 * The apps RUPTR stays out of. Removing one is instant; adding one takes the usual pause, and
 * browsers or apps that can show anything are never offered.
 */
@Composable
fun SafeAppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    // Bumped after every change so the lists below are re-read.
    var version by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { version++ }
    val apps by produceState<List<InstalledApp>?>(initialValue = null, version) {
        value = withContext(Dispatchers.IO) { launchableApps(context) }
    }
    val safe = remember(version, apps) {
        SafeApps.effective(context).mapTo(mutableSetOf()) { it.lowercase(Locale.ROOT) }
    }
    val detectorOff = remember(version) { DetectorStepAside.packages(context) }
    val canRemind = remember(version) { DetectorStepAside.canRemind(context) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var pendingAdd by rememberSaveable { mutableStateOf<String?>(null) }

    pendingAdd?.let { packageName ->
        FrictionFlowScreen(
            onSuccess = {
                SafeApps.add(context, packageName)
                pendingAdd = null
                version++
            },
            onCancel = { pendingAdd = null },
        )
        return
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
                    text = "Settings",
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
            Text("Safe apps", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "RUPTR stays out of these banking, UPI and shopping apps. They skip DNS " +
                    "Shield, so they don't see a VPN, and nothing in them is read or blocked.",
                modifier = Modifier.padding(top = 10.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(22.dp))
            DetectorOffExplainer(canRemind = canRemind || detectorOff.isEmpty())

            Spacer(Modifier.height(28.dp))
            SectionLabel("On this phone")
            Spacer(Modifier.height(10.dp))
            val installedSafe = apps.orEmpty().filter { it.packageName.lowercase(Locale.ROOT) in safe }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = RuptrColor.Surface,
                shape = RoundedCornerShape(22.dp),
            ) {
                Column {
                    when {
                        apps == null -> Text(
                            "Loading your apps",
                            modifier = Modifier.padding(18.dp),
                            color = RuptrColor.MutedText,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        installedSafe.isEmpty() -> Text(
                            "None of the built-in safe apps are installed. Add your bank or payment app below.",
                            modifier = Modifier.padding(18.dp),
                            color = RuptrColor.MutedText,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    installedSafe.forEachIndexed { index, app ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 72.dp),
                                color = RuptrColor.Dim.copy(alpha = 0.7f),
                            )
                        }
                        SafeAppRow(
                            app = app,
                            builtIn = SafeApps.isDefault(app.packageName),
                            detectorOff = DetectorStepAside.isMarked(detectorOff, app.packageName),
                            onDetectorOffChange = { off ->
                                if (off && !DetectorStepAside.canRemind(context)) {
                                    // The detector never goes off without a visible way back.
                                    runCatching {
                                        context.startActivity(DetectorStepAside.notificationSettingsIntent(context))
                                    }
                                    Toast.makeText(
                                        context,
                                        "Allow RUPTR notifications first, so it can remind you to switch the detector back on.",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                } else {
                                    DetectorStepAside.setMarked(context, app.packageName, off)
                                }
                                version++
                            },
                            onRemove = {
                                DetectorStepAside.setMarked(context, app.packageName, false)
                                SafeApps.remove(context, app.packageName)
                                version++
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            RuptrSecondaryButton(text = "Add an app", onClick = { picking = true })
            Text(
                text = "Browsers, and apps that can show anything (social, chat and video apps), " +
                    "can't be added. Links a safe app opens in a browser are still filtered.",
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (picking) {
        AddSafeAppDialog(
            apps = apps.orEmpty().filter { it.packageName.lowercase(Locale.ROOT) !in safe },
            refusalOf = { SafeApps.refusal(context, it) },
            onPick = { packageName ->
                picking = false
                pendingAdd = packageName
            },
            onDismiss = { picking = false },
        )
    }
}

/** Why a bank app might still refuse, and what "Detector off here" does about it. */
@Composable
private fun DetectorOffExplainer(canRemind: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(RuptrColor.Fire.copy(alpha = 0.10f))
            .padding(18.dp),
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = RuptrColor.Fire)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                text = "App still won't open?",
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Some bank apps refuse to open while any accessibility service is on, and " +
                    "Android doesn't let any app hide from that check. Turn on \"Detector off here\" " +
                    "for that app: RUPTR switches its detector off when you open it and leaves a " +
                    "notification to switch it back on when you're done. DNS Shield keeps " +
                    "filtering the whole time.",
                modifier = Modifier.padding(top = 6.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!canRemind) {
                Text(
                    text = "RUPTR notifications are off, so the detector stays on in every app " +
                        "until you allow them.",
                    modifier = Modifier.padding(top = 8.dp),
                    color = RuptrColor.Warning,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun SafeAppRow(
    app: InstalledApp,
    builtIn: Boolean,
    detectorOff: Boolean,
    onDetectorOffChange: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(app.label, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (builtIn) "Built in" else "Added by you",
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove ${app.label}", tint = RuptrColor.MutedText)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 56.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Detector off here",
                modifier = Modifier.weight(1f),
                color = if (detectorOff) RuptrColor.PrimaryText else RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Switch(
                checked = detectorOff,
                onCheckedChange = onDetectorOffChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = RuptrColor.Fire,
                    checkedThumbColor = RuptrColor.OnAccent,
                ),
            )
        }
    }
}

@Composable
private fun AppIcon(app: InstalledApp) {
    val icon = app.icon
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)))
    } else {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(RuptrColor.Raised),
        )
    }
}

@Composable
private fun AddSafeAppDialog(
    apps: List<InstalledApp>,
    refusalOf: (String) -> SafeApps.Refusal?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val refusals = remember(apps) { apps.associate { it.packageName to refusalOf(it.packageName) } }
    // Apps that can be added first, then the refused ones with their reason.
    val ordered = remember(apps) { apps.sortedBy { refusals[it.packageName] != null } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a safe app", color = RuptrColor.PrimaryText) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(ordered, key = { it.packageName }) { app ->
                    val refusal = refusals[app.packageName]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (refusal == null) 1f else 0.45f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (refusal == null) {
                                    Modifier.clickable(role = Role.Button) { onPick(app.packageName) }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(app)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.bodyLarge)
                            refusal?.let {
                                Text(
                                    text = when (it) {
                                        SafeApps.Refusal.BROWSER -> "Browser: always protected"
                                        SafeApps.Refusal.CONTENT -> "Can show any content"
                                        SafeApps.Refusal.SYSTEM -> "Keeps RUPTR running"
                                    },
                                    color = RuptrColor.MutedText,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (refusal == null) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(RuptrColor.Fire.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = RuptrColor.Fire, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Text(
                text = "Close",
                modifier = Modifier
                    .clickable(onClick = onDismiss)
                    .padding(16.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.labelLarge,
            )
        },
        shape = RoundedCornerShape(22.dp),
        containerColor = RuptrColor.Surface,
    )
}

private fun launchableApps(context: Context): List<InstalledApp> {
    val packageManager = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val iconPx = (40 * context.resources.displayMetrics.density).toInt()
    @Suppress("DEPRECATION")
    return packageManager.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
        .asSequence()
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { info ->
            InstalledApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName,
                icon = runCatching { info.loadIcon(packageManager).toBitmap(iconPx, iconPx).asImageBitmap() }.getOrNull(),
            )
        }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
        .toList()
}
