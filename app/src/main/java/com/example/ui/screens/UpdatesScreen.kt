package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ManagedAppEntity
import com.example.domain.DownloadProgress
import com.example.domain.DownloadStatus
import com.example.domain.Formatters
import com.example.domain.UpdateState
import com.example.ui.components.AppIconTile
import com.example.ui.components.CheckCircleBadge
import com.example.ui.components.DownloadProgressStrip
import com.example.ui.components.GlowCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VerificationSummaryCard
import com.example.ui.theme.GlowTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun UpdatesScreen(
    apps: List<ManagedAppEntity>,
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
    onAddRepository: () -> Unit,
    modifier: Modifier = Modifier
) {
    val installedApps = remember(apps) { apps.filter { it.isInstalled } }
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
    val activeDownloads = remember(downloads) {
        downloads.values.filter {
            it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.VERIFYING ||
                it.status == DownloadStatus.READY_TO_INSTALL
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Updates",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Last checked: ${Formatters.formatRelativeTime(lastGlobalCheckAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = onCheckNow,
                            enabled = !isChecking,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("check_now_button")
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isChecking) "Checking" else "Check Now")
                        }
                    }
                }
            }

            // Stats Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricStatTile(
                        value = installedApps.size.toString(),
                        label = "Monitored",
                        accent = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        value = availableUpdates.size.toString(),
                        label = "Available",
                        accent = if (availableUpdates.isNotEmpty()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        value = upToDateApps.size.toString(),
                        label = "Up to date",
                        accent = GlowTheme.colors.success,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Rate-limit notice
            if (rateLimitResetAt != null) {
                item {
                    Surface(
                        color = GlowTheme.colors.warningContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = stringResource(R.string.cd_warning_badge),
                                tint = GlowTheme.colors.warning
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GitHub API Rate Limit Reached",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GlowTheme.colors.warning
                                )
                                Text(
                                    text = "Resets ${Formatters.formatRelativeTime(rateLimitResetAt * 1000L)}. Cached results are shown safely.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Active / Ready to install banner if user downloaded from Apps/Detail
            if (availableUpdates.isEmpty() && activeDownloads.isNotEmpty()) {
                item { SectionHeader("Downloads") }
                items(activeDownloads, key = { "dl_${it.packageName}" }) { dl ->
                    val app = apps.firstOrNull { it.packageName == dl.packageName }
                    if (app != null) {
                        UpdateItemCard(
                            app = app,
                            downloadProgress = dl,
                            drawableProvider = drawableProvider,
                            onDownload = { onDownloadApp(app.packageName) },
                            onCancel = { onCancelDownload(app.packageName) },
                            onInstall = { onInstallApp(app.packageName) },
                            onOpenDetail = { onOpenDetail(app.packageName) }
                        )
                    }
                }
            }

            // Available Updates List
            if (availableUpdates.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Available Updates (${availableUpdates.size})",
                        trailing = {
                            if (availableUpdates.size > 1) {
                                TextButton(
                                    onClick = { onUpdateAll(availableUpdates.map { it.packageName }) },
                                    enabled = !isUpdatingAll,
                                    modifier = Modifier.testTag("update_all_button")
                                ) {
                                    Text(if (isUpdatingAll) "Downloading…" else "Update All")
                                }
                            }
                        }
                    )
                }

                items(availableUpdates, key = { it.packageName }) { app ->
                    UpdateItemCard(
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

            // Error notices for installed apps whose checks failed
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
                                size = 44.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = app.lastError
                                        ?: "No APK asset published in latest release.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GlowTheme.colors.warning,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                label = if (app.updateState == UpdateState.NO_APK_ASSET.name) "No APK" else "Check",
                                containerColor = GlowTheme.colors.warningContainer,
                                contentColor = GlowTheme.colors.warning
                            )
                        }
                    }
                }
            }

            // Empty / Up-to-date states
            if (installedApps.isEmpty()) {
                item {
                    GlowCard(contentPadding = PaddingValues(22.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_onboarding_hero),
                                contentDescription = stringResource(R.string.cd_onboarding_hero),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Ready to Monitor Apps",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Install a supported Glow Labs app or add any public GitHub repository to track real APK releases automatically.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = onAddRepository,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("empty_add_repo_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Add GitHub Repository")
                            }
                        }
                    }
                }
            } else if (availableUpdates.isEmpty() && activeDownloads.isEmpty()) {
                item {
                    GlowCard(contentPadding = PaddingValues(20.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_all_uptodate),
                                contentDescription = stringResource(R.string.cd_all_uptodate_hero),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (upToDateApps.isNotEmpty()) "All Caught Up" else "Check Your Apps",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (upToDateApps.isNotEmpty()) {
                                    "All ${upToDateApps.size} verified installed app(s) are running their latest GitHub release."
                                } else {
                                    "Tap Check Now to fetch the latest GitHub Releases for your ${installedApps.size} monitored app(s)."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = onAddRepository,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Track Another Repo")
                            }
                        }
                    }
                }
            }

            // Up to date compact list
            if (upToDateApps.isNotEmpty()) {
                item { SectionHeader("Up to Date (${upToDateApps.size})") }
                item {
                    GlowCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                        upToDateApps.forEachIndexed { idx, app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDetail(app.packageName) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconTile(
                                    packageName = app.packageName,
                                    appName = app.displayName,
                                    iconUrl = app.iconUrl,
                                    drawableProvider = drawableProvider,
                                    size = 42.dp,
                                    cornerRadius = 11.dp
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
                                        text = "${app.installedVersionName ?: "—"} • ${app.owner}/${app.repo}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                CheckCircleBadge(text = "Current")
                            }
                            if (idx < upToDateApps.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateItemCard(
    app: ManagedAppEntity,
    downloadProgress: DownloadProgress?,
    drawableProvider: (String) -> Drawable?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onOpenDetail: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    GlowCard(
        modifier = Modifier.testTag("update_card_${app.packageName}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconTile(
                packageName = app.packageName,
                appName = app.displayName,
                iconUrl = app.iconUrl,
                drawableProvider = drawableProvider,
                size = 54.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = app.installedVersionName ?: "—",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = app.latestTag ?: "—",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(2.dp))
                val meta = listOfNotNull(
                    app.latestPublishedAt?.takeIf { it.isNotBlank() }?.let(Formatters::formatIsoDate),
                    app.latestApkSizeBytes.takeIf { it > 0L }?.let(Formatters::formatBytes)
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = GlowTheme.colors.textTertiary
                    )
                }
            }

            if (app.latestIsPreRelease) {
                StatusPill(
                    label = "Pre-release",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // Release notes expandable preview
        if (!app.latestReleaseNotes.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (expanded) "Hide release notes" else "Release notes",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Text(
                    text = app.latestReleaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // Download / Verification state
        if (downloadProgress != null) {
            Spacer(Modifier.height(12.dp))
            when (downloadProgress.status) {
                DownloadStatus.QUEUED,
                DownloadStatus.DOWNLOADING,
                DownloadStatus.VERIFYING,
                DownloadStatus.INSTALLING -> {
                    DownloadProgressStrip(progress = downloadProgress)
                }
                DownloadStatus.READY_TO_INSTALL -> {
                    downloadProgress.verification?.let { VerificationSummaryCard(it) }
                }
                DownloadStatus.FAILED -> {
                    if (downloadProgress.verification != null) {
                        VerificationSummaryCard(downloadProgress.verification)
                    } else {
                        Text(
                            text = downloadProgress.errorMessage ?: "Download failed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GlowTheme.colors.error
                        )
                    }
                }
                else -> Unit
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (downloadProgress?.status) {
                DownloadStatus.DOWNLOADING -> {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }
                DownloadStatus.READY_TO_INSTALL -> {
                    Button(
                        onClick = onInstall,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                            .testTag("install_button_${app.packageName}")
                    ) {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Install Now")
                    }
                }
                DownloadStatus.QUEUED,
                DownloadStatus.VERIFYING,
                DownloadStatus.INSTALLING -> {
                    FilledTonalButton(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                            .testTag("update_button_${app.packageName}")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (downloadProgress?.status == DownloadStatus.FAILED) "Retry" else "Update")
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenDetail,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(44.dp)
            ) {
                Text("Details")
            }
        }
    }
}
