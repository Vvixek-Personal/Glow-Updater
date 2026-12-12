package com.example.domain

/**
 * Compares release versions defensively without relying naively on lexicographic text sorting.
 * Prefers numeric versionCode when both are known (e.g., after inspecting an APK archive),
 * and falls back to semantic version parsing for release tag discovery.
 */
object VersionComparator {

    data class ParsedVersion(
        val coreParts: List<Int>,
        val preReleaseParts: List<String>,
        val raw: String
    ) : Comparable<ParsedVersion> {
        val isPreRelease: Boolean get() = preReleaseParts.isNotEmpty()

        override fun compareTo(other: ParsedVersion): Int {
            val maxCore = maxOf(coreParts.size, other.coreParts.size)
            for (i in 0 until maxCore) {
                val a = coreParts.getOrElse(i) { 0 }
                val b = other.coreParts.getOrElse(i) { 0 }
                if (a != b) return a.compareTo(b)
            }

            // A stable release has higher precedence than a pre-release with the same core version.
            if (!isPreRelease && other.isPreRelease) return 1
            if (isPreRelease && !other.isPreRelease) return -1
            if (!isPreRelease && !other.isPreRelease) return 0

            val maxPre = maxOf(preReleaseParts.size, other.preReleaseParts.size)
            for (i in 0 until maxPre) {
                val a = preReleaseParts.getOrNull(i) ?: return -1
                val b = other.preReleaseParts.getOrNull(i) ?: return 1
                val aNum = a.toIntOrNull()
                val bNum = b.toIntOrNull()
                val cmp = when {
                    aNum != null && bNum != null -> aNum.compareTo(bNum)
                    aNum != null -> -1 // Numeric identifiers have lower precedence than alphanumeric
                    bNum != null -> 1
                    else -> a.lowercase().compareTo(b.lowercase())
                }
                if (cmp != 0) return cmp
            }
            return 0
        }
    }

    private val VERSION_EXTRACT_REGEX = Regex("""(\d+(?:\.\d+)*)(?:-([0-9A-Za-z.-]+))?""")

    fun normalizeTag(raw: String): String {
        val trimmed = raw.trim()
        // Strip common prefixes like "v", "V", "release-", "android-v", "rel/"
        return trimmed
            .replace(Regex("""^(?:release[-_/]|android[-_/]|rel[-_/])""", RegexOption.IGNORE_CASE), "")
            .removePrefix("v")
            .removePrefix("V")
            .trim()
    }

    fun parse(raw: String?): ParsedVersion? {
        if (raw.isNullOrBlank()) return null
        val cleaned = normalizeTag(raw).substringBefore('+')
        val match = VERSION_EXTRACT_REGEX.find(cleaned) ?: return null
        val core = match.groupValues[1]
            .split('.')
            .mapNotNull { it.toIntOrNull() }
        if (core.isEmpty()) return null
        val pre = match.groupValues.getOrNull(2)
            ?.takeIf { it.isNotBlank() }
            ?.split('.')
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return ParsedVersion(coreParts = core, preReleaseParts = pre, raw = raw.trim())
    }

    /**
     * Returns positive if remote > installed, 0 if equal, negative if remote < installed,
     * or null when versions cannot be reliably parsed.
     */
    fun compareStrings(installedVersion: String?, remoteTag: String?): Int? {
        val installed = parse(installedVersion) ?: return null
        val remote = parse(remoteTag) ?: return null
        return remote.compareTo(installed)
    }

    /**
     * Determines whether a remote release represents a genuine update candidate.
     * When APK versionCodes are available, versionCode comparison is authoritative.
     */
    fun isUpdateAvailable(
        installedVersionName: String?,
        installedVersionCode: Long?,
        remoteTag: String?,
        remoteVersionCode: Long? = null,
        allowPreRelease: Boolean = false,
        remoteIsPreRelease: Boolean = false
    ): Boolean {
        if (remoteIsPreRelease && !allowPreRelease) return false
        if (installedVersionCode != null && remoteVersionCode != null && remoteVersionCode > 0L) {
            return remoteVersionCode > installedVersionCode
        }
        val cmp = compareStrings(installedVersionName, remoteTag) ?: return false
        return cmp > 0
    }

    fun isDowngrade(installedVersionCode: Long, candidateApkVersionCode: Long): Boolean {
        return candidateApkVersionCode < installedVersionCode
    }
}
