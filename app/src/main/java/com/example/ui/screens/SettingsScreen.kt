package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.preferences.UserPreferences
import com.example.domain.AppearanceMode
import com.example.domain.CheckInterval
import com.example.domain.Formatters
import com.example.domain.ReleaseChannel
import com.example.domain.StorageInfo
import com.example.ui.components.GlowCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.GlowTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    storageInfo: StorageInfo,
    hasNotificationPermission: Boolean,
    canInstallPackages: Boolean,
    isSyncingCatalog: Boolean,
    onAutoCheckChanged: (Boolean) -> Unit,
    onIntervalChanged: (CheckInterval) -> Unit,
    onNotificationsChanged: (Boolean) -> Unit,
    onWifiOnlyChanged: (Boolean) -> Unit,
    onAppearanceChanged: (AppearanceMode) -> Unit,
    onDefaultChannelChanged: (ReleaseChannel) -> Unit,
    onSaveCatalogConfig: (url: String, expectedSha: String) -> Unit,
    onSyncCatalogNow: () -> Unit,
    onClearApks: () -> Unit,
    onOpenUnknownSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCatalogDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationsChanged(granted)
    }

    if (showCatalogDialog) {
        var urlInput by remember { mutableStateOf(preferences.remoteCatalogUrl) }
        var shaInput by remember { mutableStateOf(preferences.remoteCatalogExpectedSha256) }
        AlertDialog(
            onDismissRequest = { showCatalogDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remote Catalog Endpoint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Provide a versioned HTTPS JSON catalog endpoint to discover new Glow Labs apps remotely. Optionally pin its SHA-256 digest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("HTTPS Catalog URL") },
                        placeholder = { Text("https://example.com/catalog.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shaInput,
                        onValueChange = { shaInput = it },
                        label = { Text("Expected SHA-256 (optional)") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCatalogDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCatalogConfig(urlInput.trim(), shaInput.trim())
                        showCatalogDialog = false
                    }
                ) { Text("Save") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Privacy & Security") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "• No tracking or telemetry: Glow Updater talks directly to GitHub's HTTPS API and your optional catalog endpoint.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Targeted package visibility: Uses Android 11+ <queries> rules instead of broad QUERY_ALL_PACKAGES scanning by default.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• No silent installs: Every APK is verified for package ID, versionCode, signing certificate match, and optional SHA-256 before Android's PackageInstaller prompts you.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• No embedded GitHub tokens: Only public repositories are queried directly from the device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("Done") }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall
                )
            }

            // Background Updates
            item { SectionHeader("Updates & Scheduling") }
            item {
                GlowCard {
                    ToggleRow(
                        title = "Automatic Background Checks",
                        subtitle = "Uses WorkManager (best-effort scheduling respecting Doze & battery)",
                        checked = preferences.autoCheckEnabled,
                        onCheckedChange = onAutoCheckChanged,
                        testTag = "settings_auto_check_switch"
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    Text("Check Interval", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CheckInterval.entries.forEach { interval ->
                            FilterChip(
                                selected = preferences.checkInterval == interval,
                                onClick = { onIntervalChanged(interval) },
                                label = {
                                    Text(
                                        when (interval) {
                                            CheckInterval.SIX_HOURS -> "6h"
                                            CheckInterval.TWELVE_HOURS -> "12h"
                                            CheckInterval.DAILY -> "Daily"
                                            CheckInterval.WEEKLY -> "Weekly"
                                        }
                                    )
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    Text("Default Release Channel", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReleaseChannel.entries.forEach { channel ->
                            FilterChip(
                                selected = preferences.defaultChannel == channel,
                                onClick = { onDefaultChannelChanged(channel) },
                                label = { Text(channel.label) }
                            )
                        }
                    }
                }
            }

            // Notifications & Downloads
            item { SectionHeader("Notifications & Downloads") }
            item {
                GlowCard {
                    ToggleRow(
                        title = "Update Notifications",
                        subtitle = if (hasNotificationPermission) "Alert once per new GitHub release"
                        else "System permission not granted",
                        checked = preferences.notificationsEnabled && hasNotificationPermission,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onNotificationsChanged(enabled)
                            }
                        },
                        testTag = "settings_notifications_switch"
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = "Wi-Fi Only Downloads",
                        subtitle = "Avoid downloading APK files over metered cellular data",
                        checked = preferences.wifiOnlyDownloads,
                        onCheckedChange = onWifiOnlyChanged,
                        testTag = "settings_wifi_only_switch"
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Install Unknown Apps", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (canInstallPackages) "Enabled for Glow Updater" else "Required to launch APK installs",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (canInstallPackages) GlowTheme.colors.success else GlowTheme.colors.warning
                            )
                        }
                        TextButton(onClick = onOpenUnknownSources) {
                            Text(if (canInstallPackages) "Manage" else "Enable")
                        }
                    }
                }
            }

            // Appearance
            item { SectionHeader("Appearance") }
            item {
                GlowCard {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppearanceMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.appearanceMode == mode,
                                onClick = { onAppearanceChanged(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_${mode.id}_chip")
                            )
                        }
                    }
                }
            }

            // Catalog & Storage
            item { SectionHeader("Catalog & Storage") }
            item {
                GlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remote App Catalog (v${preferences.cachedCatalogVersion})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = preferences.remoteCatalogUrl.ifBlank { "Using bundled Glow Labs catalog" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showCatalogDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Configure URL")
                        }
                        Button(
                            onClick = onSyncCatalogNow,
                            enabled = !isSyncingCatalog,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSyncingCatalog) "Syncing…" else "Sync Now")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Downloaded APKs", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${storageInfo.apkCount} file(s) • ${Formatters.formatBytes(storageInfo.totalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onClearApks,
                            enabled = storageInfo.totalBytes > 0L,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_clear_apks_button")
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clean")
                        }
                    }
                }
            }

            // About
            item { SectionHeader("About Glow Updater") }
            item {
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Glow Updater ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Built by Vivek Singh — Glow Labs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                BuildConfig.APPLICATION_ID,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = GlowTheme.colors.textTertiary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Privacy & Security Architecture")
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
