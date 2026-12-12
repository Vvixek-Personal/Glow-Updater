package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.GlowUpdaterApp
import com.example.data.local.ActivityLogEntity
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.ManagedAppEntity
import com.example.data.local.ReleaseRecordEntity
import com.example.data.preferences.UserPreferences
import com.example.data.remote.CatalogLoadResult
import com.example.domain.AppearanceMode
import com.example.domain.CheckInterval
import com.example.domain.DownloadProgress
import com.example.domain.Formatters
import com.example.domain.InstallOutcome
import com.example.domain.ReleaseChannel
import com.example.domain.StorageInfo
import com.example.worker.UpdateCheckWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GlowViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GlowUpdaterApp
    private val repository = app.container.updaterRepository
    private val prefsRepo = repository.preferencesRepository
    private val notificationHelper = app.container.notificationHelper

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    val apps: StateFlow<List<ManagedAppEntity>> = repository.managedAppsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val downloadRecords: StateFlow<List<DownloadRecordEntity>> = repository.downloadRecordsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repository.activityLogsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeDownloads: StateFlow<Map<String, DownloadProgress>> = repository.activeDownloads

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private val _isUpdatingAll = MutableStateFlow(false)
    val isUpdatingAll: StateFlow<Boolean> = _isUpdatingAll.asStateFlow()

    private val _isSyncingCatalog = MutableStateFlow(false)
    val isSyncingCatalog: StateFlow<Boolean> = _isSyncingCatalog.asStateFlow()

    private val _storageInfo = MutableStateFlow(repository.getStorageInfo())
    val storageInfo: StateFlow<StorageInfo> = _storageInfo.asStateFlow()

    private val _canInstallPackages = MutableStateFlow(repository.canRequestPackageInstalls())
    val canInstallPackages: StateFlow<Boolean> = _canInstallPackages.asStateFlow()

    private val _hasNotificationPermission = MutableStateFlow(notificationHelper.hasNotificationPermission())
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    val hasGitHubToken: StateFlow<Boolean> = repository.hasGitHubToken

    private val _discoveryState = MutableStateFlow<com.example.ui.components.RepoDiscoveryUiState>(
        com.example.ui.components.RepoDiscoveryUiState.Idle
    )
    val discoveryState: StateFlow<com.example.ui.components.RepoDiscoveryUiState> = _discoveryState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.installOutcomes.collect { outcome ->
                when (outcome) {
                    is InstallOutcome.Success -> {
                        repository.clearDownloadState(outcome.packageName)
                        _messages.tryEmit("Updated successfully.")
                    }
                    is InstallOutcome.Cancelled -> {
                        _messages.tryEmit("Installation cancelled.")
                    }
                    is InstallOutcome.Failure -> {
                        _messages.tryEmit(outcome.reason)
                    }
                    is InstallOutcome.PendingUserAction -> Unit
                }
                refreshPlatformState()
            }
        }
    }

    fun observeApp(packageName: String): Flow<ManagedAppEntity?> = repository.observeApp(packageName)

    fun observeReleases(packageName: String): Flow<List<ReleaseRecordEntity>> =
        repository.observeReleases(packageName)

    fun loadAppIcon(packageName: String): Drawable? = repository.loadAppIcon(packageName)

    fun getVisibleLaunchableApps(): List<Pair<String, String>> = repository.getVisibleLaunchableApps()

    fun buildUnknownSourcesSettingsIntent(): Intent = repository.buildUnknownSourcesSettingsIntent()

    fun refreshPlatformState() {
        _canInstallPackages.value = repository.canRequestPackageInstalls()
        _hasNotificationPermission.value = notificationHelper.hasNotificationPermission()
        _storageInfo.value = repository.getStorageInfo()
        viewModelScope.launch {
            repository.refreshInstalledStates()
        }
    }

    fun completeOnboarding(enableNotifications: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotificationsEnabled(enableNotifications)
            prefsRepo.setOnboardingCompleted(true)
            _hasNotificationPermission.value = notificationHelper.hasNotificationPermission()
            repository.refreshInstalledStates()
        }
    }

    fun checkAllUpdates() {
        if (_isChecking.value) return
        viewModelScope.launch {
            _isChecking.value = true
            try {
                val summary = repository.checkAllForUpdates(isBackground = false)
                val msg = when {
                    summary.rateLimited -> "GitHub API rate limit reached. Showing cached results."
                    summary.checkedCount == 0 && summary.failedCount == 0 ->
                        summary.message ?: "No supported installed apps found yet."
                    summary.failedCount > 0 ->
                        "Checked ${summary.checkedCount} app(s), ${summary.updatesFound} update(s), ${summary.failedCount} failed."
                    summary.updatesFound > 0 ->
                        "${summary.updatesFound} update(s) available."
                    else -> "All monitored apps are up to date."
                }
                _messages.tryEmit(msg)
            } finally {
                _isChecking.value = false
            }
        }
    }

    fun checkSingleApp(packageName: String) {
        viewModelScope.launch {
            _isChecking.value = true
            try {
                repository.checkSingleApp(packageName)
                    .onSuccess { _messages.tryEmit("Checked ${it.displayName}.") }
                    .onFailure { _messages.tryEmit(it.message ?: "Check failed.") }
            } finally {
                _isChecking.value = false
            }
        }
    }

    fun downloadAndVerify(packageName: String, tag: String? = null) {
        viewModelScope.launch {
            val result = repository.downloadAndVerifyRelease(packageName, tag)
            _storageInfo.value = repository.getStorageInfo()
            if (result.errorMessage != null) {
                _messages.tryEmit(result.errorMessage)
            }
        }
    }

    fun cancelDownload(packageName: String) {
        repository.cancelDownload(packageName)
    }

    fun installVerifiedApk(packageName: String) {
        viewModelScope.launch {
            if (!repository.canRequestPackageInstalls()) {
                _messages.tryEmit("Enable 'Install unknown apps' for Glow Updater first.")
                return@launch
            }
            val outcome = repository.installVerifiedApk(packageName)
            if (outcome is InstallOutcome.Failure) {
                _messages.tryEmit(outcome.reason)
            }
        }
    }

    fun updateAll(packages: List<String>) {
        if (_isUpdatingAll.value || packages.isEmpty()) return
        viewModelScope.launch {
            _isUpdatingAll.value = true
            try {
                val (ready, failed) = repository.updateAllAvailable(packages)
                _storageInfo.value = repository.getStorageInfo()
                _messages.tryEmit(
                    if (failed == 0) "$ready APK(s) downloaded & verified. Tap Install Now on each card."
                    else "$ready ready, $failed failed. Check individual cards."
                )
            } finally {
                _isUpdatingAll.value = false
            }
        }
    }

    fun addOrUpdateRepository(
        name: String,
        packageName: String,
        owner: String,
        repo: String,
        channel: ReleaseChannel,
        expectedSha256: String?
    ) {
        viewModelScope.launch {
            repository.addOrUpdateRepository(name, packageName, owner, repo, channel, expectedSha256)
                .onSuccess { _messages.tryEmit("Saved ${it.displayName} (${it.owner}/${it.repo}).") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not save repository.") }
        }
    }

    fun removeApp(packageName: String) {
        viewModelScope.launch {
            repository.removeApp(packageName)
            _messages.tryEmit("Stopped tracking app.")
        }
    }

    fun setAppChannel(packageName: String, channel: ReleaseChannel) {
        viewModelScope.launch { repository.setAppChannel(packageName, channel) }
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch { repository.setAppEnabled(packageName, enabled) }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoCheckEnabled(enabled)
            UpdateCheckWorker.schedule(app, enabled, preferences.value.checkInterval)
        }
    }

    fun setCheckInterval(interval: CheckInterval) {
        viewModelScope.launch {
            prefsRepo.setCheckInterval(interval)
            UpdateCheckWorker.schedule(app, preferences.value.autoCheckEnabled, interval)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotificationsEnabled(enabled)
            _hasNotificationPermission.value = notificationHelper.hasNotificationPermission()
        }
    }

    fun setWifiOnlyDownloads(wifiOnly: Boolean) {
        viewModelScope.launch { prefsRepo.setWifiOnlyDownloads(wifiOnly) }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch { prefsRepo.setAppearanceMode(mode) }
    }

    fun setDefaultChannel(channel: ReleaseChannel) {
        viewModelScope.launch { prefsRepo.setDefaultChannel(channel) }
    }

    fun saveCatalogConfig(url: String, expectedSha: String) {
        viewModelScope.launch {
            prefsRepo.setRemoteCatalogConfig(url, expectedSha)
            _messages.tryEmit("Catalog endpoint saved.")
        }
    }

    fun syncCatalogNow() {
        if (_isSyncingCatalog.value) return
        viewModelScope.launch {
            _isSyncingCatalog.value = true
            try {
                when (val res = repository.syncRemoteCatalog()) {
                    is CatalogLoadResult.Success ->
                        _messages.tryEmit("Catalog v${res.manifest.catalogVersion} loaded (${res.manifest.apps.size} apps).")
                    is CatalogLoadResult.Error ->
                        _messages.tryEmit(res.message)
                }
            } finally {
                _isSyncingCatalog.value = false
            }
        }
    }

    fun clearCachedApks() {
        viewModelScope.launch {
            val freed = repository.clearAllCachedApks()
            _storageInfo.value = repository.getStorageInfo()
            _messages.tryEmit("Cleared ${Formatters.formatBytes(freed)} of cached APKs.")
        }
    }

    fun clearActivityHistory() {
        viewModelScope.launch {
            repository.clearActivityHistory()
            _messages.tryEmit("Activity history cleared.")
        }
    }

    fun inspectRepository(rawUrl: String) {
        viewModelScope.launch {
            _discoveryState.value = com.example.ui.components.RepoDiscoveryUiState.Inspecting(rawUrl)
            when (val result = repository.discoverRepository(rawUrl)) {
                is com.example.data.remote.RepoDiscoveryResult.Discovered -> {
                    _discoveryState.value = com.example.ui.components.RepoDiscoveryUiState.Discovered(result.candidate)
                }
                is com.example.data.remote.RepoDiscoveryResult.RequiresAuth -> {
                    _discoveryState.value = com.example.ui.components.RepoDiscoveryUiState.RequiresAuth(
                        owner = result.owner,
                        repo = result.repo,
                        reason = result.reason
                    )
                }
                is com.example.data.remote.RepoDiscoveryResult.Error -> {
                    _discoveryState.value = com.example.ui.components.RepoDiscoveryUiState.Error(result.message)
                }
            }
        }
    }

    fun saveTokenAndRetryDiscovery(token: String, rawUrl: String) {
        repository.saveGitHubToken(token)
        inspectRepository(rawUrl)
    }

    fun confirmDiscoveredApp(
        candidate: com.example.data.remote.DiscoveredAppCandidate,
        packageNameOverride: String,
        displayNameOverride: String,
        channelOverride: ReleaseChannel,
        expectedSha256: String?
    ) {
        viewModelScope.launch {
            repository.saveDiscoveredApp(
                candidate = candidate,
                packageNameOverride = packageNameOverride,
                displayNameOverride = displayNameOverride,
                channelOverride = channelOverride,
                expectedSha256Override = expectedSha256
            )
                .onSuccess {
                    _discoveryState.value = com.example.ui.components.RepoDiscoveryUiState.Idle
                    _messages.tryEmit("Connected ${it.displayName} (${it.owner}/${it.repo}).")
                }
                .onFailure {
                    _messages.tryEmit(it.message ?: "Could not add repository.")
                }
        }
    }

    fun resetDiscovery() {
        _discoveryState.value = com.example.ui.components.RepoDiscoveryUiState.Idle
    }

    fun saveGitHubToken(token: String) {
        repository.saveGitHubToken(token)
        _messages.tryEmit("GitHub token saved securely via Android Keystore.")
    }

    fun clearGitHubToken() {
        repository.clearGitHubToken()
        _messages.tryEmit("GitHub token removed.")
    }
}
