package com.smartappmanager.ui.applications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartappmanager.domain.models.RiskLevel
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.components.AppIconAvatar
import com.smartappmanager.ui.components.PaperglowCard
import com.smartappmanager.ui.components.PaperglowConfirmationDialog
import com.smartappmanager.ui.components.PaperglowDivider
import com.smartappmanager.ui.components.PaperglowOutlinedButton
import com.smartappmanager.ui.components.PaperglowPrimaryButton
import com.smartappmanager.ui.components.PaperglowTopHeader
import com.smartappmanager.ui.components.SafetyStatusLabel
import java.text.DateFormat
import java.util.Date

@Composable
fun AppDetailsScreen(
    packageName: String,
    viewModel: SmartAppViewModel,
    onBack: () -> Unit,
    onOpenPermissions: (String) -> Unit
) {
    val apps by viewModel.allApps.collectAsStateWithLifecycle()
    val safetyMap by viewModel.safetyMap.collectAsStateWithLifecycle()
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()

    val app = apps.find { it.packageName == packageName }
    val safety = safetyMap[packageName]
    var confirmAction by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(
            subtitleTitle = "Application Details",
            onBackClick = onBack
        )

        if (app == null) {
            Column(modifier = Modifier.padding(16.dp)) {
                PaperglowCard {
                    Text(
                        text = "Package $packageName is no longer present in the scanned inventory.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            return
        }

        val permissionsList = app.requestedPermissionsSummary
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val isManaged = app.isHidden || app.isDisabled || app.isSuspended || app.isRemovedForUser

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PaperglowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 52.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            SafetyStatusLabel(riskLevel = safety?.riskLevel ?: RiskLevel.YELLOW_CAUTION.name)
                        }
                    }
                }
            }

            item {
                PaperglowCard {
                    Text("Safety Assessment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = safety?.safetyReason ?: "Safety status verified for this app.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (safety != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = safety.dependencyInformation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                PaperglowCard {
                    Text("App Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    MetadataRow("Version", "${app.versionName} (${app.versionCode})")
                    PaperglowDivider()
                    MetadataRow("Category", app.originCategory.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() })
                    PaperglowDivider()
                    MetadataRow("Install Source", app.installationSource ?: "Pre-installed")
                    PaperglowDivider()
                    MetadataRow("Installed", DateFormat.getDateInstance().format(Date(app.firstInstallTime)))
                    PaperglowDivider()
                    MetadataRow("Launcher Entry", if (app.launchActivityName != null) "Available" else "Background / No icon")
                }
            }

            item {
                PaperglowCard(onClick = { onOpenPermissions(app.packageName) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Application Permissions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${permissionsList.size} declared permissions · Tap to inspect",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "View >",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                PaperglowCard {
                    Text("Management Actions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    if (app.isProtected) {
                        Text(
                            text = "Protected essential OS component. Removal or disabling is blocked to keep your device stable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (isManaged) {
                        PaperglowPrimaryButton(
                            text = "Restore Application",
                            onClick = { viewModel.restoreApp(app) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaperglowPrimaryButton(
                                text = "Run Recommended Action",
                                onClick = { confirmAction = "FALLBACK" },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!app.isSystemApp || app.isUpdatedSystemApp) {
                                    PaperglowOutlinedButton(
                                        text = if (app.isSystemApp) "Uninstall Updates" else "Uninstall",
                                        onClick = { viewModel.requestNormalUninstall(app) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (app.launchActivityName != null) {
                                    PaperglowOutlinedButton(
                                        text = "Hide App",
                                        onClick = { viewModel.executeHideInLauncher(app) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (privileges?.isAdbAuthorized == true) {
                                    PaperglowOutlinedButton(
                                        text = "Disable (ADB)",
                                        onClick = { confirmAction = "ADB_DISABLE" },
                                        modifier = Modifier.weight(1f)
                                    )
                                    PaperglowOutlinedButton(
                                        text = "Remove (ADB)",
                                        onClick = { confirmAction = "ADB_UNINSTALL" },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    PaperglowOutlinedButton(
                                        text = "App Info",
                                        onClick = { viewModel.openManualAppInfo(app.packageName) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetApp = app
    val action = confirmAction
    if (action != null) {
        val actionTitle = when (action) {
            "ADB_DISABLE" -> "Disable App?"
            "ADB_UNINSTALL" -> "Remove App?"
            else -> "Confirm App Action"
        }
        val actionPrompt = when (action) {
            "ADB_DISABLE" -> "Disable ${targetApp.appName} via ADB? You can re-enable it later from Hidden & Disabled."
            "ADB_UNINSTALL" -> "Remove ${targetApp.appName} from your user profile via ADB? Pre-installed apps can be restored in Recovery Manager."
            else -> "Run the safest supported action on ${targetApp.appName}? Paperglow App Manager will verify the result."
        }
        PaperglowConfirmationDialog(
            title = actionTitle,
            message = actionPrompt,
            confirmLabel = "Confirm",
            isDestructive = action == "ADB_UNINSTALL",
            onConfirm = {
                when (action) {
                    "FALLBACK" -> viewModel.executeFallback(targetApp.packageName, privileges?.isAdbAuthorized == true)
                    "ADB_DISABLE" -> viewModel.executeDisableViaAdb(targetApp)
                    "ADB_UNINSTALL" -> viewModel.executeAdbUninstall(targetApp.packageName)
                }
                confirmAction = null
            },
            onDismiss = { confirmAction = null }
        )
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
