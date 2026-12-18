package com.smartappmanager.ui.monitoring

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.smartappmanager.ui.ActivityDateFilter
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.components.AppIconAvatar
import com.smartappmanager.ui.components.PaperglowCard
import com.smartappmanager.ui.components.PaperglowDivider
import com.smartappmanager.ui.components.PaperglowTopHeader
import com.smartappmanager.ui.theme.PaperglowColors
import java.text.DateFormat
import java.util.Date

@Composable
fun ActivityMonitorScreen(
    viewModel: SmartAppViewModel,
    onOpenSettings: () -> Unit,
    onOpenAppDetails: (String) -> Unit
) {
    val timeline by viewModel.timelineEvents.collectAsStateWithLifecycle()
    val aggregates by viewModel.usageAggregates.collectAsStateWithLifecycle()
    val unexpected by viewModel.unexpectedActivities.collectAsStateWithLifecycle()
    val currentFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val filteredTimeline = remember(timeline, query) {
        timeline.filter {
            query.isBlank() ||
                it.appName.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PaperglowTopHeader(
            subtitleTitle = "Activity Monitor",
            onSettingsClick = onOpenSettings
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search app name or package") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ActivityDateFilter.entries.filter { it != ActivityDateFilter.CUSTOM }) { filter ->
                        val selected = currentFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setDateFilter(filter) },
                            label = {
                                Text(
                                    filter.name.lowercase().replace('_', ' ')
                                        .replaceFirstChar { it.uppercase() }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            if (unexpected.isNotEmpty()) {
                item {
                    PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = PaperglowColors.AmberWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Needs Review (${unexpected.distinctBy { it.packageName }.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        unexpected.distinctBy { it.packageName }.take(4).forEachIndexed { idx, flag ->
                            if (idx > 0) PaperglowDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAppDetails(flag.packageName) }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(flag.appName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = flag.unexpectedReason ?: "Review recent launch pattern",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (aggregates.isNotEmpty()) {
                item {
                    PaperglowCard(contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = "Most Frequently Opened",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        aggregates.take(5).forEachIndexed { idx, stat ->
                            if (idx > 0) PaperglowDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAppDetails(stat.packageName) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    AppIconAvatar(packageName = stat.packageName, appName = stat.appName, size = 32.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stat.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${stat.launchCount} opens · ${stat.totalForegroundDuration / 1000}s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Chronological Timeline (${filteredTimeline.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (filteredTimeline.isEmpty()) {
                item {
                    PaperglowCard {
                        Text(
                            text = "No usage events found for this range. Ensure Usage Access is granted.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredTimeline, key = { it.id }) { item ->
                    PaperglowCard(
                        onClick = { onOpenAppDetails(item.packageName) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconAvatar(packageName = item.packageName, appName = item.appName, size = 36.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(item.eventTimestamp))} – ${item.appName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val eventLabel = when (item.eventType) {
                                    "ACTIVITY_RESUMED" -> "Opened"
                                    "ACTIVITY_PAUSED" -> "Closed"
                                    else -> item.eventType.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                                }
                                val durationText = if (item.foregroundDuration > 0L) " · ${item.foregroundDuration / 1000}s active" else ""
                                Text(
                                    text = "$eventLabel$durationText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (item.isUnexpected && item.unexpectedReason != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.unexpectedReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PaperglowColors.AmberWarning
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Inspect",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
