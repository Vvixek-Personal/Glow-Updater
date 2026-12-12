package com.example.data.repository

import android.content.Context
import com.example.data.local.ActivityLogEntity
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.GlowUpdaterDatabase
import com.example.data.local.HttpCacheEntity
import com.example.data.local.ManagedAppEntity
import com.example.data.local.ReleaseRecordEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.CatalogLoadResult
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubAssetDto
import com.example.data.remote.GitHubReleaseDto
import com.example.data.remote.RemoteCatalogManager
import com.example.domain.ActivityEventType
import com.example.domain.CatalogManifest
import com.example.domain.CheckSummary
import com.example.domain.ChecksumExtractor
import com.example.domain.DownloadProgress
import com.example.domain.DownloadStatus
import com.example.domain.Formatters
import com.example.domain.InstallOutcome
import com.example.domain.ReleaseChannel
import com.example.domain.StorageInfo
import com.example.domain.UpdateState
import com.example.domain.VersionComparator
import com.example.platform.ApkDownloadManager
import com.example.platform.ApkInstaller
import com.example.platform.ApkVerifier
import com.example.platform.AppDiscoveryService
import com.example.platform.DownloadResult
import com.example.platform.NotificationHelper
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class UpdaterRepository(
    private val context: Context,
    private val database: GlowUpdaterDatabase,
    private val apiService: GitHubApiService,
    private val discoveryEngine: com.example.data.remote.GitHubDiscoveryEngine,
    private val secureTokenStore: com.example.data.preferences.SecureTokenStore,
    private val moshi: Moshi,
    private val catalogManager: RemoteCatalogManager,
    private val discoveryService: AppDiscoveryService,
    private val verifier: ApkVerifier,
    private val downloadManager: ApkDownloadManager,
    private val installer: ApkInstaller,
    private val notificationHelper: NotificationHelper,
    val preferencesRepository: UserPreferencesRepository
) {
    val hasGitHubToken: StateFlow<Boolean> = secureTokenStore.hasToken

    fun saveGitHubToken(token: String) = secureTokenStore.saveToken(token)

    fun clearGitHubToken() = secureTokenStore.clearToken()

    suspend fun discoverRepository(rawUrl: String): com.example.data.remote.RepoDiscoveryResult =
        discoveryEngine.discover(rawUrl)

    suspend fun saveDiscoveredApp(
        candidate: com.example.data.remote.DiscoveredAppCandidate,
        packageNameOverride: String? = null,
        displayNameOverride: String? = null,
        channelOverride: ReleaseChannel? = null,
        expectedSha256Override: String? = null
    ): Result<ManagedAppEntity> = withContext(Dispatchers.IO) {
        val pkg = (packageNameOverride ?: candidate.packageName).orEmpty().trim()
        val name = (displayNameOverride ?: candidate.displayName).trim().ifBlank { candidate.repo }
        val channel = channelOverride ?: candidate.channel

        if (!Formatters.isValidPackageName(pkg)) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid Android package ID (e.g., com.example.app).")
            )
        }
        val cleanSha = if (!expectedSha256Override.isNullOrBlank()) {
            ChecksumExtractor.normalizeDigest(expectedSha256Override)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Expected SHA-256 must be 64 hexadecimal characters.")
                )
        } else null

        val installed = discoveryService.queryInstalledPackage(pkg)
        val existing = appDao.getByPackage(pkg)
        val now = System.currentTimeMillis()
        val initialState = computeUpdateState(
            isInstalled = installed != null,
            installedVersionName = installed?.versionName,
            installedVersionCode = installed?.versionCode,
            latestTag = candidate.latestTag,
            latestApkUrl = candidate.latestApkUrl,
            latestIsPreRelease = candidate.latestIsPreRelease,
            channel = channel,
            lastCheckedAt = if (candidate.latestTag != null) now else null,
            lastError = null
        )

        val entity = (existing ?: ManagedAppEntity(
            packageName = pkg,
            displayName = name,
            owner = candidate.owner,
            repo = candidate.repo
        )).copy(
            displayName = name,
            owner = candidate.owner,
            repo = candidate.repo,
            description = candidate.description ?: existing?.description,
            iconUrl = candidate.iconUrl ?: existing?.iconUrl,
            channel = channel.id,
            enabled = true,
            isCustom = true,
            verifiedIdentifiers = true,
            expectedSha256 = cleanSha ?: existing?.expectedSha256,
            isInstalled = installed != null,
            installedVersionName = installed?.versionName,
            installedVersionCode = installed?.versionCode,
            installedSignerSha256 = installed?.signerSha256,
            latestTag = candidate.latestTag ?: existing?.latestTag,
            latestReleaseName = candidate.latestTag ?: existing?.latestReleaseName,
            latestReleaseNotes = candidate.latestReleaseNotes ?: existing?.latestReleaseNotes,
            latestPublishedAt = candidate.latestPublishedAt ?: existing?.latestPublishedAt,
            latestIsPreRelease = candidate.latestIsPreRelease,
            latestApkName = candidate.latestApkName ?: existing?.latestApkName,
            latestApkUrl = candidate.latestApkUrl ?: existing?.latestApkUrl,
            latestApkSizeBytes = if (candidate.latestApkSizeBytes > 0L) candidate.latestApkSizeBytes else existing?.latestApkSizeBytes ?: -1L,
            latestExpectedSha256 = candidate.latestExpectedSha256 ?: existing?.latestExpectedSha256,
            updateState = initialState.name,
            lastCheckedAt = if (candidate.latestTag != null) now else existing?.lastCheckedAt,
            lastError = null
        )

        appDao.upsert(entity)
        activityDao.insert(
            ActivityLogEntity(
                eventType = ActivityEventType.APP_DISCOVERED.id,
                packageName = pkg,
                appName = name,
                toVersion = candidate.latestTag,
                message = "Connected ${candidate.owner}/${candidate.repo} automatically."
            )
        )
        // Fetch full release history cleanly right after connecting
        checkSingleApp(pkg)
        Result.success(appDao.getByPackage(pkg) ?: entity)
    }
    private val appDao = database.managedAppDao()
    private val releaseDao = database.releaseRecordDao()
    private val downloadDao = database.downloadRecordDao()
    private val activityDao = database.activityLogDao()
    private val httpCacheDao = database.httpCacheDao()

    private val checkMutex = Mutex()
    private val releaseListType = Types.newParameterizedType(List::class.java, GitHubReleaseDto::class.java)
    private val releaseListAdapter = moshi.adapter<List<GitHubReleaseDto>>(releaseListType)

    val managedAppsFlow: Flow<List<ManagedAppEntity>> = appDao.observeAll()
    val downloadRecordsFlow: Flow<List<DownloadRecordEntity>> = downloadDao.observeAll()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = activityDao.observeAll()
    val activeDownloads: StateFlow<Map<String, DownloadProgress>> = downloadManager.downloads
    val installOutcomes = ApkInstaller.installOutcomes

    fun observeApp(packageName: String): Flow<ManagedAppEntity?> = appDao.observeByPackage(packageName)

    fun observeReleases(packageName: String): Flow<List<ReleaseRecordEntity>> =
        releaseDao.observeForPackage(packageName)

    fun loadAppIcon(packageName: String) = discoveryService.loadAppIcon(packageName)

    fun getVisibleLaunchableApps(): List<Pair<String, String>> = discoveryService.getVisibleLaunchableApps()

    fun getStorageInfo(): StorageInfo = downloadManager.getStorageInfo()

    fun canRequestPackageInstalls(): Boolean = installer.canRequestPackageInstalls()

    fun buildUnknownSourcesSettingsIntent() = installer.buildUnknownSourcesSettingsIntent()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        val manifest = catalogManager.loadBestLocalCatalog()
        mergeCatalogIntoDb(manifest)
        refreshInstalledStates()
    }

    suspend fun syncRemoteCatalog(urlOverride: String? = null, shaOverride: String? = null): CatalogLoadResult =
        withContext(Dispatchers.IO) {
            val prefs = preferencesRepository.preferencesFlow.first()
            val url = (urlOverride ?: prefs.remoteCatalogUrl).trim()
            val expectedSha = (shaOverride ?: prefs.remoteCatalogExpectedSha256).trim()
            if (url.isBlank()) {
                val local = catalogManager.loadBestLocalCatalog()
                mergeCatalogIntoDb(local)
                refreshInstalledStates()
                return@withContext CatalogLoadResult.Success(local, source = "Bundled Glow Labs catalog")
            }

            val result = catalogManager.fetchRemoteCatalog(url, expectedSha.ifBlank { null })
            when (result) {
                is CatalogLoadResult.Success -> {
                    mergeCatalogIntoDb(result.manifest)
                    refreshInstalledStates()
                    preferencesRepository.setCachedCatalogVersion(
                        version = result.manifest.catalogVersion,
                        syncedAt = System.currentTimeMillis()
                    )
                    activityDao.insert(
                        ActivityLogEntity(
                            eventType = ActivityEventType.CATALOG_SYNCED.id,
                            message = "Synced catalog v${result.manifest.catalogVersion} (${result.manifest.apps.size} apps)."
                        )
                    )
                }
                is CatalogLoadResult.Error -> {
                    activityDao.insert(
                        ActivityLogEntity(
                            eventType = ActivityEventType.CATALOG_SYNCED.id,
                            message = "Catalog sync failed: ${result.message}",
                            isError = true
                        )
                    )
                }
            }
            result
        }

    private suspend fun mergeCatalogIntoDb(manifest: CatalogManifest) {
        val existingMap = appDao.getAll().associateBy { it.packageName }
        val toUpsert = manifest.apps.map { catalogApp ->
            val prev = existingMap[catalogApp.packageName]
            if (prev != null) {
                prev.copy(
                    displayName = if (prev.isCustom) prev.displayName else catalogApp.name,
                    owner = if (prev.isCustom) prev.owner else catalogApp.owner,
                    repo = if (prev.isCustom) prev.repo else catalogApp.repo,
                    description = catalogApp.description ?: prev.description,
                    iconUrl = catalogApp.iconUrl ?: prev.iconUrl,
                    enabled = if (prev.isCustom) prev.enabled else catalogApp.enabled,
                    expectedSha256 = catalogApp.expectedSha256 ?: prev.expectedSha256,
                    verifiedIdentifiers = prev.verifiedIdentifiers || catalogApp.verifiedIdentifiers,
                    catalogVersion = manifest.catalogVersion
                )
            } else {
                ManagedAppEntity(
                    packageName = catalogApp.packageName,
                    displayName = catalogApp.name,
                    owner = catalogApp.owner,
                    repo = catalogApp.repo,
                    description = catalogApp.description,
                    iconUrl = catalogApp.iconUrl,
                    channel = catalogApp.channel.id,
                    enabled = catalogApp.enabled,
                    isCustom = false,
                    verifiedIdentifiers = catalogApp.verifiedIdentifiers,
                    expectedSha256 = catalogApp.expectedSha256,
                    catalogVersion = manifest.catalogVersion
                )
            }
        }
        if (toUpsert.isNotEmpty()) {
            appDao.upsertAll(toUpsert)
        }
    }

    suspend fun refreshInstalledStates() = withContext(Dispatchers.IO) {
        val apps = appDao.getAll()
        val updated = apps.map { app ->
            val installed = discoveryService.queryInstalledPackage(app.packageName)
            val wasInstalled = app.isInstalled
            val nowInstalled = installed != null

            if (!wasInstalled && nowInstalled) {
                activityDao.insert(
                    ActivityLogEntity(
                        eventType = ActivityEventType.APP_DISCOVERED.id,
                        packageName = app.packageName,
                        appName = installed?.appLabel ?: app.displayName,
                        toVersion = installed?.versionName,
                        message = "Discovered installed app (${installed?.versionName ?: "unknown version"})."
                    )
                )
            }

            val recomputedState = computeUpdateState(
                isInstalled = nowInstalled,
                installedVersionName = installed?.versionName,
                installedVersionCode = installed?.versionCode,
                latestTag = app.latestTag,
                latestApkUrl = app.latestApkUrl,
                latestIsPreRelease = app.latestIsPreRelease,
                channel = ReleaseChannel.fromId(app.channel),
                lastCheckedAt = app.lastCheckedAt,
                lastError = app.lastError
            )

            app.copy(
                displayName = if (!app.isCustom && installed != null && installed.appLabel.isNotBlank()) {
                    installed.appLabel
                } else {
                    app.displayName
                },
                isInstalled = nowInstalled,
                installedVersionName = installed?.versionName,
                installedVersionCode = installed?.versionCode,
                installedSignerSha256 = installed?.signerSha256,
                updateState = recomputedState.name
            )
        }
        if (updated.isNotEmpty()) {
            appDao.upsertAll(updated)
        }
    }

    suspend fun checkAllForUpdates(isBackground: Boolean = false): CheckSummary = checkMutex.withLock {
        withContext(Dispatchers.IO) {
            refreshInstalledStates()
            val prefs = preferencesRepository.preferencesFlow.first()
            val apps = appDao.getAll().filter { it.enabled && it.isInstalled }
            if (apps.isEmpty()) {
                val now = System.currentTimeMillis()
                preferencesRepository.setLastGlobalCheckAt(now)
                return@withContext CheckSummary(
                    checkedCount = 0,
                    updatesFound = 0,
                    message = "No supported installed apps detected yet."
                )
            }

            var checked = 0
            var updatesFound = 0
            var failed = 0
            var rateLimited = false
            var resetAt: Long? = null
            val newlyAvailable = mutableListOf<ManagedAppEntity>()

            for (app in apps) {
                val outcome = checkSingleAppInternal(app, prefs.defaultChannel)
                if (outcome.rateLimited) {
                    rateLimited = true
                    resetAt = outcome.resetEpochSeconds
                    break
                }
                if (outcome.error != null) {
                    failed++
                } else {
                    checked++
                    if (outcome.updatedEntity?.updateState == UpdateState.UPDATE_AVAILABLE.name) {
                        updatesFound++
                        val tag = outcome.updatedEntity.latestTag
                        if (tag != null && tag != outcome.updatedEntity.lastNotifiedTag) {
                            newlyAvailable += outcome.updatedEntity
                        }
                    }
                }
            }

            val now = System.currentTimeMillis()
            preferencesRepository.setLastGlobalCheckAt(now)
            preferencesRepository.setRateLimitResetAt(if (rateLimited) resetAt else null)

            if (prefs.notificationsEnabled && newlyAvailable.isNotEmpty()) {
                if (newlyAvailable.size == 1) {
                    val single = newlyAvailable.first()
                    notificationHelper.notifySingleUpdate(
                        packageName = single.packageName,
                        appName = single.displayName,
                        versionTag = single.latestTag.orEmpty()
                    )
                } else {
                    notificationHelper.notifyMultipleUpdates(newlyAvailable.size)
                }
                newlyAvailable.forEach { entry ->
                    entry.latestTag?.let { appDao.markNotified(entry.packageName, it) }
                }
            }

            if (!isBackground || updatesFound > 0 || failed > 0 || rateLimited) {
                val summaryMsg = when {
                    rateLimited -> "GitHub API rate limit reached after checking $checked app(s)."
                    failed > 0 -> "Checked $checked app(s), $updatesFound update(s) found, $failed failed."
                    updatesFound > 0 -> "Checked $checked app(s): $updatesFound update(s) available."
                    else -> "Checked $checked app(s): all up to date."
                }
                activityDao.insert(
                    ActivityLogEntity(
                        eventType = ActivityEventType.CHECK_COMPLETED.id,
                        message = summaryMsg,
                        isError = rateLimited || (failed > 0 && checked == 0)
                    )
                )
            }

            CheckSummary(
                checkedCount = checked,
                updatesFound = updatesFound,
                failedCount = failed,
                rateLimited = rateLimited,
                rateLimitResetAt = resetAt
            )
        }
    }

    suspend fun checkSingleApp(packageName: String): Result<ManagedAppEntity> = withContext(Dispatchers.IO) {
        refreshInstalledStates()
        val app = appDao.getByPackage(packageName)
            ?: return@withContext Result.failure(IllegalArgumentException("App not found."))
        val prefs = preferencesRepository.preferencesFlow.first()
        val outcome = checkSingleAppInternal(app, prefs.defaultChannel)
        if (outcome.rateLimited) {
            return@withContext Result.failure(
                IllegalStateException("GitHub API rate limit reached. Please retry later.")
            )
        }
        val entity = outcome.updatedEntity
            ?: return@withContext Result.failure(IllegalStateException(outcome.error ?: "Check failed."))
        if (outcome.error != null) {
            Result.failure(IllegalStateException(outcome.error))
        } else {
            Result.success(entity)
        }
    }

    private data class SingleCheckOutcome(
        val updatedEntity: ManagedAppEntity?,
        val error: String? = null,
        val rateLimited: Boolean = false,
        val resetEpochSeconds: Long? = null
    )

    private suspend fun checkSingleAppInternal(
        app: ManagedAppEntity,
        globalDefaultChannel: ReleaseChannel
    ): SingleCheckOutcome {
        val channel = ReleaseChannel.fromId(app.channel.ifBlank { globalDefaultChannel.id })
        val url = "https://api.github.com/repos/${app.owner}/${app.repo}/releases?per_page=15"
        val cache = httpCacheDao.get(url)
        val now = System.currentTimeMillis()

        val response = try {
            apiService.getReleases(
                owner = app.owner,
                repo = app.repo,
                perPage = 15,
                ifNoneMatch = cache?.etag
            )
        } catch (ex: Exception) {
            val message = ex.message?.takeIf { it.isNotBlank() } ?: "Network error while contacting GitHub."
            val failedEntity = app.copy(
                lastCheckedAt = now,
                lastError = message,
                updateState = if (app.isInstalled) UpdateState.ERROR.name else UpdateState.NOT_INSTALLED.name
            )
            appDao.upsert(failedEntity)
            return SingleCheckOutcome(failedEntity, error = message)
        }

        val remaining = response.headers()["X-RateLimit-Remaining"]?.toIntOrNull()
        val resetEpoch = response.headers()["X-RateLimit-Reset"]?.toLongOrNull()

        if ((response.code() == 403 || response.code() == 429) && remaining == 0) {
            val msg = "GitHub rate limit reached."
            val failedEntity = app.copy(
                lastCheckedAt = now,
                lastError = msg
            )
            appDao.upsert(failedEntity)
            return SingleCheckOutcome(
                failedEntity,
                error = msg,
                rateLimited = true,
                resetEpochSeconds = resetEpoch
            )
        }

        val releases: List<GitHubReleaseDto> = when {
            response.code() == 304 && !cache?.bodyJson.isNullOrBlank() -> {
                runCatching { releaseListAdapter.fromJson(cache!!.bodyJson!!) }.getOrNull().orEmpty()
            }
            response.isSuccessful -> {
                val body = response.body().orEmpty()
                val etag = response.headers()["ETag"]
                val encoded = runCatching { releaseListAdapter.toJson(body) }.getOrNull()
                httpCacheDao.upsert(HttpCacheEntity(url = url, etag = etag, bodyJson = encoded, updatedAt = now))
                body
            }
            response.code() == 404 -> {
                val msg = "Repository ${app.owner}/${app.repo} not found or has no public releases."
                val failedEntity = app.copy(
                    lastCheckedAt = now,
                    lastError = msg,
                    updateState = if (app.isInstalled) UpdateState.ERROR.name else UpdateState.NOT_INSTALLED.name
                )
                appDao.upsert(failedEntity)
                return SingleCheckOutcome(failedEntity, error = msg)
            }
            else -> {
                val msg = "GitHub returned HTTP ${response.code()}."
                val failedEntity = app.copy(
                    lastCheckedAt = now,
                    lastError = msg,
                    updateState = if (app.isInstalled) UpdateState.ERROR.name else UpdateState.NOT_INSTALLED.name
                )
                appDao.upsert(failedEntity)
                return SingleCheckOutcome(failedEntity, error = msg)
            }
        }

        val nonDraft = releases.filter { !it.draft }
        val filtered = if (channel == ReleaseChannel.BETA) {
            nonDraft
        } else {
            nonDraft.filter { !it.prerelease }
        }

        val records = filtered.map { dto ->
            val apkAsset = pickBestApkAsset(dto.assets)
            val checksumAsset = dto.assets.firstOrNull { asset ->
                asset.name.endsWith(".sha256", ignoreCase = true) ||
                    asset.name.endsWith(".sha256sum", ignoreCase = true)
            }
            val bodySha = ChecksumExtractor.extractFromReleaseBody(dto.body, apkAsset?.name)
            ReleaseRecordEntity(
                packageName = app.packageName,
                tagName = dto.tagName,
                releaseName = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                body = dto.body?.trim().orEmpty(),
                publishedAt = dto.publishedAt.orEmpty(),
                isPreRelease = dto.prerelease,
                apkName = apkAsset?.name,
                apkDownloadUrl = apkAsset?.browserDownloadUrl,
                apkSizeBytes = apkAsset?.size ?: -1L,
                checksumUrl = checksumAsset?.browserDownloadUrl,
                expectedSha256 = bodySha,
                htmlUrl = dto.htmlUrl,
                fetchedAt = now
            )
        }

        releaseDao.deleteForPackage(app.packageName)
        if (records.isNotEmpty()) {
            releaseDao.upsertAll(records)
        }

        val latest = records.firstOrNull()
        val state = computeUpdateState(
            isInstalled = app.isInstalled,
            installedVersionName = app.installedVersionName,
            installedVersionCode = app.installedVersionCode,
            latestTag = latest?.tagName,
            latestApkUrl = latest?.apkDownloadUrl,
            latestIsPreRelease = latest?.isPreRelease ?: false,
            channel = channel,
            lastCheckedAt = now,
            lastError = null
        )

        val updated = app.copy(
            latestTag = latest?.tagName,
            latestReleaseName = latest?.releaseName,
            latestReleaseNotes = latest?.body,
            latestPublishedAt = latest?.publishedAt,
            latestIsPreRelease = latest?.isPreRelease ?: false,
            latestApkName = latest?.apkName,
            latestApkUrl = latest?.apkDownloadUrl,
            latestApkSizeBytes = latest?.apkSizeBytes ?: -1L,
            latestChecksumUrl = latest?.checksumUrl,
            latestExpectedSha256 = latest?.expectedSha256,
            latestHtmlUrl = latest?.htmlUrl,
            updateState = state.name,
            lastCheckedAt = now,
            lastError = null
        )
        appDao.upsert(updated)

        if (state == UpdateState.UPDATE_AVAILABLE && app.latestTag != updated.latestTag) {
            activityDao.insert(
                ActivityLogEntity(
                    eventType = ActivityEventType.UPDATE_FOUND.id,
                    packageName = app.packageName,
                    appName = app.displayName,
                    fromVersion = app.installedVersionName,
                    toVersion = updated.latestTag,
                    message = "New release ${updated.latestTag} discovered on GitHub."
                )
            )
        }

        return SingleCheckOutcome(updatedEntity = updated)
    }

    private fun pickBestApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null
        return apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }
            ?: apks.firstOrNull { it.name.contains("release", ignoreCase = true) && !it.name.contains("unsigned", ignoreCase = true) }
            ?: apks.firstOrNull { it.name.contains("arm64", ignoreCase = true) }
            ?: apks.first()
    }

    private fun computeUpdateState(
        isInstalled: Boolean,
        installedVersionName: String?,
        installedVersionCode: Long?,
        latestTag: String?,
        latestApkUrl: String?,
        latestIsPreRelease: Boolean,
        channel: ReleaseChannel,
        lastCheckedAt: Long?,
        lastError: String?
    ): UpdateState {
        if (!isInstalled) return UpdateState.NOT_INSTALLED
        if (!lastError.isNullOrBlank() && latestTag == null) return UpdateState.ERROR
        if (lastCheckedAt == null || latestTag.isNullOrBlank()) return UpdateState.UNKNOWN
        if (latestApkUrl.isNullOrBlank()) return UpdateState.NO_APK_ASSET

        val isNewer = VersionComparator.isUpdateAvailable(
            installedVersionName = installedVersionName,
            installedVersionCode = installedVersionCode,
            remoteTag = latestTag,
            allowPreRelease = channel == ReleaseChannel.BETA,
            remoteIsPreRelease = latestIsPreRelease
        )
        return if (isNewer) UpdateState.UPDATE_AVAILABLE else UpdateState.UP_TO_DATE
    }

    suspend fun addOrUpdateRepository(
        displayName: String,
        packageName: String,
        owner: String,
        repo: String,
        channel: ReleaseChannel,
        expectedSha256: String?
    ): Result<ManagedAppEntity> = withContext(Dispatchers.IO) {
        val pkg = packageName.trim()
        val own = owner.trim()
        val rep = repo.trim()
        val name = displayName.trim().ifBlank { rep }

        if (!Formatters.isValidPackageName(pkg)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid Android package ID (e.g., com.example.app)."))
        }
        if (!Formatters.isValidGitHubSegment(own) || !Formatters.isValidGitHubSegment(rep)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid GitHub owner and repository name."))
        }
        val cleanSha = if (!expectedSha256.isNullOrBlank()) {
            ChecksumExtractor.normalizeDigest(expectedSha256)
                ?: return@withContext Result.failure(IllegalArgumentException("Expected SHA-256 must be 64 hexadecimal characters."))
        } else null

        val installed = discoveryService.queryInstalledPackage(pkg)
        val existing = appDao.getByPackage(pkg)
        val entity = (existing ?: ManagedAppEntity(
            packageName = pkg,
            displayName = name,
            owner = own,
            repo = rep
        )).copy(
            displayName = name,
            owner = own,
            repo = rep,
            channel = channel.id,
            enabled = true,
            isCustom = true,
            verifiedIdentifiers = true,
            expectedSha256 = cleanSha,
            isInstalled = installed != null,
            installedVersionName = installed?.versionName,
            installedVersionCode = installed?.versionCode,
            installedSignerSha256 = installed?.signerSha256
        )
        appDao.upsert(entity)
        activityDao.insert(
            ActivityLogEntity(
                eventType = ActivityEventType.APP_DISCOVERED.id,
                packageName = pkg,
                appName = name,
                message = "Added repository $own/$rep for $pkg."
            )
        )
        checkSingleApp(pkg)
        Result.success(appDao.getByPackage(pkg) ?: entity)
    }

    suspend fun removeApp(packageName: String) = withContext(Dispatchers.IO) {
        val app = appDao.getByPackage(packageName)
        releaseDao.deleteForPackage(packageName)
        appDao.deleteByPackage(packageName)
        activityDao.insert(
            ActivityLogEntity(
                eventType = ActivityEventType.APP_REMOVED.id,
                packageName = packageName,
                appName = app?.displayName ?: packageName,
                message = "Stopped tracking ${app?.displayName ?: packageName}."
            )
        )
    }

    suspend fun setAppChannel(packageName: String, channel: ReleaseChannel) = withContext(Dispatchers.IO) {
        val app = appDao.getByPackage(packageName) ?: return@withContext
        appDao.upsert(app.copy(channel = channel.id))
        checkSingleApp(packageName)
    }

    suspend fun setAppEnabled(packageName: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val app = appDao.getByPackage(packageName) ?: return@withContext
        appDao.upsert(app.copy(enabled = enabled))
    }

    suspend fun downloadAndVerifyRelease(
        packageName: String,
        targetTag: String? = null
    ): DownloadProgress = withContext(Dispatchers.IO) {
        val app = appDao.getByPackage(packageName)
            ?: return@withContext DownloadProgress(
                packageName = packageName,
                appName = packageName,
                versionTag = targetTag.orEmpty(),
                status = DownloadStatus.FAILED,
                errorMessage = "Application not found."
            )

        val release = if (!targetTag.isNullOrBlank()) {
            releaseDao.getForPackage(packageName).firstOrNull { it.tagName == targetTag }
        } else null

        val versionTag = release?.tagName ?: app.latestTag
        val apkUrl = release?.apkDownloadUrl ?: app.latestApkUrl
        val apkName = release?.apkName ?: app.latestApkName ?: "${app.repo}-${versionTag.orEmpty()}.apk"
        val apkSize = release?.apkSizeBytes ?: app.latestApkSizeBytes
        val checksumUrl = release?.checksumUrl ?: app.latestChecksumUrl
        var expectedSha = release?.expectedSha256 ?: app.latestExpectedSha256

        if (versionTag.isNullOrBlank() || apkUrl.isNullOrBlank()) {
            val msg = "No downloadable APK asset was found for this release."
            downloadManager.updateState(packageName) {
                DownloadProgress(
                    packageName = packageName,
                    appName = app.displayName,
                    versionTag = versionTag.orEmpty(),
                    status = DownloadStatus.FAILED,
                    errorMessage = msg
                )
            }
            return@withContext downloadManager.downloads.value[packageName]!!
        }

        activityDao.insert(
            ActivityLogEntity(
                eventType = ActivityEventType.DOWNLOAD_STARTED.id,
                packageName = packageName,
                appName = app.displayName,
                fromVersion = app.installedVersionName,
                toVersion = versionTag,
                message = "Started downloading $apkName."
            )
        )

        val prefs = preferencesRepository.preferencesFlow.first()
        val downloadResult = downloadManager.downloadApk(
            packageName = packageName,
            appName = app.displayName,
            versionTag = versionTag,
            downloadUrl = apkUrl,
            expectedSizeBytes = apkSize,
            wifiOnly = prefs.wifiOnlyDownloads
        )

        when (downloadResult) {
            is DownloadResult.Cancelled -> {
                activityDao.insert(
                    ActivityLogEntity(
                        eventType = ActivityEventType.INSTALL_CANCELLED.id,
                        packageName = packageName,
                        appName = app.displayName,
                        toVersion = versionTag,
                        message = "Download cancelled by user."
                    )
                )
                return@withContext downloadManager.downloads.value[packageName]!!
            }

            is DownloadResult.Failure -> {
                downloadDao.insert(
                    DownloadRecordEntity(
                        packageName = packageName,
                        appName = app.displayName,
                        versionTag = versionTag,
                        apkName = apkName,
                        filePath = "",
                        fileSizeBytes = 0L,
                        computedSha256 = null,
                        verificationStatus = "NOT_RUN",
                        status = DownloadStatus.FAILED.name,
                        errorMessage = downloadResult.message
                    )
                )
                activityDao.insert(
                    ActivityLogEntity(
                        eventType = ActivityEventType.DOWNLOAD_FAILED.id,
                        packageName = packageName,
                        appName = app.displayName,
                        toVersion = versionTag,
                        message = downloadResult.message,
                        isError = true
                    )
                )
                return@withContext downloadManager.downloads.value[packageName]!!
            }

            is DownloadResult.Success -> {
                downloadManager.updateState(packageName) {
                    DownloadProgress(
                        packageName = packageName,
                        appName = app.displayName,
                        versionTag = versionTag,
                        status = DownloadStatus.VERIFYING,
                        downloadedBytes = downloadResult.bytesDownloaded,
                        totalBytes = downloadResult.bytesDownloaded,
                        filePath = downloadResult.file.absolutePath
                    )
                }

                // Optionally fetch sidecar `.sha256` file if release notes didn't list a checksum
                if (expectedSha == null && !checksumUrl.isNullOrBlank() && Formatters.isTrustedHttpsUrl(checksumUrl)) {
                    expectedSha = runCatching {
                        val resp = apiService.downloadRaw(checksumUrl)
                        if (resp.isSuccessful) {
                            val text = resp.body()?.string()
                            ChecksumExtractor.extractFromSha256File(text, apkName)
                        } else null
                    }.getOrNull()
                }

                val verification = verifier.verifyApk(
                    apkFile = downloadResult.file,
                    expectedPackageName = packageName,
                    publishedSha256 = expectedSha,
                    catalogExpectedSha256 = app.expectedSha256
                )

                val finalStatus = if (verification.isInstallable) {
                    DownloadStatus.READY_TO_INSTALL
                } else {
                    DownloadStatus.FAILED
                }

                downloadDao.insert(
                    DownloadRecordEntity(
                        packageName = packageName,
                        appName = app.displayName,
                        versionTag = versionTag,
                        apkName = apkName,
                        filePath = downloadResult.file.absolutePath,
                        fileSizeBytes = downloadResult.bytesDownloaded,
                        computedSha256 = verification.computedSha256,
                        verificationStatus = verification.status.name,
                        status = finalStatus.name,
                        errorMessage = if (verification.isInstallable) null else verification.message
                    )
                )

                activityDao.insert(
                    ActivityLogEntity(
                        eventType = if (verification.isInstallable) {
                            ActivityEventType.VERIFICATION_PASSED.id
                        } else {
                            ActivityEventType.VERIFICATION_FAILED.id
                        },
                        packageName = packageName,
                        appName = app.displayName,
                        fromVersion = app.installedVersionName,
                        toVersion = versionTag,
                        message = verification.message,
                        isError = !verification.isInstallable
                    )
                )

                if (verification.isInstallable) {
                    if (prefs.notificationsEnabled) {
                        notificationHelper.notifyDownloadCompleted(packageName, app.displayName, versionTag)
                    }
                } else {
                    // Reject untrusted or corrupted APK immediately from local cache
                    downloadManager.deleteFile(downloadResult.file.absolutePath)
                }

                val progress = DownloadProgress(
                    packageName = packageName,
                    appName = app.displayName,
                    versionTag = versionTag,
                    status = finalStatus,
                    downloadedBytes = downloadResult.bytesDownloaded,
                    totalBytes = downloadResult.bytesDownloaded,
                    filePath = if (verification.isInstallable) downloadResult.file.absolutePath else null,
                    verification = verification,
                    errorMessage = if (verification.isInstallable) null else verification.message
                )
                downloadManager.updateState(packageName) { progress }
                return@withContext progress
            }
        }
    }

    fun cancelDownload(packageName: String) {
        downloadManager.cancelDownload(packageName)
    }

    suspend fun installVerifiedApk(packageName: String): InstallOutcome = withContext(Dispatchers.IO) {
        val current = downloadManager.downloads.value[packageName]
        val filePath = current?.filePath
        val verification = current?.verification

        if (filePath.isNullOrBlank() || verification == null || !verification.isInstallable) {
            return@withContext InstallOutcome.Failure(
                packageName,
                "Please download and verify a valid APK before installing."
            )
        }

        val apkFile = File(filePath)
        val app = appDao.getByPackage(packageName)
        downloadManager.updateState(packageName) {
            it?.copy(status = DownloadStatus.INSTALLING)
        }
        activityDao.insert(
            ActivityLogEntity(
                eventType = ActivityEventType.INSTALL_STARTED.id,
                packageName = packageName,
                appName = app?.displayName ?: packageName,
                fromVersion = app?.installedVersionName,
                toVersion = current.versionTag,
                message = "Launched Android PackageInstaller confirmation."
            )
        )

        val outcome = installer.startInstallSession(
            apkFile = apkFile,
            expectedPackageName = packageName,
            targetVersionName = verification.apkVersionName ?: current.versionTag
        )
        if (outcome is InstallOutcome.Failure) {
            downloadManager.updateState(packageName) {
                it?.copy(status = DownloadStatus.READY_TO_INSTALL, errorMessage = outcome.reason)
            }
        }
        outcome
    }

    suspend fun updateAllAvailable(packages: List<String>): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var readyCount = 0
        var failCount = 0
        packages.forEach { pkg ->
            downloadManager.updateState(pkg) { existing ->
                val app = existing ?: DownloadProgress(
                    packageName = pkg,
                    appName = pkg,
                    versionTag = "",
                    status = DownloadStatus.QUEUED
                )
                if (app.status == DownloadStatus.READY_TO_INSTALL) app else app.copy(status = DownloadStatus.QUEUED)
            }
        }
        packages.forEach { pkg ->
            val current = downloadManager.downloads.value[pkg]
            if (current?.status == DownloadStatus.READY_TO_INSTALL) {
                readyCount++
            } else {
                val res = downloadAndVerifyRelease(pkg)
                if (res.status == DownloadStatus.READY_TO_INSTALL) readyCount++ else failCount++
            }
        }
        readyCount to failCount
    }

    fun clearDownloadState(packageName: String) {
        downloadManager.updateState(packageName) { null }
    }

    fun clearAllCachedApks(): Long = downloadManager.clearAllDownloads()

    suspend fun clearActivityHistory() = withContext(Dispatchers.IO) {
        activityDao.clearAll()
        downloadDao.clearAll()
    }
}
