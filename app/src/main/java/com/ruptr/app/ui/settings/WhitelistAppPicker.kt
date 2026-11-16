package com.ruptr.app.ui.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.theme.RuptrColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private data class WhitelistApp(val label: String, val packageName: String)

/** App-name picker for Block Mode. It avoids asking a user to understand package identifiers. */
@Composable
fun WhitelistAppPicker(
    selectedPackages: List<String>,
    onSelectionChanged: (Set<String>) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val apps by produceState<List<WhitelistApp>?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) { launchableApps(context) }
    }
    var pickerOpen by remember { mutableStateOf(false) }

    RuptrCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Allowed apps", color = RuptrColor.PrimaryText, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "${selectedPackages.size} selected. Phone, messages, essential Android UI, and RUPTR remain reachable.",
                modifier = Modifier.padding(top = 4.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            RuptrSecondaryButton(
                text = "Choose allowed apps",
                modifier = Modifier.padding(top = 12.dp),
                onClick = { pickerOpen = true },
            )
        }
    }

    if (pickerOpen) {
        var pendingSelection by remember(pickerOpen) { mutableStateOf(selectedPackages.toSet()) }
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text("Choose allowed apps", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(
                        text = "Only these apps will stay available during Block Mode. Essentials are kept reachable by Android safety rules.",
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
                            items(loadedApps, key = WhitelistApp::packageName) { app ->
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
                    modifier = Modifier.widthIn(min = 160.dp),
                    height = 44.dp,
                    onClick = {
                        onSelectionChanged(pendingSelection)
                        pickerOpen = false
                    },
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

private fun launchableApps(context: Context): List<WhitelistApp> {
    val packageManager = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        .asSequence()
        .map { info ->
            WhitelistApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName,
            )
        }
        .filter { it.packageName != context.packageName }
        .distinctBy(WhitelistApp::packageName)
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
        .toList()
}
