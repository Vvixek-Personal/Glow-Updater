package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.DiscoveredAppCandidate
import com.example.domain.Formatters
import com.example.domain.ReleaseChannel
import com.example.ui.theme.GlowTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

sealed class RepoDiscoveryUiState {
    data object Idle : RepoDiscoveryUiState()
    data class Inspecting(val url: String) : RepoDiscoveryUiState()
    data class Discovered(val candidate: DiscoveredAppCandidate) : RepoDiscoveryUiState()
    data class RequiresAuth(val owner: String, val repo: String, val reason: String) : RepoDiscoveryUiState()
    data class Error(val message: String) : RepoDiscoveryUiState()
}

/**
 * Repository-first automatic discovery bottom sheet.
 * User simply pastes a GitHub repository URL; Glow Updater automatically inspects Gradle,
 * strings.xml, AndroidManifest.xml, README, and Releases with zero manual app-type selection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverRepositorySheet(
    uiState: RepoDiscoveryUiState,
    hasToken: Boolean,
    initialUrl: String = "",
    onInspectUrl: (String) -> Unit,
    onSaveTokenAndRetry: (token: String, url: String) -> Unit,
    onConfirmCandidate: (
        candidate: DiscoveredAppCandidate,
        packageNameOverride: String,
        displayNameOverride: String,
        channelOverride: ReleaseChannel,
        expectedSha256: String?
    ) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var tokenInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = {
            onReset()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Connect Repository",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Paste a GitHub repo link. Glow Updater automatically detects Android metadata, package ID, version, and APK releases.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://github.com/owner/repo") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("discover_repo_url_input")
                )
            }

            if (uiState is RepoDiscoveryUiState.Idle || uiState is RepoDiscoveryUiState.Error) {
                Button(
                    onClick = { onInspectUrl(urlInput) },
                    enabled = urlInput.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("discover_analyze_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Inspect Repository")
                }
            }

            when (uiState) {
                is RepoDiscoveryUiState.Idle -> Unit

                is RepoDiscoveryUiState.Inspecting -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = GlowTheme.colors.accent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Analyzing repository…", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Reading metadata, Gradle config, strings.xml, README & releases",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is RepoDiscoveryUiState.Error -> {
                    Surface(
                        color = GlowTheme.colors.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, GlowTheme.colors.error.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = GlowTheme.colors.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is RepoDiscoveryUiState.RequiresAuth -> {
                    Surface(
                        color = GlowTheme.colors.warningContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.5.dp, GlowTheme.colors.warning.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = GlowTheme.colors.warning, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Private Repo Authentication", style = MaterialTheme.typography.titleSmall, color = GlowTheme.colors.warning)
                            }
                            Text(
                                text = uiState.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                label = { Text("GitHub Personal Access Token") },
                                placeholder = { Text("ghp_… or github_pat_…") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Encrypted on-device with Android Keystore AES-256-GCM. Only sent to GitHub HTTPS hosts.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onSaveTokenAndRetry(tokenInput, urlInput) },
                                enabled = tokenInput.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Text(if (hasToken) "Update Token & Retry" else "Connect & Inspect")
                            }
                        }
                    }
                }

                is RepoDiscoveryUiState.Discovered -> {
                    val c = uiState.candidate
                    var nameOverride by remember(c) { mutableStateOf(c.displayName) }
                    var packageOverride by remember(c) { mutableStateOf(c.packageName.orEmpty()) }
                    var channelOverride by remember(c) { mutableStateOf(c.channel) }
                    var shaOverride by remember(c) { mutableStateOf("") }
                    var showManualAdjust by remember(c) { mutableStateOf(c.packageName.isNullOrBlank()) }
                    var validationError by remember { mutableStateOf<String?>(null) }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.75.dp, GlowTheme.colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIconTile(
                                    packageName = c.packageName ?: "",
                                    appName = c.displayName,
                                    iconUrl = c.iconUrl,
                                    drawableProvider = { null },
                                    size = 48.dp,
                                    cornerRadius = 12.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = nameOverride.ifBlank { c.repo },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = packageOverride.ifBlank { "Package ID not detected" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (packageOverride.isBlank()) GlowTheme.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            label = if (c.isAndroidApp) "Android App" else "Unknown Type",
                                            containerColor = if (c.isAndroidApp) GlowTheme.colors.successContainer else GlowTheme.colors.warningContainer,
                                            contentColor = if (c.isAndroidApp) GlowTheme.colors.success else GlowTheme.colors.warning,
                                            icon = if (c.isAndroidApp) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber
                                        )
                                        if (c.isPrivate) {
                                            StatusPill(
                                                label = "Private",
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = GlowTheme.colors.border)

                            // Auto-detected release summary
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                InfoPair("Latest", c.latestTag ?: "None")
                                InfoPair("Version Code", c.latestVersionCode?.toString() ?: "—")
                                InfoPair(
                                    "APK",
                                    if (c.latestApkSizeBytes > 0L) Formatters.formatBytes(c.latestApkSizeBytes)
                                    else if (c.latestApkUrl != null) "Attached" else "Missing"
                                )
                            }

                            if (!c.latestPublishedAt.isNullOrBlank()) {
                                Text(
                                    text = "Released ${Formatters.formatIsoDate(c.latestPublishedAt)} · Sources: ${c.detectedSources.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowTheme.colors.textTertiary
                                )
                            }

                            if (c.missingFields.isNotEmpty()) {
                                Surface(
                                    color = GlowTheme.colors.warningContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Missing / unverified fields",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = GlowTheme.colors.warning
                                        )
                                        c.missingFields.forEach { field ->
                                            Text(
                                                text = "• $field",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ReleaseChannel.entries.forEach { option ->
                                        FilterChip(
                                            selected = channelOverride == option,
                                            onClick = { channelOverride = option },
                                            label = { Text(option.label) }
                                        )
                                    }
                                }
                                TextButton(onClick = { showManualAdjust = !showManualAdjust }) {
                                    Text(if (showManualAdjust) "Hide Edit" else "Edit Details")
                                }
                            }

                            AnimatedVisibility(visible = showManualAdjust) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = nameOverride,
                                        onValueChange = { nameOverride = it },
                                        label = { Text("App Name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = packageOverride,
                                        onValueChange = { packageOverride = it },
                                        label = { Text("Android Package ID") },
                                        placeholder = { Text("com.example.app") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = shaOverride,
                                        onValueChange = { shaOverride = it },
                                        label = { Text("Pinned Signing Cert SHA-256 (optional)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            if (validationError != null) {
                                Text(
                                    text = validationError!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlowTheme.colors.error
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onReset,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("Re-scan")
                        }
                        Button(
                            onClick = {
                                if (!Formatters.isValidPackageName(packageOverride)) {
                                    showManualAdjust = true
                                    validationError = "Enter a valid Android package ID (e.g., com.glowlabs.luma)."
                                } else {
                                    validationError = null
                                    onConfirmCandidate(
                                        c,
                                        packageOverride.trim(),
                                        nameOverride.trim().ifBlank { c.repo },
                                        channelOverride,
                                        shaOverride.trim().ifBlank { null }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.6f)
                                .height(46.dp)
                                .testTag("discover_confirm_button")
                        ) {
                            Text("Add to Glow Updater")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPair(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GlowTheme.colors.textTertiary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
