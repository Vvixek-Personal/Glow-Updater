package com.example.data.remote

import android.util.Base64
import com.example.domain.AndroidMetadataParser
import com.example.domain.ChecksumExtractor
import com.example.domain.Formatters
import com.example.domain.ReleaseChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

data class DiscoveredAppCandidate(
    val owner: String,
    val repo: String,
    val displayName: String,
    val packageName: String?,
    val description: String?,
    val iconUrl: String?,
    val isAndroidApp: Boolean,
    val isPrivate: Boolean,
    val defaultBranch: String,
    val latestTag: String?,
    val latestVersionName: String?,
    val latestVersionCode: Long?,
    val latestPublishedAt: String?,
    val latestReleaseNotes: String?,
    val latestApkName: String?,
    val latestApkUrl: String?,
    val latestApkSizeBytes: Long,
    val latestExpectedSha256: String?,
    val latestIsPreRelease: Boolean,
    val channel: ReleaseChannel,
    val missingFields: List<String>,
    val detectedSources: List<String>
)

sealed class RepoDiscoveryResult {
    data class Discovered(val candidate: DiscoveredAppCandidate) : RepoDiscoveryResult()
    data class RequiresAuth(
        val owner: String,
        val repo: String,
        val reason: String
    ) : RepoDiscoveryResult()
    data class Error(val message: String) : RepoDiscoveryResult()
}

/**
 * Repository-first automatic discovery engine.
 * Given any GitHub repository URL, inspects repository metadata, file tree, Gradle config,
 * strings.xml, AndroidManifest.xml, README.md, and GitHub Releases automatically without
 * asking the user to pre-select an app type or manually look up package IDs.
 */
