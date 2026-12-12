package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ManagedAppEntity
import com.example.domain.DownloadProgress
import com.example.domain.DownloadStatus
import com.example.domain.Formatters
import com.example.domain.UpdateState
import com.example.ui.components.AppIconTile
import com.example.ui.components.DownloadProgressStrip
import com.example.ui.components.GlowCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VerificationSummaryCard
import com.example.ui.theme.GlowTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun UpdatesScreen(
    apps: List<ManagedAppEntity>,
    recentLogs: List<ActivityLogEntity>,
    downloads: Map<String, DownloadProgress>,
    isChecking: Boolean,
    isUpdatingAll: Boolean,
    lastGlobalCheckAt: Long?,
    rateLimitResetAt: Long?,
    drawableProvider: (String) -> Drawable?,
    onCheckNow: () -> Unit,
    onUpdateAll: (List<String>) -> Unit,
    onDownloadApp: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onInstallApp: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenActivity: () -> Unit,
    onAddRepository: () -> Unit,
    modifier: Modifier = Modifier
) {
    val installedApps = remember(apps) { apps.filter { it.isInstalled } }
    val connectedApps = remember(apps) { apps.filter { it.isInstalled || it.isCustom } }
    val availableUpdates = remember(installedApps) {
        installedApps.filter { it.updateState == UpdateState.UPDATE_AVAILABLE.name }
    }
    val upToDateApps = remember(installedApps) {
        installedApps.filter { it.updateState == UpdateState.UP_TO_DATE.name }
    }
    val errorApps = remember(installedApps) {
        installedApps.filter {
            it.updateState == UpdateState.ERROR.name || it.updateState == UpdateState.NO_APK_ASSET.name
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
            // Compact dashboard header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Glow Updater",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Checked ${Formatters.formatRelativeTime(lastGlobalCheckAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowTheme.colors.textTertiary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onCheckNow,
                            enabled = !isChecking,
                            modifier = Modifier.testTag("check_now_button")
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = GlowTheme.colors.accent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        FilledTonalIconButton(
                            onClick = onAddRepository,
                            shape = RoundedCornerShape(10.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("dashboard_add_repo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_app),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Compact inline status strip (no oversized KPI blocks)
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, GlowTheme.colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusCounter(
                            dotColor = GlowTheme.colors.accent,
                            label = "${connectedApps.size} connected"
                        )
                        StatusCounter(
                            dotColor = if (availableUpdates.isNotEmpty()) GlowTheme.colors.warning else GlowTheme.colors.textTertiary,
                            label = "${availableUpdates.size} update${if (availableUpdates.size == 1) "" else "s"}"
                        )
                        StatusCounter(
                            dotColor = GlowTheme.colors.success,
                            label = "${upToDateApps.size} current"
                        )
                    }
                }
            }

            // Rate limit notice
            if (rateLimitResetAt != null) {
                item {
                    Surface(
                        color = GlowTheme.colors.warningContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.5.dp, GlowTheme.colors.warning.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = GlowTheme.colors.warning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("GitHub rate limit reached", style = MaterialTheme.typography.titleSmall, color = GlowTheme.colors.warning)
                                Text(
                                    "Resets ${Formatters.formatRelativeTime(rateLimitResetAt * 1000L)}. Add a token in Settings for higher limits.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Available Updates
            if (availableUpdates.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Updates Available (${availableUpdates.size})",
                        trailing = if (availableUpdates.size > 1) {
                            {
                                TextButton(
                                    onClick = { onUpdateAll(availableUpdates.map { it.packageName }) },
                                    enabled = !isUpdatingAll,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("update_all_button")
                                ) {
                                    Text(
                                        if (isUpdatingAll) "Downloading…" else "Update All",
                                        color = GlowTheme.colors.accent
                                    )
                                }
                            }
                        } else null
                    )
                }

                items(availableUpdates, key = { it.packageName }) { app ->
                    DashboardUpdateCard(
                        app = app,
                        downloadProgress = downloads[app.packageName],
                        drawableProvider = drawableProvider,
                        onDownload = { onDownloadApp(app.packageName) },
                        onCancel = { onCancelDownload(app.packageName) },
                        onInstall = { onInstallApp(app.packageName) },
                        onOpenDetail = { onOpenDetail(app.packageName) }
                    )
                }
            }

            // Connected Apps (compact LUMA-style list)
            val otherConnected = connectedApps.filter { app ->
                availableUpdates.none { it.packageName == app.packageName }
            }
            if (otherConnected.isNotEmpty()) {
                item { SectionHeader("Connected Applications (${otherConnected.size})") }
                item {
                    GlowCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                        otherConnected.forEachIndexed { idx, app ->
                            CompactConnectedAppRow(
                                app = app,
                                downloadProgress = downloads[app.packageName],
                                drawableProvider = drawableProvider,
                                onClick = { onOpenDetail(app.packageName) }
                            )
                            if (idx < otherConnected.lastIndex) {
                                HorizontalDivider(color = GlowTheme.colors.border.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }

            // Empty onboarding prompt when nothing is connected yet
            if (connectedApps.isEmpty()) {
                item {
                    GlowCard(contentPadding = PaddingValues(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = GlowTheme.colors.accentContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Link, contentDescription = null, tint = GlowTheme.colors.accent, modifier = Modifier.size(19.dp))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Connect your first repo", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Paste any GitHub repository URL to auto-detect metadata, versions, and APK releases.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onAddRepository,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("empty_add_repo_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste GitHub URL")
                            }
                        }
                    }
                }
            }

            // Needs attention
            if (errorApps.isNotEmpty()) {
                item { SectionHeader("Needs Attention (${errorApps.size})") }
                items(errorApps, key = { "err_${it.packageName}" }) { app ->
                    GlowCard(onClick = { onOpenDetail(app.packageName) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconTile(
                                packageName = app.packageName,
                                appName = app.displayName,
                                iconUrl = app.iconUrl,
                                drawableProvider = drawableProvider,
                                size = 40.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = app.lastError ?: "No APK asset in latest release.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowTheme.colors.warning,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Recent Activity preview
            if (recentLogs.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Recent Activity",
                        trailing = {
                            TextButton(
                                onClick = onOpenActivity,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text("View all", color = GlowTheme.colors.accent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    )
                }
                item {
                    GlowCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                        recentLogs.take(3).forEachIndexed { idx, log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = log.appName ?: "System",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = log.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.isError) GlowTheme.colors.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = Formatters.formatRelativeTime(log.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowTheme.colors.textTertiary
                                )
                            }
                            if (idx < minOf(2, recentLogs.lastIndex)) {
                                HorizontalDivider(color = GlowTheme.colors.border.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCounter(dotColor: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CompactConnectedAppRow(
    app: ManagedAppEntity,
    downloadProgress: DownloadProgress?,
    drawableProvider: (String) -> Drawable?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIconTile(
                packageName = app.packageName,
                appName = app.displayName,
                iconUrl = app.iconUrl,
                drawableProvider = drawableProvider,
                size = 42.dp,
                cornerRadius = 10.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${app.owner}/${app.repo}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = GlowTheme.colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                when (app.updateState) {
                    UpdateState.UP_TO_DATE.name -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = GlowTheme.colors.success, modifier = Modifier.size(13.dp))
                            Text(
                                text = app.installedVersionName ?: "Current",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = GlowTheme.colors.success
                            )
                        }
                    }
                    UpdateState.NOT_INSTALLED.name -> {
                        StatusPill(
                            label = "Not installed",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    UpdateState.ERROR.name -> {
                        StatusPill(
                            label = "Error",
                            containerColor = GlowTheme.colors.errorContainer,
                            contentColor = GlowTheme.colors.error
                        )
                    }
                    else -> {
                        Text(
                            text = app.installedVersionName ?: app.latestTag ?: "Pending",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (app.lastCheckedAt != null) {
                    Text(
                        text = Formatters.formatRelativeTime(app.lastCheckedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = GlowTheme.colors.textTertiary
                    )
                }
            }
        }
        if (downloadProgress != null && downloadProgress.status == DownloadStatus.DOWNLOADING) {
            Spacer(Modifier.height(8.dp))
            DownloadProgressStrip(downloadProgress)
        }
    }
}

@Composable
private fun DashboardUpdateCard(
    app: ManagedAppEntity,
    downloadProgress: DownloadProgress?,
    drawableProvider: (String) -> Drawable?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onOpenDetail: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    GlowCard(modifier = Modifier.testTag("update_card_${app.packageName}")) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenDetail),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconTile(
                packageName = app.packageName,
                appName = app.displayName,
                iconUrl = app.iconUrl,
                drawableProvider = drawableProvider,
                size = 46.dp,
                cornerRadius = 11.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = app.installedVersionName ?: "—",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = GlowTheme.colors.textTertiary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = GlowTheme.colors.accent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = app.latestTag ?: "—",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = GlowTheme.colors.accent
                    )
                }
            }
            val sizeLabel = app.latestApkSizeBytes.takeIf { it > 0L }?.let(Formatters::formatBytes)
            if (sizeLabel != null) {
                Text(
                    text = sizeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = GlowTheme.colors.textTertiary
                )
            }
        }

        if (!app.latestReleaseNotes.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (expanded) "Hide changelog" else "What's new",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = GlowTheme.colors.textTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = app.latestReleaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        if (downloadProgress != null) {
            Spacer(Modifier.height(10.dp))
            when (downloadProgress.status) {
                DownloadStatus.QUEUED,
                DownloadStatus.DOWNLOADING,
                DownloadStatus.VERIFYING,
                DownloadStatus.INSTALLING -> DownloadProgressStrip(downloadProgress)
                DownloadStatus.READY_TO_INSTALL -> downloadProgress.verification?.let { VerificationSummaryCard(it) }
                DownloadStatus.FAILED -> {
                    if (downloadProgress.verification != null) {
                        VerificationSummaryCard(downloadProgress.verification)
                    } else {
                        Text(
                            text = downloadProgress.errorMessage ?: "Download failed.",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowTheme.colors.error
                        )
                    }
                }
                else -> Unit
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (downloadProgress?.status) {
                DownloadStatus.DOWNLOADING -> {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }
                DownloadStatus.READY_TO_INSTALL -> {
                    Button(
                        onClick = onInstall,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("install_button_${app.packageName}")
                    ) {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Install Now")
                    }
                }
                DownloadStatus.QUEUED,
                DownloadStatus.VERIFYING,
                DownloadStatus.INSTALLING -> {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when (downloadProgress.status) {
                                DownloadStatus.QUEUED -> "Queued"
                                DownloadStatus.VERIFYING -> "Verifying"
                                else -> "Installing"
                            }
                        )
                    }
                }
                else -> {
                    Button(
                        onClick = onDownload,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("update_button_${app.packageName}")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (downloadProgress?.status == DownloadStatus.FAILED) "Retry" else "Update Now")
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenDetail,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text("Details")
            }
        }
    }
}
