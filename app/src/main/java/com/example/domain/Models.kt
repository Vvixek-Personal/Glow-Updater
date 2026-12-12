package com.example.domain

enum class ReleaseChannel(val id: String, val label: String) {
    STABLE("stable", "Stable"),
    BETA("beta", "Pre-release");

    companion object {
        fun fromId(id: String?): ReleaseChannel =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: STABLE
    }
}

enum class AppearanceMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): AppearanceMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
    }
}

enum class CheckInterval(val hours: Long, val label: String) {
    SIX_HOURS(6L, "Every 6 hours"),
    TWELVE_HOURS(12L, "Every 12 hours"),
    DAILY(24L, "Daily"),
    WEEKLY(168L, "Weekly");

    companion object {
        fun fromHours(hours: Long): CheckInterval =
            entries.firstOrNull { it.hours == hours } ?: DAILY
    }
}

enum class UpdateState {
    NOT_INSTALLED,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    UNKNOWN,
    ERROR,
    NO_APK_ASSET
}

enum class VerificationStatus {
    PENDING,
    VERIFIED,
    VERIFIED_WITH_WARNING,
    FAILED_INVALID_APK,
    FAILED_PACKAGE_MISMATCH,
    FAILED_SIGNATURE_MISMATCH,
    FAILED_DOWNGRADE,
    FAILED_CHECKSUM_MISMATCH
}

data class ApkVerificationResult(
    val status: VerificationStatus,
    val filePath: String,
    val fileSizeBytes: Long,
    val computedSha256: String? = null,
    val expectedSha256: String? = null,
    val apkPackageName: String? = null,
    val apkVersionName: String? = null,
    val apkVersionCode: Long? = null,
    val apkSignerSha256: String? = null,
    val installedSignerSha256: String? = null,
    val message: String
) {
    val isInstallable: Boolean
        get() = status == VerificationStatus.VERIFIED ||
            status == VerificationStatus.VERIFIED_WITH_WARNING
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    INSTALLING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadProgress(
    val packageName: String,
    val appName: String,
    val versionTag: String,
    val status: DownloadStatus,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val filePath: String? = null,
    val verification: ApkVerificationResult? = null,
    val errorMessage: String? = null
) {
    val progressFraction: Float?
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

enum class ActivityEventType(val id: String, val label: String) {
    CHECK_COMPLETED("check_completed", "Check"),
    UPDATE_FOUND("update_found", "Update Found"),
    DOWNLOAD_STARTED("download_started", "Downloading"),
    DOWNLOAD_COMPLETED("download_completed", "Downloaded"),
    DOWNLOAD_FAILED("download_failed", "Download Failed"),
    VERIFICATION_PASSED("verification_passed", "Verified"),
    VERIFICATION_FAILED("verification_failed", "Rejected"),
    INSTALL_STARTED("install_started", "Installing"),
    INSTALL_SUCCEEDED("install_succeeded", "Updated"),
    INSTALL_CANCELLED("install_cancelled", "Cancelled"),
    INSTALL_FAILED("install_failed", "Install Failed"),
    CATALOG_SYNCED("catalog_synced", "Catalog"),
    APP_DISCOVERED("app_discovered", "Discovered"),
    APP_REMOVED("app_removed", "Removed");

    companion object {
        fun fromId(id: String): ActivityEventType =
            entries.firstOrNull { it.id == id } ?: CHECK_COMPLETED
    }
}

sealed class InstallOutcome {
    data class Success(val packageName: String, val versionName: String?) : InstallOutcome()
    data class Cancelled(val packageName: String) : InstallOutcome()
    data class PendingUserAction(val packageName: String) : InstallOutcome()
    data class Failure(val packageName: String, val reason: String) : InstallOutcome()
}

sealed class RateLimitInfo {
    data object Ok : RateLimitInfo()
    data class Limited(val resetEpochSeconds: Long, val message: String) : RateLimitInfo()
}

data class CatalogApp(
    val name: String,
    val packageName: String,
    val owner: String,
    val repo: String,
    val channel: ReleaseChannel = ReleaseChannel.STABLE,
    val enabled: Boolean = true,
    val description: String? = null,
    val expectedSha256: String? = null,
    val iconUrl: String? = null,
    val verifiedIdentifiers: Boolean = false
) {
    val repositoryUrl: String get() = "https://github.com/$owner/$repo"
}

data class CatalogManifest(
    val catalogVersion: Int,
    val organization: String,
    val updatedAt: String?,
    val apps: List<CatalogApp>
)

data class CheckSummary(
    val checkedCount: Int = 0,
    val updatesFound: Int = 0,
    val failedCount: Int = 0,
    val rateLimited: Boolean = false,
    val rateLimitResetAt: Long? = null,
    val message: String? = null
)

data class StorageInfo(
    val apkCount: Int = 0,
    val totalBytes: Long = 0L
)
