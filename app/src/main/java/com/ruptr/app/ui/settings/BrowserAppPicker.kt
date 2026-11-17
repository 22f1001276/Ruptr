package com.ruptr.app.ui.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ruptr.app.services.ProtectionPreferences
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.theme.RuptrColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private data class SelectableApp(val label: String, val packageName: String)

/** A label-first picker; users never have to know or type an Android package identifier. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserAppPicker(
    selectedPackages: List<String>,
    onSelectionChanged: (Set<String>) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val locale = LocalLocale.current.platformLocale
    // PackageManager can be slow on phones with many installed apps. Loading it from the
    // first Settings composition used to block navigation before the page could draw.
    val apps by produceState<List<SelectableApp>?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) { launchableApps(context) }
    }
    val labels = remember(apps) { apps.orEmpty().associate { it.packageName to it.label } }
    var pickerOpen by remember { mutableStateOf(false) }

    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Protected apps", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "Choose the browsers and search apps RUPTR should protect. No package IDs needed.",
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (selectedPackages.isEmpty()) {
                Text(
                    text = "No apps selected yet.",
                    modifier = Modifier.padding(top = 12.dp),
                    color = RuptrColor.Warning,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                FlowRow(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    selectedPackages.forEach { packageName ->
                        AppToken(
                            label = labels[packageName] ?: packageName.substringAfterLast('.').replaceFirstChar { it.titlecase(locale) },
                            onRemove = {
                                onSelectionChanged((selectedPackages - packageName).toSet())
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.padding(top = 8.dp))
            RuptrSecondaryButton(text = "Choose apps", onClick = { pickerOpen = true })
        }
    }

    if (pickerOpen) {
        var pendingSelection by remember(pickerOpen) { mutableStateOf(selectedPackages.toSet()) }
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text("Choose protected apps", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(
                        text = "RUPTR reads the address bar in these apps. New browsers are added automatically. In other apps it only checks search boxes, and it stores nothing.",
                        color = RuptrColor.MutedText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val loadedApps = apps
                    if (loadedApps == null) {
                        Text(
                            text = "Preparing your app list…",
                            modifier = Modifier.padding(top = 20.dp, bottom = 12.dp),
                            color = RuptrColor.MutedText,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 420.dp).padding(top = 12.dp)) {
                            items(loadedApps, key = SelectableApp::packageName) { app ->
                                val checked = app.packageName in pendingSelection
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pendingSelection = if (checked) {
                                                pendingSelection - app.packageName
                                            } else {
                                                pendingSelection + app.packageName
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = RuptrColor.Fire,
                                            uncheckedColor = RuptrColor.Dim,
                                        ),
                                    )
                                    Text(
                                        text = app.label,
                                        modifier = Modifier.padding(start = 10.dp),
                                        color = RuptrColor.PrimaryText,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                RuptrPrimaryButton(
                    text = "SAVE ${pendingSelection.size} APPS",
                    enabled = apps != null,
                    onClick = {
                        onSelectionChanged(pendingSelection)
                        pickerOpen = false
                    },
                    modifier = Modifier.widthIn(min = 160.dp),
                    height = 44.dp,
                )
            },
            dismissButton = {
                Text(
                    text = "Cancel",
                    modifier = Modifier
                        .clickable { pickerOpen = false }
                        .padding(16.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.labelLarge,
                )
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = RuptrColor.Surface,
        )
    }
}

@Composable
private fun AppToken(label: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .clickable(onClick = onRemove)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.widthIn(max = 180.dp),
            color = RuptrColor.PrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(" ×", color = RuptrColor.Fire, style = MaterialTheme.typography.labelMedium)
    }
}

private fun launchableApps(context: Context): List<SelectableApp> {
    val packageManager = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        .asSequence()
        .map { info ->
            SelectableApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName,
            )
        }
        .filter { it.packageName != context.packageName }
        .distinctBy(SelectableApp::packageName)
        .sortedWith(
            compareBy<SelectableApp> { if (it.packageName in ProtectionPreferences.defaultMonitoredPackages) 0 else 1 }
                .thenBy { it.label.lowercase(Locale.getDefault()) },
        )
        .toList()
}