class GitHubDiscoveryEngine(
    private val apiService: GitHubApiService
) {

    suspend fun discover(rawUrl: String): RepoDiscoveryResult = withContext(Dispatchers.IO) {
        val parsed = Formatters.parseRepoInput(rawUrl)
            ?: return@withContext RepoDiscoveryResult.Error(
                "Enter a valid GitHub repository URL (e.g., https://github.com/owner/repo or owner/repo)."
            )
        val (owner, repo) = parsed

        val repoResp = try {
            apiService.getRepository(owner, repo)
        } catch (ex: Exception) {
            return@withContext RepoDiscoveryResult.Error(
                ex.message?.takeIf { it.isNotBlank() } ?: "Unable to connect to GitHub. Check your internet connection."
            )
        }

        val remaining = repoResp.headers()["X-RateLimit-Remaining"]?.toIntOrNull()
        if ((repoResp.code() == 403 || repoResp.code() == 429) && remaining == 0) {
            return@withContext RepoDiscoveryResult.Error(
                "GitHub API rate limit reached. Add a GitHub token in Settings or retry later."
            )
        }

        if (repoResp.code() == 401) {
            return@withContext RepoDiscoveryResult.RequiresAuth(
                owner = owner,
                repo = repo,
                reason = "Authentication failed or your GitHub token expired. Enter a valid token with repo read access."
            )
        }

        if (repoResp.code() == 404) {
            return@withContext RepoDiscoveryResult.RequiresAuth(
                owner = owner,
                repo = repo,
                reason = "Repository $owner/$repo was not found publicly. If it is private, authenticate with a GitHub token."
            )
        }

        if (!repoResp.isSuccessful) {
            return@withContext RepoDiscoveryResult.Error("GitHub returned HTTP ${repoResp.code()} while inspecting $owner/$repo.")
        }

        val repoDto = repoResp.body()
            ?: return@withContext RepoDiscoveryResult.Error("GitHub returned empty repository metadata.")

        val branch = repoDto.defaultBranch.ifBlank { "main" }
        val sources = mutableListOf("Repo metadata")

        // Fetch file tree to locate Gradle build files, strings.xml, Manifest, and launcher icon
        val treePaths = runCatching {
            val treeResp = apiService.getTree(owner, repo, branch)
            if (treeResp.isSuccessful) {
                treeResp.body()?.tree
                    ?.filter { it.type == "blob" }
                    ?.map { it.path }
                    .orEmpty()
            } else emptyList()
        }.getOrDefault(emptyList())

        val gradlePath = AndroidMetadataParser.pickBestGradlePath(treePaths)
        val stringsPath = AndroidMetadataParser.pickBestStringsPath(treePaths)
        val manifestPath = AndroidMetadataParser.pickBestManifestPath(treePaths)
        val settingsPath = treePaths.firstOrNull { it == "settings.gradle.kts" || it == "settings.gradle" }
        val readmePath = treePaths.firstOrNull { it.equals("README.md", ignoreCase = true) }
        val iconPath = AndroidMetadataParser.pickBestIconPath(treePaths)

        val gradleContent = gradlePath?.let { fetchTextContent(owner, repo, it, branch) }
        val stringsContent = stringsPath?.let { fetchTextContent(owner, repo, it, branch) }
        val manifestContent = manifestPath?.let { fetchTextContent(owner, repo, it, branch) }
        val settingsContent = settingsPath?.let { fetchTextContent(owner, repo, it, branch) }
        val readmeContent = readmePath?.let { fetchTextContent(owner, repo, it, branch) }

        val gradleMeta = AndroidMetadataParser.parseGradle(gradleContent)
        if (gradleContent != null) sources += gradlePath!!
        if (stringsContent != null) sources += "strings.xml"
        if (manifestContent != null) sources += "AndroidManifest.xml"
        if (readmeContent != null) sources += "README.md"

        // Fetch releases
        val releases = runCatching {
            val relResp = apiService.getReleases(owner, repo, perPage = 10)
            if (relResp.isSuccessful) relResp.body().orEmpty().filter { !it.draft } else emptyList()
        }.getOrDefault(emptyList())

        val latestStable = releases.firstOrNull { !it.prerelease }
        val latest = latestStable ?: releases.firstOrNull()
        val chosenChannel = if (latestStable != null) ReleaseChannel.STABLE else ReleaseChannel.BETA
        if (latest != null) sources += "GitHub Releases"

        val apkAsset = latest?.assets
            ?.filter { it.name.endsWith(".apk", ignoreCase = true) }
            ?.let { apks ->
                apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }
                    ?: apks.firstOrNull { it.name.contains("release", ignoreCase = true) && !it.name.contains("unsigned", ignoreCase = true) }
                    ?: apks.firstOrNull { it.name.contains("arm64", ignoreCase = true) }
                    ?: apks.firstOrNull()
            }

        val shaAsset = latest?.assets?.firstOrNull {
            it.name.endsWith(".sha256", ignoreCase = true) ||
                it.name.endsWith(".sha256sum", ignoreCase = true)
        }
        val expectedSha = ChecksumExtractor.extractFromReleaseBody(latest?.body, apkAsset?.name)
            ?: shaAsset?.browserDownloadUrl?.let { url ->
                runCatching {
                    val resp = apiService.downloadRaw(url)
                    if (resp.isSuccessful) ChecksumExtractor.extractFromSha256File(resp.body()?.string(), apkAsset?.name)
                    else null
                }.getOrNull()
            }

        val hasAndroidMarkers = AndroidMetadataParser.isAndroidGradleFile(gradleContent) ||
            manifestPath != null ||
            apkAsset != null ||
            treePaths.any { it.endsWith("AndroidManifest.xml") }

        val packageName = gradleMeta.applicationId
            ?: AndroidMetadataParser.parseManifestPackage(manifestContent)
            ?: gradleMeta.namespace

        val displayName = AndroidMetadataParser.parseAppNameFromStringsXml(stringsContent)
            ?: AndroidMetadataParser.parseRootProjectName(settingsContent)
            ?: AndroidMetadataParser.parseReadmeTitle(readmeContent)
            ?: repoDto.name.replace('-', ' ').replace('_', ' ')
                .split(' ')
                .filter { it.isNotBlank() }
                .joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }

        val description = repoDto.description?.takeIf { it.isNotBlank() }
            ?: AndroidMetadataParser.parseReadmeSummary(readmeContent)

        val versionCode = gradleMeta.versionCode
            ?: AndroidMetadataParser.parseVersionCodeFromTagOrNotes(latest?.body)

        val versionName = gradleMeta.versionName
            ?: latest?.tagName?.removePrefix("v")?.removePrefix("V")

        val iconUrl = if (iconPath != null && !repoDto.isPrivate) {
            "https://raw.githubusercontent.com/$owner/$repo/${URLEncoder.encode(branch, "UTF-8")}/$iconPath"
        } else {
            repoDto.owner.avatarUrl?.takeIf { Formatters.isTrustedHttpsUrl(it) }
        }

        val missing = buildList {
            if (!hasAndroidMarkers) add("Android project markers (Gradle / AndroidManifest / APK)")
            if (packageName.isNullOrBlank()) add("Package ID (applicationId)")
            if (latest == null) add("Published GitHub release")
            if (latest != null && apkAsset == null) add("APK asset attached to latest release")
        }

        RepoDiscoveryResult.Discovered(
            DiscoveredAppCandidate(
                owner = owner,
                repo = repo,
                displayName = displayName.ifBlank { repoDto.name },
                packageName = packageName,
                description = description,
                iconUrl = iconUrl,
                isAndroidApp = hasAndroidMarkers,
                isPrivate = repoDto.isPrivate,
                defaultBranch = branch,
                latestTag = latest?.tagName,
                latestVersionName = versionName,
                latestVersionCode = versionCode,
                latestPublishedAt = latest?.publishedAt,
                latestReleaseNotes = latest?.body?.trim(),
                latestApkName = apkAsset?.name,
                latestApkUrl = apkAsset?.browserDownloadUrl,
                latestApkSizeBytes = apkAsset?.size ?: -1L,
                latestExpectedSha256 = expectedSha,
                latestIsPreRelease = latest?.prerelease ?: false,
                channel = chosenChannel,
                missingFields = missing,
                detectedSources = sources
            )
        )
    }

    private suspend fun fetchTextContent(owner: String, repo: String, path: String, ref: String): String? {
        return runCatching {
            val encodedPath = path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8") }
            val resp = apiService.getContent(owner, repo, encodedPath, ref)
            if (!resp.isSuccessful) return null
            val dto = resp.body() ?: return null
            val rawBase64 = dto.content
            if (!rawBase64.isNullOrBlank() && dto.encoding.equals("base64", ignoreCase = true)) {
                val cleaned = rawBase64.replace("\n", "").replace("\r", "")
                String(Base64.decode(cleaned, Base64.DEFAULT), Charsets.UTF_8)
            } else if (!dto.downloadUrl.isNullOrBlank()) {
                val rawResp = apiService.downloadRaw(dto.downloadUrl)
                if (rawResp.isSuccessful) rawResp.body()?.string() else null
            } else null
        }.getOrNull()
    }
}
