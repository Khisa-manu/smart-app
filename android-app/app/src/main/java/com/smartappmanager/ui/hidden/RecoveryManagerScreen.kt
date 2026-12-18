package com.smartappmanager.ui.hidden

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.components.AppIconAvatar
import com.smartappmanager.ui.components.PaperglowCard
import com.smartappmanager.ui.components.PaperglowOutlinedButton
import com.smartappmanager.ui.components.PaperglowTopHeader
import com.smartappmanager.ui.theme.PaperglowColors
import java.text.DateFormat
import java.util.Date

@Composable
fun RecoveryManagerScreen(
    viewModel: SmartAppViewModel,
    onBack: () -> Unit
) {
    val recoverable by viewModel.recoverableApps.collectAsStateWithLifecycle()
    val logs by viewModel.actionLogs.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(
            subtitleTitle = "Recovery Manager",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PaperglowCard {
                    Text("Restoration Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pre-installed system apps removed for your user profile can often be restored via authorized ADB. Fully uninstalled downloaded apps must be reinstalled from Google Play or their original installer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Text(
                    text = "Recoverable Packages (${recoverable.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (recoverable.isEmpty()) {
                item {
                    PaperglowCard {
                        Text(
                            text = "No apps currently require restoration.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(recoverable, key = { it.packageName }) { app ->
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
                            Button(
                                onClick = { viewModel.restoreApp(app) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("Restore App", style = MaterialTheme.typography.labelMedium)
                            }
                            if (!app.isSystemApp) {
                                PaperglowOutlinedButton(
                                    text = "Play Store",
                                    onClick = { viewModel.openStoreReinstall(app.packageName) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Operation History (${logs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (logs.isNotEmpty()) {
                        PaperglowOutlinedButton(
                            text = "Clear Log",
                            onClick = { viewModel.clearActionLogs() }
                        )
                    }
                }
            }

            items(logs, key = { it.id }) { log ->
                PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(log.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (log.operationSuccess) "Verified" else "Failed",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (log.operationSuccess) PaperglowColors.EmeraldSafe else PaperglowColors.RedProtected
                        )
                    }
                    val friendlyAction = log.actionType.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                    val friendlyPrev = log.previousState.lowercase().replace('_', ' ')
                    val friendlyNext = log.resultingState.lowercase().replace('_', ' ')
                    Text(
                        text = "$friendlyAction · $friendlyPrev to $friendlyNext",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(log.actionTimestamp)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
