package com.example.ui

import android.net.Uri
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.ManagedAppEntity
import com.example.domain.ReleaseChannel
import com.example.domain.UpdateState
import com.example.ui.components.AddRepositoryDialog
import com.example.ui.components.DiscoverRepositorySheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdatesScreen
import com.example.ui.theme.GlowTheme

private object Routes {
    const val UPDATES = "updates"
    const val APPS = "apps"
    const val ACTIVITY = "activity"
    const val SETTINGS = "settings"
    const val APP_DETAIL = "app_detail/{packageName}"

    fun detail(packageName: String): String = "app_detail/${Uri.encode(packageName)}"
}

private data class BottomTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomTab(Routes.UPDATES, R.string.nav_updates, Icons.Rounded.SystemUpdate, Icons.Outlined.SystemUpdate, "tab_updates"),
    BottomTab(Routes.APPS, R.string.nav_apps, Icons.Rounded.Apps, Icons.Outlined.Apps, "tab_apps"),
    BottomTab(Routes.ACTIVITY, R.string.nav_activity, Icons.Rounded.History, Icons.Outlined.History, "tab_activity"),
    BottomTab(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings")
)

@Composable
fun GlowUpdaterRoot(
    viewModel: GlowViewModel,
    deepLinkPackage: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()
    val downloadRecords by viewModel.downloadRecords.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val isChecking by viewModel.isChecking.collectAsStateWithLifecycle()
    val isUpdatingAll by viewModel.isUpdatingAll.collectAsStateWithLifecycle()
    val isSyncingCatalog by viewModel.isSyncingCatalog.collectAsStateWithLifecycle()
    val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
    val canInstallPackages by viewModel.canInstallPackages.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val hasGitHubToken by viewModel.hasGitHubToken.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()

    if (!preferences.onboardingCompleted) {
        OnboardingScreen(
            hasNotificationPermission = hasNotificationPermission,
            onComplete = { enableAlerts -> viewModel.completeOnboarding(enableAlerts) }
        )
        return
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    var editingApp by remember { mutableStateOf<ManagedAppEntity?>(null) }
    var showDiscoverSheet by remember { mutableStateOf(false) }

    val availableUpdateCount = remember(apps) {
        apps.count { it.isInstalled && it.updateState == UpdateState.UPDATE_AVAILABLE.name }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(deepLinkPackage) {
        if (!deepLinkPackage.isNullOrBlank()) {
            navController.navigate(Routes.detail(deepLinkPackage))
            onDeepLinkConsumed()
        }
    }

    // Repository-first auto-discovery bottom sheet for adding ANY GitHub repo
    if (showDiscoverSheet) {
        DiscoverRepositorySheet(
            uiState = discoveryState,
            hasToken = hasGitHubToken,
            onInspectUrl = viewModel::inspectRepository,
            onSaveTokenAndRetry = viewModel::saveTokenAndRetryDiscovery,
            onConfirmCandidate = { candidate, pkg, name, channel, sha ->
                viewModel.confirmDiscoveredApp(candidate, pkg, name, channel, sha)
                showDiscoverSheet = false
            },
            onReset = viewModel::resetDiscovery,
            onDismiss = { showDiscoverSheet = false }
        )
    }

    // Edit existing repo entry dialog (only used from AppDetail -> Edit icon)
    if (editingApp != null) {
        val visibleApps = remember { viewModel.getVisibleLaunchableApps() }
        AddRepositoryDialog(
            visibleApps = visibleApps,
            initialName = editingApp?.displayName.orEmpty(),
            initialPackageName = editingApp?.packageName.orEmpty(),
            initialOwner = editingApp?.owner.orEmpty(),
            initialRepo = editingApp?.repo.orEmpty(),
            initialChannel = ReleaseChannel.fromId(editingApp?.channel),
            initialSha256 = editingApp?.expectedSha256.orEmpty(),
            isEditing = true,
            onDismiss = { editingApp = null },
            onSubmit = { name, pkg, owner, repo, channel, sha ->
                viewModel.addOrUpdateRepository(name, pkg, owner, repo, channel, sha)
                editingApp = null
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(thickness = 0.75.dp, color = GlowTheme.colors.border)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    val iconVector = if (selected) tab.selectedIcon else tab.unselectedIcon
                                    if (tab.route == Routes.UPDATES && availableUpdateCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = GlowTheme.colors.accent,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ) {
                                                    Text(availableUpdateCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(iconVector, contentDescription = stringResource(tab.labelRes))
                                        }
                                    } else {
                                        Icon(iconVector, contentDescription = stringResource(tab.labelRes))
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unselectedIconColor = GlowTheme.colors.textTertiary,
                                    unselectedTextColor = GlowTheme.colors.textTertiary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.UPDATES,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() }
        ) {
            composable(Routes.UPDATES) {
                UpdatesScreen(
                    apps = apps,
                    recentLogs = activityLogs,
                    downloads = activeDownloads,
                    isChecking = isChecking,
                    isUpdatingAll = isUpdatingAll,
                    lastGlobalCheckAt = preferences.lastGlobalCheckAt,
                    rateLimitResetAt = preferences.rateLimitResetAt,
                    drawableProvider = viewModel::loadAppIcon,
                    onCheckNow = viewModel::checkAllUpdates,
                    onUpdateAll = viewModel::updateAll,
                    onDownloadApp = { pkg -> viewModel.downloadAndVerify(pkg) },
                    onCancelDownload = viewModel::cancelDownload,
                    onInstallApp = viewModel::installVerifiedApk,
                    onOpenDetail = { pkg -> navController.navigate(Routes.detail(pkg)) },
                    onOpenActivity = {
                        navController.navigate(Routes.ACTIVITY) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onAddRepository = {
                        viewModel.resetDiscovery()
                        showDiscoverSheet = true
                    }
                )
            }

            composable(Routes.APPS) {
                AppsScreen(
                    apps = apps,
                    drawableProvider = viewModel::loadAppIcon,
                    onRefreshDiscovery = { viewModel.refreshPlatformState() },
                    onAddRepository = {
                        viewModel.resetDiscovery()
                        showDiscoverSheet = true
                    },
                    onOpenDetail = { pkg -> navController.navigate(Routes.detail(pkg)) }
                )
            }

            composable(Routes.ACTIVITY) {
                ActivityScreen(
                    logs = activityLogs,
                    downloads = downloadRecords,
                    storageInfo = storageInfo,
                    onClearHistory = viewModel::clearActivityHistory
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    preferences = preferences,
                    storageInfo = storageInfo,
                    hasNotificationPermission = hasNotificationPermission,
                    hasGitHubToken = hasGitHubToken,
                    canInstallPackages = canInstallPackages,
                    isSyncingCatalog = isSyncingCatalog,
                    onAutoCheckChanged = viewModel::setAutoCheckEnabled,
                    onIntervalChanged = viewModel::setCheckInterval,
                    onNotificationsChanged = viewModel::setNotificationsEnabled,
                    onWifiOnlyChanged = viewModel::setWifiOnlyDownloads,
                    onAppearanceChanged = viewModel::setAppearanceMode,
                    onDefaultChannelChanged = viewModel::setDefaultChannel,
                    onSaveGitHubToken = viewModel::saveGitHubToken,
                    onClearGitHubToken = viewModel::clearGitHubToken,
                    onSaveCatalogConfig = viewModel::saveCatalogConfig,
                    onSyncCatalogNow = viewModel::syncCatalogNow,
                    onClearApks = viewModel::clearCachedApks,
                    onOpenUnknownSources = {
                        runCatching { context.startActivity(viewModel.buildUnknownSourcesSettingsIntent()) }
                    }
                )
            }

            composable(
                route = Routes.APP_DETAIL,
                arguments = listOf(navArgument("packageName") { type = NavType.StringType })
            ) { entry ->
                val pkg = Uri.decode(entry.arguments?.getString("packageName").orEmpty())
                val app by viewModel.observeApp(pkg).collectAsStateWithLifecycle(initialValue = null)
                val releases by viewModel.observeReleases(pkg).collectAsStateWithLifecycle(initialValue = emptyList())

                AppDetailScreen(
                    app = app,
                    releases = releases,
                    downloadProgress = activeDownloads[pkg],
                    drawableProvider = viewModel::loadAppIcon,
                    canInstallPackages = canInstallPackages,
                    onBack = { navController.popBackStack() },
                    onCheckNow = viewModel::checkSingleApp,
                    onDownload = { p, tag -> viewModel.downloadAndVerify(p, tag) },
                    onCancelDownload = viewModel::cancelDownload,
                    onInstall = viewModel::installVerifiedApk,
                    onOpenUnknownSources = {
                        runCatching { context.startActivity(viewModel.buildUnknownSourcesSettingsIntent()) }
                    },
                    onChannelChange = { channel -> viewModel.setAppChannel(pkg, channel) },
                    onEnabledChange = { enabled -> viewModel.setAppEnabled(pkg, enabled) },
                    onEditRepo = { editingApp = app },
                    onRemoveApp = {
                        viewModel.removeApp(pkg)
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}
