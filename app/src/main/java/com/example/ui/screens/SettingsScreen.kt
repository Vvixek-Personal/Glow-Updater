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
import androidx.compose.material.icons.rounded.Key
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
    hasGitHubToken: Boolean,
    canInstallPackages: Boolean,
    isSyncingCatalog: Boolean,
    onAutoCheckChanged: (Boolean) -> Unit,
    onIntervalChanged: (CheckInterval) -> Unit,
    onNotificationsChanged: (Boolean) -> Unit,
    onWifiOnlyChanged: (Boolean) -> Unit,
    onAppearanceChanged: (AppearanceMode) -> Unit,
    onDefaultChannelChanged: (ReleaseChannel) -> Unit,
    onSaveGitHubToken: (String) -> Unit,
    onClearGitHubToken: () -> Unit,
    onSaveCatalogConfig: (url: String, expectedSha: String) -> Unit,
    onSyncCatalogNow: () -> Unit,
    onClearApks: () -> Unit,
    onOpenUnknownSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCatalogDialog by remember { mutableStateOf(false) }
    var showTokenDialog by remember { mutableStateOf(false) }
    var showSigningGuideDialog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationsChanged(granted)
    }

    if (showTokenDialog) {
        var tokenInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            shape = RoundedCornerShape(16.dp),
            title = { Text("GitHub Authentication") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Connect a Personal Access Token for private repositories and higher API rate limits. Encrypted locally with Android Keystore AES-256-GCM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("GitHub PAT") },
                        placeholder = { Text("ghp_… or github_pat_…") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(10.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                Row {
                    if (hasGitHubToken) {
                        TextButton(onClick = {
                            onClearGitHubToken()
                            showTokenDialog = false
                        }) { Text("Remove", color = GlowTheme.colors.error) }
                    }
                    TextButton(onClick = { showTokenDialog = false }) { Text("Cancel") }
                }
            },
            confirmButton = {
                Button(
                    enabled = tokenInput.isNotBlank(),
                    onClick = {
                        onSaveGitHubToken(tokenInput.trim())
                        showTokenDialog = false
                    }
                ) { Text("Save") }
            }
        )
    }

    if (showCatalogDialog) {
        var urlInput by remember { mutableStateOf(preferences.remoteCatalogUrl) }
        var shaInput by remember { mutableStateOf(preferences.remoteCatalogExpectedSha256) }
        AlertDialog(
            onDismissRequest = { showCatalogDialog = false },
            shape = RoundedCornerShape(16.dp),
            title = { Text("Remote Catalog Endpoint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Optional HTTPS JSON catalog endpoint to distribute app entries across Glow Labs devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("HTTPS Catalog URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shaInput,
                        onValueChange = { shaInput = it },
                        label = { Text("Expected SHA-256 (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = { TextButton(onClick = { showCatalogDialog = false }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    onSaveCatalogConfig(urlInput.trim(), shaInput.trim())
                    showCatalogDialog = false
                }) { Text("Save") }
            }
        )
    }

    if (showSigningGuideDialog) {
        AlertDialog(
            onDismissRequest = { showSigningGuideDialog = false },
            shape = RoundedCornerShape(16.dp),
            title = { Text("Persistent Signing & Privacy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "• Persistent CI Keystore: Store RELEASE_KEYSTORE_BASE64, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD, and EXPECTED_SIGNING_CERT_SHA256 in GitHub Actions Secrets. Never generate a fresh debug key per release.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Certificate Gate: The CI workflow compares every newly built APK's SHA-256 fingerprint against the previously published release and aborts on mismatch.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Privacy: Zero telemetry. Tokens are encrypted with Android Keystore AES-256-GCM and sent exclusively to GitHub HTTPS hosts.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = { Button(onClick = { showSigningGuideDialog = false }) { Text("Done") } }
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Settings", style = MaterialTheme.typography.displaySmall) }

            item { SectionHeader("Updates & Scheduling") }
            item {
                GlowCard {
                    ToggleRow(
                        title = "Automatic Background Checks",
                        subtitle = "Periodic WorkManager checks (respects Doze & battery)",
                        checked = preferences.autoCheckEnabled,
                        onCheckedChange = onAutoCheckChanged,
                        testTag = "settings_auto_check_switch"
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = GlowTheme.colors.border)
                    Spacer(Modifier.height(10.dp))
                    Text("Interval", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    HorizontalDivider(color = GlowTheme.colors.border)
                    Spacer(Modifier.height(10.dp))
                    Text("Default Channel", style = MaterialTheme.typography.titleSmall)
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

            item { SectionHeader("GitHub & Security") }
            item {
                GlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = if (hasGitHubToken) GlowTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Private Repo Token", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (hasGitHubToken) "Encrypted via Android Keystore" else "Not configured (public repos only)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasGitHubToken) GlowTheme.colors.success else GlowTheme.colors.textTertiary
                                )
                            }
                        }
                        TextButton(onClick = { showTokenDialog = true }) {
                            Text(if (hasGitHubToken) "Manage" else "Add", color = GlowTheme.colors.accent)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = GlowTheme.colors.border)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Install Unknown Apps", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (canInstallPackages) "Allowed for Glow Updater" else "Required to launch APK installs",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canInstallPackages) GlowTheme.colors.success else GlowTheme.colors.warning
                            )
                        }
                        TextButton(onClick = onOpenUnknownSources) {
                            Text(if (canInstallPackages) "Manage" else "Enable", color = GlowTheme.colors.accent)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = GlowTheme.colors.border)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showSigningGuideDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(40.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Persistent Signing & CI Guide")
                    }
                }
            }

            item { SectionHeader("Notifications & Downloads") }
            item {
                GlowCard {
                    ToggleRow(
                        title = "Update Alerts",
                        subtitle = if (hasNotificationPermission) "Notify once per new GitHub release" else "Permission not granted",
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
                    HorizontalDivider(color = GlowTheme.colors.border)
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = "Wi-Fi Only Downloads",
                        subtitle = "Avoid cellular data for APK updates",
                        checked = preferences.wifiOnlyDownloads,
                        onCheckedChange = onWifiOnlyChanged,
                        testTag = "settings_wifi_only_switch"
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = GlowTheme.colors.border)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cached APKs", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${storageInfo.apkCount} file(s) · ${Formatters.formatBytes(storageInfo.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GlowTheme.colors.textTertiary
                            )
                        }
                        OutlinedButton(
                            onClick = onClearApks,
                            enabled = storageInfo.totalBytes > 0L,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("settings_clear_apks_button")
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clean")
                        }
                    }
                }
            }

            item { SectionHeader("Appearance") }
            item {
                GlowCard {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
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

            item { SectionHeader("Catalog & About") }
            item {
                GlowCard {
                    Text("Remote Catalog (v${preferences.cachedCatalogVersion})", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = preferences.remoteCatalogUrl.ifBlank { "Bundled Glow Labs catalog" },
                        style = MaterialTheme.typography.labelSmall,
                        color = GlowTheme.colors.textTertiary,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showCatalogDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Configure") }
                        Button(
                            onClick = onSyncCatalogNow,
                            enabled = !isSyncingCatalog,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSyncingCatalog) "Syncing…" else "Sync")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = GlowTheme.colors.border)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = GlowTheme.colors.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Glow Updater ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                            Text("Vivek Singh — Glow Labs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                BuildConfig.APPLICATION_ID,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = GlowTheme.colors.textTertiary
                            )
                        }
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
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = GlowTheme.colors.textTertiary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
    }
}
