package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppearanceMode
import com.example.domain.CheckInterval
import com.example.domain.ReleaseChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.glowPreferences: DataStore<Preferences> by preferencesDataStore(name = "glow_updater_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val autoCheckEnabled: Boolean = true,
    val checkInterval: CheckInterval = CheckInterval.DAILY,
    val notificationsEnabled: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val appearanceMode: AppearanceMode = AppearanceMode.DARK,
    val defaultChannel: ReleaseChannel = ReleaseChannel.STABLE,
    val remoteCatalogUrl: String = "",
    val remoteCatalogExpectedSha256: String = "",
    val cachedCatalogVersion: Int = 1,
    val lastGlobalCheckAt: Long? = null,
    val lastCatalogSyncAt: Long? = null,
    val rateLimitResetAt: Long? = null
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val AUTO_CHECK_ENABLED = booleanPreferencesKey("auto_check_enabled")
        val CHECK_INTERVAL_HOURS = longPreferencesKey("check_interval_hours")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val DEFAULT_CHANNEL = stringPreferencesKey("default_channel")
        val REMOTE_CATALOG_URL = stringPreferencesKey("remote_catalog_url")
        val REMOTE_CATALOG_EXPECTED_SHA256 = stringPreferencesKey("remote_catalog_expected_sha256")
        val CACHED_CATALOG_VERSION = intPreferencesKey("cached_catalog_version")
        val LAST_GLOBAL_CHECK_AT = longPreferencesKey("last_global_check_at")
        val LAST_CATALOG_SYNC_AT = longPreferencesKey("last_catalog_sync_at")
        val RATE_LIMIT_RESET_AT = longPreferencesKey("rate_limit_reset_at")
    }

    val preferencesFlow: Flow<UserPreferences> = context.glowPreferences.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            autoCheckEnabled = prefs[Keys.AUTO_CHECK_ENABLED] ?: true,
            checkInterval = CheckInterval.fromHours(prefs[Keys.CHECK_INTERVAL_HOURS] ?: 24L),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false,
            appearanceMode = prefs[Keys.APPEARANCE_MODE]?.let(AppearanceMode::fromId) ?: AppearanceMode.DARK,
            defaultChannel = ReleaseChannel.fromId(prefs[Keys.DEFAULT_CHANNEL]),
            remoteCatalogUrl = prefs[Keys.REMOTE_CATALOG_URL] ?: "",
            remoteCatalogExpectedSha256 = prefs[Keys.REMOTE_CATALOG_EXPECTED_SHA256] ?: "",
            cachedCatalogVersion = prefs[Keys.CACHED_CATALOG_VERSION] ?: 1,
            lastGlobalCheckAt = prefs[Keys.LAST_GLOBAL_CHECK_AT],
            lastCatalogSyncAt = prefs[Keys.LAST_CATALOG_SYNC_AT],
            rateLimitResetAt = prefs[Keys.RATE_LIMIT_RESET_AT]
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.glowPreferences.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        context.glowPreferences.edit { it[Keys.AUTO_CHECK_ENABLED] = enabled }
    }

    suspend fun setCheckInterval(interval: CheckInterval) {
        context.glowPreferences.edit { it[Keys.CHECK_INTERVAL_HOURS] = interval.hours }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.glowPreferences.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setWifiOnlyDownloads(wifiOnly: Boolean) {
        context.glowPreferences.edit { it[Keys.WIFI_ONLY_DOWNLOADS] = wifiOnly }
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.glowPreferences.edit { it[Keys.APPEARANCE_MODE] = mode.id }
    }

    suspend fun setDefaultChannel(channel: ReleaseChannel) {
        context.glowPreferences.edit { it[Keys.DEFAULT_CHANNEL] = channel.id }
    }

    suspend fun setRemoteCatalogConfig(url: String, expectedSha256: String) {
        context.glowPreferences.edit {
            it[Keys.REMOTE_CATALOG_URL] = url.trim()
            it[Keys.REMOTE_CATALOG_EXPECTED_SHA256] = expectedSha256.trim()
        }
    }

    suspend fun setCachedCatalogVersion(version: Int, syncedAt: Long) {
        context.glowPreferences.edit {
            it[Keys.CACHED_CATALOG_VERSION] = version
            it[Keys.LAST_CATALOG_SYNC_AT] = syncedAt
        }
    }

    suspend fun setLastGlobalCheckAt(timestamp: Long) {
        context.glowPreferences.edit { it[Keys.LAST_GLOBAL_CHECK_AT] = timestamp }
    }

    suspend fun setRateLimitResetAt(epochSeconds: Long?) {
        context.glowPreferences.edit {
            if (epochSeconds == null) it.remove(Keys.RATE_LIMIT_RESET_AT)
            else it[Keys.RATE_LIMIT_RESET_AT] = epochSeconds
        }
    }
}
