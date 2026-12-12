package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "managed_apps")
data class ManagedAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val owner: String,
    val repo: String,
    val description: String? = null,
    val iconUrl: String? = null,
    val channel: String = "stable",
    val enabled: Boolean = true,
    val isCustom: Boolean = false,
    val verifiedIdentifiers: Boolean = false,
    val expectedSha256: String? = null,
    val isInstalled: Boolean = false,
    val installedVersionName: String? = null,
    val installedVersionCode: Long? = null,
    val installedSignerSha256: String? = null,
    val latestTag: String? = null,
    val latestReleaseName: String? = null,
    val latestReleaseNotes: String? = null,
    val latestPublishedAt: String? = null,
    val latestIsPreRelease: Boolean = false,
    val latestApkName: String? = null,
    val latestApkUrl: String? = null,
    val latestApkSizeBytes: Long = -1L,
    val latestChecksumUrl: String? = null,
    val latestExpectedSha256: String? = null,
    val latestHtmlUrl: String? = null,
    val updateState: String = "UNKNOWN",
    val lastCheckedAt: Long? = null,
    val lastError: String? = null,
    val lastNotifiedTag: String? = null,
    val catalogVersion: Int = 1
)

@Entity(
    tableName = "release_records",
    primaryKeys = ["packageName", "tagName"],
    indices = [Index("packageName")]
)
data class ReleaseRecordEntity(
    val packageName: String,
    val tagName: String,
    val releaseName: String,
    val body: String,
    val publishedAt: String,
    val isPreRelease: Boolean,
    val apkName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val checksumUrl: String?,
    val expectedSha256: String?,
    val htmlUrl: String?,
    val fetchedAt: Long
)

@Entity(
    tableName = "download_records",
    indices = [Index("packageName")]
)
data class DownloadRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val versionTag: String,
    val apkName: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val computedSha256: String?,
    val verificationStatus: String,
    val status: String,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventType: String,
    val packageName: String? = null,
    val appName: String? = null,
    val fromVersion: String? = null,
    val toVersion: String? = null,
    val message: String,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "http_cache")
data class HttpCacheEntity(
    @PrimaryKey val url: String,
    val etag: String?,
    val bodyJson: String?,
    val updatedAt: Long = System.currentTimeMillis()
)
