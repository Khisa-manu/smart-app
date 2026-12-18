package com.smartappmanager.ui.debloater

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartappmanager.data.database.entities.ApplicationEntity
import com.smartappmanager.domain.models.RiskLevel
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.components.AppIconAvatar
import com.smartappmanager.ui.components.PaperglowCard
import com.smartappmanager.ui.components.PaperglowConfirmationDialog
import com.smartappmanager.ui.components.PaperglowOutlinedButton
import com.smartappmanager.ui.components.PaperglowPrimaryButton
import com.smartappmanager.ui.components.PaperglowTopHeader
import com.smartappmanager.ui.components.SafetyStatusLabel

@Composable
fun DebloaterScreen(
    viewModel: SmartAppViewModel,
    onOpenSettings: () -> Unit,
    onOpenAppDetails: (String) -> Unit,
    onOpenHiddenAndDisabled: () -> Unit
) {
    val apps by viewModel.allApps.collectAsStateWithLifecycle()
    val safetyMap by viewModel.safetyMap.collectAsStateWithLifecycle()
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var selectedPackages by remember { mutableStateOf(setOf<String>()) }
    var confirmTarget by remember { mutableStateOf<ApplicationEntity?>(null) }
    var confirmBulkReview by remember { mutableStateOf(false) }

    val candidates = remember(apps, query) {
        apps.filter { app ->
            !app.isRemovedForUser && !app.isProtected && (
                query.isBlank() ||
                    app.appName.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true)
                )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(
            subtitleTitle = "Debloater",
            onSettingsClick = onOpenSettings
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Cleanup",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Essential system apps remain protected. Every action is verified after completion.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        PaperglowOutlinedButton(
                            text = "Hidden / Disabled",
                            onClick = onOpenHiddenAndDisabled
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search debloat candidates") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedPackages.isNotEmpty()) {
                item {
                    PaperglowPrimaryButton(
                        text = "Review ${selectedPackages.size} Selected Apps",
                        onClick = { confirmBulkReview = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(candidates, key = { it.packageName }) { app ->
                val safety = safetyMap[app.packageName]
                val riskLevel = safety?.riskLevel ?: RiskLevel.YELLOW_CAUTION.name
                val isSelected = selectedPackages.contains(app.packageName)

                PaperglowCard(
                    onClick = { onOpenAppDetails(app.packageName) },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { checked ->
                                selectedPackages = if (checked) {
                                    selectedPackages + app.packageName
                                } else {
                                    selectedPackages - app.packageName
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        AppIconAvatar(
                            packageName = app.packageName,
                            appName = app.appName,
                            size = 40.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            SafetyStatusLabel(riskLevel = riskLevel)
                            if (safety != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = safety.safetyReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!app.isSystemApp || app.isUpdatedSystemApp) {
                                    Button(
                                        onClick = { viewModel.requestNormalUninstall(app) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (app.isSystemApp) "Uninstall Updates" else "Uninstall",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = { confirmTarget = app },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text("Manage", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                PaperglowOutlinedButton(
                                    text = "Hide",
                                    onClick = { viewModel.executeHideInLauncher(app) }
                                )
                                if (privileges?.isAdbAuthorized == true) {
                                    PaperglowOutlinedButton(
                                        text = "Remove (ADB)",
                                        onClick = { viewModel.executeAdbUninstall(app.packageName) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmTarget?.let { target ->
        PaperglowConfirmationDialog(
            title = "Confirm App Action",
            message = "Run the safest supported disabling or hiding action on ${target.appName}? The result will be verified immediately.",
            confirmLabel = "Confirm",
            onConfirm = {
                viewModel.executeFallback(target.packageName, allowAdbRemoval = privileges?.isAdbAuthorized == true)
                confirmTarget = null
            },
            onDismiss = { confirmTarget = null }
        )
    }

    if (confirmBulkReview) {
        val summary = selectedPackages.mapNotNull { pkg ->
            apps.find { it.packageName == pkg }?.let { app ->
                val tier = when (safetyMap[pkg]?.riskLevel) {
                    RiskLevel.RED_PROTECTED.name -> "Protected"
                    RiskLevel.GREEN_SAFE_CANDIDATE.name -> "Safe candidate"
                    else -> "Caution"
                }
                "• ${app.appName} ($tier)"
            }
        }.joinToString("\n")

        PaperglowConfirmationDialog(
            title = "Safety Review (${selectedPackages.size})",
            message = "Each selected app will be verified individually before taking action:\n\n$summary",
            confirmLabel = "Execute Eligible",
            onConfirm = {
                selectedPackages.forEach { pkg ->
                    val target = apps.find { it.packageName == pkg } ?: return@forEach
                    if (!target.isSystemApp) {
                        viewModel.requestNormalUninstall(target)
                    } else {
                        viewModel.executeFallback(pkg, allowAdbRemoval = privileges?.isAdbAuthorized == true)
                    }
                }
                selectedPackages = emptySet()
                confirmBulkReview = false
            },
            onDismiss = { confirmBulkReview = false }
        )
    }
}
