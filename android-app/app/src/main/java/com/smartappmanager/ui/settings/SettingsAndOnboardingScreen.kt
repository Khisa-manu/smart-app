package com.smartappmanager.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartappmanager.data.preferences.ThemePreference
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.components.PaperglowCard
import com.smartappmanager.ui.components.PaperglowConfirmationDialog
import com.smartappmanager.ui.components.PaperglowDivider
import com.smartappmanager.ui.components.PaperglowOutlinedButton
import com.smartappmanager.ui.components.PaperglowPrimaryButton
import com.smartappmanager.ui.components.PaperglowSoftIconCircle
import com.smartappmanager.ui.components.PaperglowTopHeader

@Composable
fun PermissionOnboardingScreen(
    viewModel: SmartAppViewModel,
    onOpenUsageAccess: () -> Unit,
    onContinueDone: (() -> Unit)? = null
) {
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(
            onBackClick = onContinueDone,
            subtitleTitle = if (onContinueDone != null) "Monitoring Permissions" else null
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PaperglowCard {
                Text(
                    text = "Paperglow App Manager Privacy",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "All monitoring, package inventory, and safety analysis run 100% locally on your device. No usage logs are uploaded externally.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PaperglowCard {
                Text("1. Usage Access (Recommended)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Allows Paperglow App Manager to show which apps were opened and how long they were active. Status: ${if (privileges?.hasUsageAccess == true) "Granted" else "Not Granted"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                PaperglowPrimaryButton(
                    text = if (privileges?.hasUsageAccess == true) "Usage Access Granted" else "Grant Usage Access",
                    onClick = onOpenUsageAccess
                )
            }

            PaperglowCard {
                Text("2. Authorized ADB / Shizuku (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Enables removing and disabling eligible pre-installed apps without root. Status: ${if (privileges?.isAdbAuthorized == true) "Authorized" else "Not Authorized"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                PaperglowOutlinedButton(
                    text = "Authorize Shizuku",
                    onClick = { viewModel.requestShizuku() }
                )
            }

            PaperglowCard {
                Text("3. App Inventory & Privacy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Paperglow App Manager reads your installed apps strictly to provide safety checks, monitoring, and app management on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            PaperglowPrimaryButton(
                text = if (onContinueDone != null) "Save & Return" else "Continue to Dashboard",
                onClick = {
                    viewModel.completeOnboarding()
                    onContinueDone?.invoke()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: SmartAppViewModel,
    onOpenUsageAccess: () -> Unit,
    onOpenAdbManagement: () -> Unit,
    onOpenRootManagement: () -> Unit,
    onOpenRecoveryManager: () -> Unit,
    onOpenHiddenDisabled: () -> Unit,
    onOpenMonitoringPermissions: () -> Unit
) {
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()
    val monitoringEnabled by viewModel.isMonitoringEnabled.collectAsStateWithLifecycle()
    val theme by viewModel.themePreference.collectAsStateWithLifecycle()
    var confirmClearHistory by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(subtitleTitle = "Settings")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PaperglowCard(contentPadding = PaddingValues(vertical = 8.dp, horizontal = 16.dp)) {
                    SettingsNavRow(
                        icon = Icons.Outlined.History,
                        title = "Monitoring Permissions",
                        subtitle = if (privileges?.hasUsageAccess == true) "Usage Access granted" else "Usage Access required",
                        onClick = onOpenMonitoringPermissions
                    )
                    PaperglowDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Terminal,
                        title = "ADB Management",
                        subtitle = if (privileges?.isAdbAuthorized == true) "Shizuku ADB authorized" else "Authorize wireless ADB / Shizuku",
                        onClick = onOpenAdbManagement
                    )
                    PaperglowDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = "Root Management",
                        subtitle = if (privileges?.isRootAvailable == true) "Root access detected" else "Root access unavailable",
                        onClick = onOpenRootManagement
                    )
                    PaperglowDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Restore,
                        title = "Recovery Manager",
                        subtitle = "Restore disabled, hidden, or removed apps",
                        onClick = onOpenRecoveryManager
                    )
                    PaperglowDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Hidden & Disabled Apps",
                        subtitle = "View hidden and disabled applications",
                        onClick = onOpenHiddenDisabled
                    )
                }
            }

            item {
                PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Background Monitoring", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Periodically refreshes app launch activity every 15 minutes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = monitoringEnabled,
                            onCheckedChange = { viewModel.setMonitoringEnabled(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PaperglowOutlinedButton(text = "Open Usage Access Settings", onClick = onOpenUsageAccess)
                }
            }

            item {
                PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                    Text("Appearance Theme (${theme.name})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { option ->
                            val active = theme == option
                            if (active) {
                                PaperglowPrimaryButton(
                                    text = option.name,
                                    onClick = { viewModel.setTheme(option) }
                                )
                            } else {
                                PaperglowOutlinedButton(
                                    text = option.name,
                                    onClick = { viewModel.setTheme(option) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                    Text("Data Privacy & Storage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Paperglow App Manager keeps all usage timelines locally on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PaperglowOutlinedButton(
                        text = "Delete Local Monitoring History",
                        onClick = { confirmClearHistory = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (confirmClearHistory) {
        PaperglowConfirmationDialog(
            title = "Delete Monitoring History?",
            message = "This permanently deletes your locally stored app launch history. Installed app records and recovery logs are kept.",
            confirmLabel = "Delete History",
            isDestructive = true,
            onConfirm = {
                viewModel.clearMonitoringHistory()
                confirmClearHistory = false
            },
            onDismiss = { confirmClearHistory = false }
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PaperglowSoftIconCircle(icon = icon, contentDescription = title, size = 38.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
