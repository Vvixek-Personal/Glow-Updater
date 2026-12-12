package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ManagedAppEntity
import com.example.domain.Formatters
import com.example.domain.UpdateState
import com.example.ui.components.AppIconTile
import com.example.ui.components.GlowCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.GlowTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

private enum class AppFilter(val label: String) {
    ALL("All"),
    INSTALLED("Installed"),
    CATALOG("Catalog")
}

@Composable
fun AppsScreen(
    apps: List<ManagedAppEntity>,
    drawableProvider: (String) -> Drawable?,
    onRefreshDiscovery: () -> Unit,
    onAddRepository: () -> Unit,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppFilter.ALL) }

    val filteredApps = remember(apps, query, filter) {
        apps.filter { app ->
            val matchesFilter = when (filter) {
                AppFilter.ALL -> true
                AppFilter.INSTALLED -> app.isInstalled
                AppFilter.CATALOG -> !app.isInstalled
            }
            val matchesQuery = query.isBlank() ||
                app.displayName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true) ||
                "${app.owner}/${app.repo}".contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val installedList = remember(filteredApps) { filteredApps.filter { it.isInstalled } }
    val catalogOnlyList = remember(filteredApps) { filteredApps.filter { !it.isInstalled } }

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
                            text = "Apps",
                            style = MaterialTheme.typography.displaySmall
                        )
                        Text(
                            text = "${apps.count { it.isInstalled }} installed · ${apps.size} tracked",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowTheme.colors.textTertiary
                        )
                    }
                    IconButton(
                        onClick = onRefreshDiscovery,
                        modifier = Modifier.testTag("apps_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh)
                        )
                    }
                }
            }

            // Prominent repository-first connect bar
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, GlowTheme.colors.accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAddRepository)
                        .testTag("apps_add_repo_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = GlowTheme.colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Paste a GitHub repository URL",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Auto-detects package ID, version, and APK releases",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_add_app),
                            tint = GlowTheme.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter apps, packages, or repos") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("apps_search_input")
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            if (installedList.isNotEmpty()) {
                item { SectionHeader("Installed (${installedList.size})") }
                items(installedList, key = { it.packageName }) { app ->
                    ManagedAppRowCard(
                        app = app,
                        drawableProvider = drawableProvider,
                        onClick = { onOpenDetail(app.packageName) }
                    )
                }
            }

            if (catalogOnlyList.isNotEmpty()) {
                item { SectionHeader("Catalog & Remote (${catalogOnlyList.size})") }
                items(catalogOnlyList, key = { "cat_${it.packageName}" }) { app ->
                    ManagedAppRowCard(
                        app = app,
                        drawableProvider = drawableProvider,
                        onClick = { onOpenDetail(app.packageName) }
                    )
                }
            }

            if (filteredApps.isEmpty()) {
                item {
                    GlowCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No matching apps", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Paste a GitHub URL above to auto-discover an Android app.",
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

@Composable
private fun ManagedAppRowCard(
    app: ManagedAppEntity,
    drawableProvider: (String) -> Drawable?,
    onClick: () -> Unit
) {
    GlowCard(
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.testTag("app_card_${app.packageName}")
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
                size = 44.dp,
                cornerRadius = 11.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${app.owner}/${app.repo}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusBadge = when (app.updateState) {
                        UpdateState.UPDATE_AVAILABLE.name -> Triple(
                            "Update ${app.latestTag ?: ""}".trim(),
                            GlowTheme.colors.accentContainer,
                            GlowTheme.colors.accent
                        )
                        UpdateState.UP_TO_DATE.name -> Triple(
                            app.installedVersionName ?: "Current",
                            GlowTheme.colors.successContainer,
                            GlowTheme.colors.success
                        )
                        UpdateState.NOT_INSTALLED.name -> Triple(
                            if (app.verifiedIdentifiers) "Not installed" else "Needs repo",
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        UpdateState.ERROR.name -> Triple(
                            "Check error",
                            GlowTheme.colors.errorContainer,
                            GlowTheme.colors.error
                        )
                        UpdateState.NO_APK_ASSET.name -> Triple(
                            "No APK",
                            GlowTheme.colors.warningContainer,
                            GlowTheme.colors.warning
                        )
                        else -> Triple(
                            app.installedVersionName ?: "Pending",
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = statusBadge.first,
                        containerColor = statusBadge.second,
                        contentColor = statusBadge.third,
                        icon = when (app.updateState) {
                            UpdateState.UPDATE_AVAILABLE.name -> Icons.Rounded.DownloadForOffline
                            UpdateState.UP_TO_DATE.name -> Icons.Rounded.CheckCircle
                            else -> null
                        }
                    )
                    if (app.lastCheckedAt != null) {
                        Text(
                            text = Formatters.formatRelativeTime(app.lastCheckedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowTheme.colors.textTertiary
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = GlowTheme.colors.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
