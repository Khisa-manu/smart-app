package com.smartappmanager.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.components.AppIconAvatar
import com.smartappmanager.ui.components.PaperglowCard
import com.smartappmanager.ui.components.PaperglowDivider
import com.smartappmanager.ui.components.PaperglowMiniUsageChart
import com.smartappmanager.ui.components.PaperglowPrimaryButton
import com.smartappmanager.ui.components.PaperglowSoftIconCircle
import com.smartappmanager.ui.components.PaperglowTopHeader
import com.smartappmanager.ui.theme.PaperglowColors
import java.text.DateFormat
import java.util.Date

@Composable
fun DashboardScreen(
    viewModel: SmartAppViewModel,
    onOpenSettings: () -> Unit,
    onViewAllActivity: () -> Unit,
    onViewAllApps: () -> Unit,
    onViewNeedsReview: () -> Unit,
    onOpenAppDetails: (String) -> Unit
) {
    val apps by viewModel.allApps.collectAsStateWithLifecycle()
    val timeline by viewModel.timelineEvents.collectAsStateWithLifecycle()
    val aggregates by viewModel.usageAggregates.collectAsStateWithLifecycle()
    val unexpected by viewModel.unexpectedActivities.collectAsStateWithLifecycle()
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val lastSynced by viewModel.lastSyncedTimestamp.collectAsStateWithLifecycle()

    val activeApps = apps.filter { !it.isRemovedForUser }
    val userAppsCount = activeApps.count { !it.isSystemApp }
    val systemAppsCount = activeApps.count { it.isSystemApp }
    val needsReviewCount = unexpected.distinctBy { it.packageName }.size
    val recentResumes = timeline.filter { it.eventType == "ACTIVITY_RESUMED" }.take(3)
    val topUsed = aggregates.firstOrNull()
    val hasUsageAccess = privileges?.hasUsageAccess == true

    val syncText = if (lastSynced == null) {
        "Waiting for initial scan"
    } else {
        "Last synced ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(lastSynced!!))}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(onSettingsClick = onOpenSettings)

        if (isScanning) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Device Overview Card
            item {
                DeviceOverviewCard(
                    hasUsageAccess = hasUsageAccess,
                    syncText = syncText,
                    onSetupClick = onOpenSettings
                )
            }

            // 2x2 Stat Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardStatCard(
                            label = "Installed Apps",
                            value = activeApps.size.toString(),
                            icon = Icons.Outlined.GridView,
                            modifier = Modifier.weight(1f),
                            onClick = onViewAllApps
                        )
                        DashboardStatCard(
                            label = "User Apps",
                            value = userAppsCount.toString(),
                            icon = Icons.Outlined.Person,
                            modifier = Modifier.weight(1f),
                            onClick = onViewAllApps
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardStatCard(
                            label = "System Apps",
                            value = systemAppsCount.toString(),
                            icon = Icons.Outlined.Settings,
                            modifier = Modifier.weight(1f),
                            onClick = onViewAllApps
                        )
                        DashboardStatCard(
                            label = "Needs Review",
                            value = needsReviewCount.toString(),
                            icon = Icons.Outlined.ErrorOutline,
                            modifier = Modifier.weight(1f),
                            onClick = onViewNeedsReview
                        )
                    }
                }
            }

            // Recent Activity Card
            item {
                PaperglowCard(contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recent Activity",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onViewAllActivity)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "View All",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "View all activity",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (!hasUsageAccess) {
                        Text(
                            text = "Grant Usage Access in Settings to track recently opened apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else if (recentResumes.isEmpty()) {
                        Text(
                            text = "No foreground app launches recorded yet. Tap Scan Apps below to sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        recentResumes.forEachIndexed { index, event ->
                            if (index > 0) PaperglowDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAppDetails(event.packageName) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconAvatar(
                                    packageName = event.packageName,
                                    appName = event.appName,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = event.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Opened · ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(event.eventTimestamp))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Inspect ${event.appName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // App Insights Card
            item {
                PaperglowCard(contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "App Insights",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    PaperglowDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (topUsed != null) Modifier.clickable { onOpenAppDetails(topUsed.packageName) }
                                else Modifier
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (topUsed != null) {
                                AppIconAvatar(
                                    packageName = topUsed.packageName,
                                    appName = topUsed.appName,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Frequently used",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val mins = (topUsed.totalForegroundDuration / 60_000L).coerceAtLeast(1)
                                    Text(
                                        text = "${topUsed.appName} · ${topUsed.launchCount} opens · ${mins}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Column {
                                    Text(
                                        text = "Usage Trends",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Sync activity to calculate top apps",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))
                        val chartBars = aggregates.take(7).map { agg ->
                            val maxLaunches = (aggregates.maxOfOrNull { it.launchCount } ?: 1).coerceAtLeast(1)
                            agg.launchCount.toFloat() / maxLaunches.toFloat()
                        }
                        if (chartBars.isNotEmpty()) {
                            PaperglowMiniUsageChart(
                                bars = chartBars,
                                modifier = Modifier.width(92.dp)
                            )
                        } else {
                            Text(
                                text = "No data",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Prominent Scan Apps Button
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PaperglowPrimaryButton(
                        text = if (isScanning) "Scanning Apps..." else "Scan Apps",
                        icon = Icons.Outlined.Search,
                        enabled = !isScanning,
                        onClick = { viewModel.runFullScanAndSync() },
                        modifier = Modifier.fillMaxWidth(0.62f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceOverviewCard(
    hasUsageAccess: Boolean,
    syncText: String,
    onSetupClick: () -> Unit
) {
    val pinkContainer = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val amberAccent = PaperglowColors.AmberWarning.copy(alpha = 0.45f)

    PaperglowCard(
        contentPadding = PaddingValues(0.dp),
        onClick = if (!hasUsageAccess) onSetupClick else null
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle Paperglow corner accent matching reference card
            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                drawCircle(
                    color = pinkContainer,
                    radius = size.height * 0.62f,
                    center = Offset(size.width * 0.94f, size.height * 0.25f)
                )
                val tri = Path().apply {
                    moveTo(size.width * 0.85f, size.height * 0.30f)
                    lineTo(size.width * 0.88f, size.height * 0.42f)
                    lineTo(size.width * 0.82f, size.height * 0.42f)
                    close()
                }
                drawPath(tri, color = amberAccent)
            }

            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Device Overview",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Monitor, manage and debloat your apps",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasUsageAccess) MaterialTheme.colorScheme.primary
                                    else PaperglowColors.AmberWarning
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasUsageAccess) Icons.Outlined.Check else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (hasUsageAccess) "Monitoring Active" else "Usage Access Required",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasUsageAccess) MaterialTheme.colorScheme.primary else PaperglowColors.AmberWarning
                            )
                            Text(
                                text = syncText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = if (hasUsageAccess) "Active" else "Setup",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasUsageAccess) PaperglowColors.EmeraldSafe else PaperglowColors.AmberWarning,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    PaperglowCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PaperglowSoftIconCircle(
                icon = icon,
                contentDescription = label,
                size = 44.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
