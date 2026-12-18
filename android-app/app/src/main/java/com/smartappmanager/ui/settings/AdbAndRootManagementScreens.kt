package com.smartappmanager.ui.settings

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.components.AppIconAvatar
import com.smartappmanager.ui.components.PaperglowCard
import com.smartappmanager.ui.components.PaperglowConfirmationDialog
import com.smartappmanager.ui.components.PaperglowOutlinedButton
import com.smartappmanager.ui.components.PaperglowPrimaryButton
import com.smartappmanager.ui.components.PaperglowTopHeader

@Composable
fun AdbManagementScreen(
    viewModel: SmartAppViewModel,
    onBack: () -> Unit
) {
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()
    val apps by viewModel.allApps.collectAsStateWithLifecycle()
    val isAdbAuthorized = privileges?.isAdbAuthorized == true
    val eligibleOemApps = remember(apps) {
        apps.filter { it.isSystemApp && !it.isProtected && !it.isRemovedForUser }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(
            subtitleTitle = "ADB Management",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PaperglowCard {
                    Text("Shizuku / Authorized ADB Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isAdbAuthorized) {
                            "Authorized: Removing and disabling eligible pre-installed apps is enabled. System partition files remain untouched."
                        } else {
                            "Not Authorized: Start Shizuku via Wireless Debugging and grant access to manage pre-installed apps."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PaperglowPrimaryButton(
                        text = if (isAdbAuthorized) "ADB Authorized" else "Authorize Shizuku ADB",
                        onClick = { viewModel.requestShizuku() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Text(
                    text = "Eligible System & Pre-installed Apps (${eligibleOemApps.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(eligibleOemApps.take(25), key = { it.packageName }) { app ->
                PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 38.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperglowOutlinedButton(
                            text = "Disable App",
                            enabled = isAdbAuthorized && !app.isDisabled,
                            onClick = { viewModel.executeDisableViaAdb(app) },
                            modifier = Modifier.weight(1f)
                        )
                        PaperglowOutlinedButton(
                            text = "Remove App",
                            enabled = isAdbAuthorized,
                            onClick = { viewModel.executeAdbUninstall(app.packageName) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RootManagementScreen(
    viewModel: SmartAppViewModel,
    onBack: () -> Unit
) {
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()
    val apps by viewModel.allApps.collectAsStateWithLifecycle()
    var showRiskDialog by remember { mutableStateOf(false) }

    val rootAvailable = privileges?.isRootAvailable == true
    val rootAuthorized = privileges?.isRootAuthorizedByUser == true
    val candidates = remember(apps) {
        apps.filter { !it.isProtected && !it.isRemovedForUser }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(
            subtitleTitle = "Root Management",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PaperglowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional Root Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (rootAvailable) {
                                    "Root access detected. Essential Android system apps remain strictly protected."
                                } else {
                                    "Root access not detected on this device. Root mode is unavailable."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = rootAuthorized,
                            enabled = rootAvailable,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable) showRiskDialog = true
                                else viewModel.setRootAuthorized(false)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }

            if (rootAvailable && rootAuthorized) {
                items(candidates.take(20), key = { it.packageName }) { app ->
                    PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                        Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaperglowOutlinedButton(
                                text = "Disable App",
                                onClick = { viewModel.executeRootAction(app.packageName, disableOnly = true) },
                                modifier = Modifier.weight(1f)
                            )
                            PaperglowOutlinedButton(
                                text = "Remove App",
                                onClick = { viewModel.executeRootAction(app.packageName, disableOnly = false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRiskDialog) {
        PaperglowConfirmationDialog(
            title = "Authorize Root Access?",
            message = "Root management runs elevated commands on your device. Modifying manufacturer services can affect system updates. Core Android OS apps remain permanently protected.",
            confirmLabel = "Authorize Root",
            isDestructive = true,
            onConfirm = {
                viewModel.setRootAuthorized(true)
                showRiskDialog = false
            },
            onDismiss = { showRiskDialog = false }
        )
    }
}
