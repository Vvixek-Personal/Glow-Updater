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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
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
                        Text("Activity", style = MaterialTheme.typography.displaySmall)
                        Text(
                            text = "${storageInfo.apkCount} cached APK(s) · ${Formatters.formatBytes(storageInfo.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowTheme.colors.textTertiary
                        )
                    }
                    if (logs.isNotEmpty() || downloads.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("activity_clear_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear activity history")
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

            if ((filter == ActivityFilter.ALL || filter == ActivityFilter.DOWNLOADS) && downloads.isNotEmpty()) {
                item { SectionHeader("Downloads") }
                item {
                    GlowCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                        val subset = downloads.take(12)
                        subset.forEachIndexed { idx, record ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (record.status == "FAILED") GlowTheme.colors.errorContainer
                                            else GlowTheme.colors.accentContainer
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (record.status == "FAILED") Icons.Rounded.ErrorOutline else Icons.Rounded.CloudDownload,
                                        contentDescription = null,
                                        tint = if (record.status == "FAILED") GlowTheme.colors.error else GlowTheme.colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${record.appName} ${record.versionTag}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = record.errorMessage ?: "${record.verificationStatus} · ${Formatters.formatBytes(record.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (record.status == "FAILED") GlowTheme.colors.error else GlowTheme.colors.textTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = Formatters.formatRelativeTime(record.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowTheme.colors.textTertiary
                                )
                            }
                            if (idx < subset.lastIndex) {
                                HorizontalDivider(color = GlowTheme.colors.border.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }

            if (filteredLogs.isNotEmpty()) {
                item { SectionHeader("Timeline") }
                item {
                    GlowCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                        filteredLogs.forEachIndexed { idx, log ->
                            val event = ActivityEventType.fromId(log.eventType)
                            val (bg, fg, icon) = when {
                                log.isError -> Triple(GlowTheme.colors.errorContainer, GlowTheme.colors.error, Icons.Rounded.ErrorOutline)
                                event == ActivityEventType.INSTALL_SUCCEEDED -> Triple(GlowTheme.colors.successContainer, GlowTheme.colors.success, Icons.Rounded.CheckCircle)
                                event == ActivityEventType.VERIFICATION_PASSED -> Triple(GlowTheme.colors.successContainer, GlowTheme.colors.success, Icons.Rounded.VerifiedUser)
                                else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Refresh)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = log.appName ?: event.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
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
                                        Spacer(Modifier.height(5.dp))
                                        StatusPill(
                                            label = "${log.fromVersion ?: "—"} → ${log.toVersion ?: "—"}",
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (idx < filteredLogs.lastIndex) {
                                HorizontalDivider(color = GlowTheme.colors.border.copy(alpha = 0.6f))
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
                            Icon(Icons.Rounded.History, contentDescription = null, tint = GlowTheme.colors.textTertiary, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No activity yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Discovery scans, downloads, and install outcomes appear here.",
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
