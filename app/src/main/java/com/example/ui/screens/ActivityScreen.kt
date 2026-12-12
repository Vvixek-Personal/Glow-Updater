package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityLogEntity
import com.example.data.local.DownloadRecordEntity
import com.example.domain.ActivityEventType
import com.example.domain.Formatters
import com.example.domain.StorageInfo
import com.example.ui.components.GlowCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.GlowTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

private enum class ActivityFilter(val label: String) {
    ALL("All"),
    DOWNLOADS("Downloads"),
    UPDATES("Updates"),
    ERRORS("Issues")
}

@Composable
fun ActivityScreen(
    logs: List<ActivityLogEntity>,
    downloads: List<DownloadRecordEntity>,
    storageInfo: StorageInfo,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(ActivityFilter.ALL) }

    val filteredLogs = remember(logs, filter) {
        logs.filter { log ->
            when (filter) {
                ActivityFilter.ALL -> true
                ActivityFilter.DOWNLOADS -> log.eventType.startsWith("download") || log.eventType.startsWith("verification")
                ActivityFilter.UPDATES -> log.eventType == ActivityEventType.INSTALL_SUCCEEDED.id ||
                    log.eventType == ActivityEventType.UPDATE_FOUND.id
                ActivityFilter.ERRORS -> log.isError
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.displaySmall
                        )
                        Text(
                            text = "${storageInfo.apkCount} cached APK(s) • ${Formatters.formatBytes(storageInfo.totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (logs.isNotEmpty() || downloads.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("activity_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear activity history"
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            if (filter == ActivityFilter.ALL || filter == ActivityFilter.DOWNLOADS) {
                if (downloads.isNotEmpty()) {
                    item { SectionHeader("Recent APK Downloads") }
                    items(downloads.take(10), key = { "dl_${it.id}" }) { record ->
                        GlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (record.status == "FAILED") GlowTheme.colors.errorContainer
                                            else MaterialTheme.colorScheme.primaryContainer
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (record.status == "FAILED") Icons.Rounded.ErrorOutline else Icons.Rounded.CloudDownload,
                                        contentDescription = null,
                                        tint = if (record.status == "FAILED") GlowTheme.colors.error else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${record.appName} ${record.versionTag}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${record.apkName} • ${Formatters.formatBytes(record.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = record.errorMessage ?: "Verification: ${record.verificationStatus}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (record.status == "FAILED") GlowTheme.colors.error else GlowTheme.colors.textTertiary
                                    )
                                }
                                Text(
                                    text = Formatters.formatRelativeTime(record.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowTheme.colors.textTertiary
                                )
                            }
                        }
                    }
                }
            }

            if (filteredLogs.isNotEmpty()) {
                item { SectionHeader("Timeline") }
                items(filteredLogs, key = { "log_${it.id}" }) { log ->
                    val event = ActivityEventType.fromId(log.eventType)
                    val (bg, fg, icon) = when {
                        log.isError -> Triple(GlowTheme.colors.errorContainer, GlowTheme.colors.error, Icons.Rounded.ErrorOutline)
                        event == ActivityEventType.INSTALL_SUCCEEDED -> Triple(GlowTheme.colors.successContainer, GlowTheme.colors.success, Icons.Rounded.CheckCircle)
                        event == ActivityEventType.VERIFICATION_PASSED -> Triple(GlowTheme.colors.successContainer, GlowTheme.colors.success, Icons.Rounded.VerifiedUser)
                        else -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Icons.Rounded.Refresh)
                    }
                    GlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = log.appName ?: event.label,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = Formatters.formatRelativeTime(log.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GlowTheme.colors.textTertiary
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = log.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!log.fromVersion.isNullOrBlank() || !log.toVersion.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    StatusPill(
                                        label = "${log.fromVersion ?: "—"} → ${log.toVersion ?: "—"}",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredLogs.isEmpty() && (downloads.isEmpty() || filter == ActivityFilter.ERRORS || filter == ActivityFilter.UPDATES)) {
                item {
                    GlowCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = GlowTheme.colors.textTertiary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("No activity yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Update checks, verified APK downloads, and installation outcomes will appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
