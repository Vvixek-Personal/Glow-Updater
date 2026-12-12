package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "tag_name") val tagName: String = "",
    @Json(name = "name") val name: String? = null,
    @Json(name = "body") val body: String? = null,
    @Json(name = "draft") val draft: Boolean = false,
    @Json(name = "prerelease") val prerelease: Boolean = false,
    @Json(name = "published_at") val publishedAt: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null,
    @Json(name = "assets") val assets: List<GitHubAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "name") val name: String = "",
    @Json(name = "content_type") val contentType: String? = null,
    @Json(name = "size") val size: Long = -1L,
    @Json(name = "browser_download_url") val browserDownloadUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class CatalogManifestDto(
    @Json(name = "catalogVersion") val catalogVersion: Int = 1,
    @Json(name = "organization") val organization: String = "Glow Labs",
    @Json(name = "updatedAt") val updatedAt: String? = null,
    @Json(name = "apps") val apps: List<CatalogAppDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CatalogAppDto(
    @Json(name = "name") val name: String = "",
    @Json(name = "packageName") val packageName: String = "",
    @Json(name = "owner") val owner: String = "",
    @Json(name = "repo") val repo: String = "",
    @Json(name = "channel") val channel: String? = "stable",
    @Json(name = "enabled") val enabled: Boolean = true,
    @Json(name = "description") val description: String? = null,
    @Json(name = "expectedSha256") val expectedSha256: String? = null,
    @Json(name = "iconUrl") val iconUrl: String? = null,
    @Json(name = "verifiedIdentifiers") val verifiedIdentifiers: Boolean = false
)
