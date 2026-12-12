package com.example.ui.screens

import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ManagedAppEntity
import com.example.data.local.ReleaseRecordEntity
import com.example.domain.ChecksumExtractor
import com.example.domain.DownloadProgress
import com.example.domain.DownloadStatus
import com.example.domain.Formatters
import com.example.domain.ReleaseChannel
import com.example.ui.components.AppIconTile
import com.example.ui.components.DownloadProgressStrip
import com.example.ui.components.GlowCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VerificationSummaryCard
import com.example.ui.theme.GlowTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AppDetailScreen(
    app: ManagedAppEntity?,
    releases: List<ReleaseRecordEntity>,
    downloadProgress: DownloadProgress?,
    drawableProvider: (String) -> Drawable?,
    canInstallPackages: Boolean,
    onBack: () -> Unit,
    onCheckNow: (String) -> Unit,
    onDownload: (packageName: String, tag: String?) -> Unit,
    onCancelDownload: (String) -> Unit,
    onInstall: (String) -> Unit,
    onOpenUnknownSources: () -> Unit,
    onChannelChange: (ReleaseChannel) -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onEditRepo: () -> Unit,
    onRemoveApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showRemoveConfirm by remember { mutableStateOf(false) }

    if (app == null) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Application not found", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
        return
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text("Stop Tracking ${app.displayName}?") },
            text = { Text("This removes ${app.displayName} from Glow Updater's monitored list without uninstalling the app.") },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveConfirm = false
                        onRemoveApp()
                    }
                ) { Text("Remove") }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Row {
                        IconButton(onClick = onEditRepo) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit repository")
                        }
                        IconButton(onClick = { onCheckNow(app.packageName) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                        }
                    }
                }
            }

            // Hero info card
            item {
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconTile(
                            packageName = app.packageName,
                            appName = app.displayName,
                            iconUrl = app.iconUrl,
                            drawableProvider = drawableProvider,
                            size = 68.dp,
                            cornerRadius = 18.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.displayName,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 2
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    label = if (app.isInstalled) "Installed" else "Not installed",
                                    containerColor = if (app.isInstalled) GlowTheme.colors.successContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (app.isInstalled) GlowTheme.colors.success
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatusPill(
                                    label = ReleaseChannel.fromId(app.channel).label,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (!app.verifiedIdentifiers && !app.isInstalled) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = GlowTheme.colors.warningContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Template entry: tap the Edit icon above to confirm the real Android package ID and GitHub repository for ${app.displayName}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Installed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = app.installedVersionName ?: "—",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                                if (app.installedVersionCode != null) {
                                    Text(
                                        text = "Code ${app.installedVersionCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GlowTheme.colors.textTertiary
                                    )
                                }
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Latest GitHub", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    text = app.latestTag ?: "—",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = app.latestApkSizeBytes.takeIf { it > 0L }?.let(Formatters::formatBytes)
                                        ?: "Tap check",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Download / Verify / Install area
                    if (downloadProgress != null) {
                        Spacer(Modifier.height(14.dp))
                        when (downloadProgress.status) {
                            DownloadStatus.QUEUED,
                            DownloadStatus.DOWNLOADING,
                            DownloadStatus.VERIFYING,
                            DownloadStatus.INSTALLING -> DownloadProgressStrip(downloadProgress)
                            DownloadStatus.READY_TO_INSTALL -> {
                                downloadProgress.verification?.let { VerificationSummaryCard(it) }
                            }
                            DownloadStatus.FAILED -> {
                                if (downloadProgress.verification != null) {
                                    VerificationSummaryCard(downloadProgress.verification)
                                } else {
                                    Text(
                                        downloadProgress.errorMessage ?: "Download failed.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GlowTheme.colors.error
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }

                    if (!canInstallPackages && downloadProgress?.status == DownloadStatus.READY_TO_INSTALL) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenUnknownSources,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Allow Installing Unknown Apps")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (downloadProgress?.status) {
                            DownloadStatus.DOWNLOADING -> {
                                OutlinedButton(
                                    onClick = { onCancelDownload(app.packageName) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cancel Download")
                                }
                            }
                            DownloadStatus.READY_TO_INSTALL -> {
                                Button(
                                    onClick = { onInstall(app.packageName) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                        .testTag("detail_install_button")
                                ) {
                                    Icon(Icons.Rounded.InstallMobile, contentDescription = null)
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
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Working…")
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { onDownload(app.packageName, null) },
                                    enabled = !app.latestApkUrl.isNullOrBlank(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                        .testTag("detail_download_button")
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (app.latestApkUrl.isNullOrBlank()) "No APK Asset" else "Download & Verify")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val url = app.latestHtmlUrl ?: "https://github.com/${app.owner}/${app.repo}/releases"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open ${app.owner}/${app.repo}")
                    }
                }
            }

            // Security & Preferences
            item { SectionHeader("Repository & Security") }
            item {
                GlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Monitor for Updates", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Include in automatic background checks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = app.enabled, onCheckedChange = onEnabledChange)
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    Text("Release Channel", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val currentChannel = ReleaseChannel.fromId(app.channel)
                        ReleaseChannel.entries.forEach { option ->
                            FilterChip(
                                selected = currentChannel == option,
                                onClick = { onChannelChange(option) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                    if (!app.installedSignerSha256.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Spacer(Modifier.height(10.dp))
                        Text("Installed Signing Cert (SHA-256)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = ChecksumExtractor.formatFingerprint(app.installedSignerSha256),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (!app.expectedSha256.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Catalog Pinned Cert (SHA-256)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = ChecksumExtractor.formatFingerprint(app.expectedSha256),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = GlowTheme.colors.success
                        )
                    }
                }
            }

            // Release Notes
            if (!app.latestReleaseNotes.isNullOrBlank()) {
                item { SectionHeader("Latest Release Notes") }
                item {
                    GlowCard {
                        Text(
                            text = app.latestReleaseName ?: app.latestTag.orEmpty(),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (!app.latestPublishedAt.isNullOrBlank()) {
                            Text(
                                text = Formatters.formatIsoDate(app.latestPublishedAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = GlowTheme.colors.textTertiary
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = app.latestReleaseNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Previous Releases
            if (releases.isNotEmpty()) {
                item { SectionHeader("Release History (${releases.size})") }
                items(releases, key = { "${it.packageName}_${it.tagName}" }) { rel ->
                    GlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = rel.tagName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    if (rel.isPreRelease) {
                                        StatusPill(
                                            label = "Pre-release",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Text(
                                    text = listOfNotNull(
                                        Formatters.formatIsoDate(rel.publishedAt).takeIf { it.isNotBlank() },
                                        rel.apkSizeBytes.takeIf { it > 0L }?.let(Formatters::formatBytes)
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowTheme.colors.textTertiary
                                )
                            }
                            if (!rel.apkDownloadUrl.isNullOrBlank()) {
                                TextButton(onClick = { onDownload(app.packageName, rel.tagName) }) {
                                    Text("Get APK")
                                }
                            }
                        }
                        if (rel.body.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = rel.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Danger action: stop tracking
            item {
                OutlinedButton(
                    onClick = { showRemoveConfirm = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = GlowTheme.colors.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Stop Tracking App", color = GlowTheme.colors.error)
                }
            }
        }
    }
}
