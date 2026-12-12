package com.example.data.remote

import android.content.Context
import com.example.domain.CatalogApp
import com.example.domain.CatalogManifest
import com.example.domain.ChecksumExtractor
import com.example.domain.Formatters
import com.example.domain.ReleaseChannel
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

sealed class CatalogLoadResult {
    data class Success(val manifest: CatalogManifest, val source: String) : CatalogLoadResult()
    data class Error(val message: String) : CatalogLoadResult()
}

/**
 * Loads and validates the Glow Labs application catalog from bundled assets,
 * cached local storage, or a configured HTTPS remote endpoint with optional SHA-256 verification.
 * Never overwrites a valid cached catalog with malformed or unverified payloads.
 */
class RemoteCatalogManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val moshi: Moshi
) {
    private val adapter = moshi.adapter(CatalogManifestDto::class.java)
    private val cachedFile: File
        get() = File(context.filesDir, "catalog/last_valid_catalog.json")

    suspend fun loadBestLocalCatalog(): CatalogManifest = withContext(Dispatchers.IO) {
        if (cachedFile.exists()) {
            runCatching { cachedFile.readText() }
                .getOrNull()
                ?.let { parseAndValidate(it) }
                ?.let { return@withContext it }
        }
        val assetJson = context.assets.open("default_catalog.json").bufferedReader().use { it.readText() }
        parseAndValidate(assetJson)
            ?: CatalogManifest(
                catalogVersion = 1,
                organization = "Glow Labs",
                updatedAt = null,
                apps = emptyList()
            )
    }

    suspend fun fetchRemoteCatalog(
        url: String,
        expectedSha256: String? = null
    ): CatalogLoadResult = withContext(Dispatchers.IO) {
        if (!Formatters.isTrustedHttpsUrl(url)) {
            return@withContext CatalogLoadResult.Error("Catalog URL must use HTTPS.")
        }

        val normalizedExpected = if (!expectedSha256.isNullOrBlank()) {
            ChecksumExtractor.normalizeDigest(expectedSha256)
                ?: return@withContext CatalogLoadResult.Error("Expected catalog SHA-256 must be 64 hex characters.")
        } else {
            null
        }

        val request = Request.Builder()
            .url(url.trim())
            .header("Accept", "application/json")
            .build()

        runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext CatalogLoadResult.Error(
                        "Failed to fetch catalog (HTTP ${response.code})."
                    )
                }
                val body = response.body?.string()
                    ?: return@withContext CatalogLoadResult.Error("Catalog response was empty.")

                if (normalizedExpected != null) {
                    val actual = sha256Hex(body.toByteArray(Charsets.UTF_8))
                    if (!actual.equals(normalizedExpected, ignoreCase = true)) {
                        return@withContext CatalogLoadResult.Error(
                            "Catalog integrity check failed: SHA-256 mismatch."
                        )
                    }
                }

                val parsed = parseAndValidate(body)
                    ?: return@withContext CatalogLoadResult.Error("Catalog JSON structure is invalid.")

                cachedFile.parentFile?.mkdirs()
                cachedFile.writeText(body)
                CatalogLoadResult.Success(parsed, source = url.trim())
            }
        }.getOrElse { ex ->
            CatalogLoadResult.Error(ex.message ?: "Unable to reach remote catalog.")
        }
    }

    fun parseAndValidate(rawJson: String): CatalogManifest? {
        val dto = runCatching { adapter.fromJson(rawJson) }.getOrNull() ?: return null
        if (dto.catalogVersion < 1) return null

        val seenPackages = mutableSetOf<String>()
        val validApps = dto.apps.mapNotNull { entry ->
            val pkg = entry.packageName.trim()
            val owner = entry.owner.trim()
            val repo = entry.repo.trim()
            val name = entry.name.trim()
            if (name.isEmpty()) return@mapNotNull null
            if (!Formatters.isValidPackageName(pkg)) return@mapNotNull null
            if (!Formatters.isValidGitHubSegment(owner) || !Formatters.isValidGitHubSegment(repo)) return@mapNotNull null
            if (!seenPackages.add(pkg)) return@mapNotNull null

            val sanitizedSha = entry.expectedSha256?.let { ChecksumExtractor.normalizeDigest(it) }
            val sanitizedIconUrl = entry.iconUrl?.takeIf { Formatters.isTrustedHttpsUrl(it) }

            CatalogApp(
                name = name,
                packageName = pkg,
                owner = owner,
                repo = repo,
                channel = ReleaseChannel.fromId(entry.channel),
                enabled = entry.enabled,
                description = entry.description?.trim(),
                expectedSha256 = sanitizedSha,
                iconUrl = sanitizedIconUrl,
                verifiedIdentifiers = entry.verifiedIdentifiers
            )
        }

        return CatalogManifest(
            catalogVersion = dto.catalogVersion,
            organization = dto.organization.ifBlank { "Glow Labs" },
            updatedAt = dto.updatedAt,
            apps = validApps
        )
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
