package com.example.domain

/**
 * Pure Kotlin metadata parser that inspects Android Gradle files, strings.xml,
 * settings.gradle(.kts), AndroidManifest.xml, and README.md fetched from a GitHub repository.
 */
object AndroidMetadataParser {

    data class GradleMetadata(
        val applicationId: String? = null,
        val namespace: String? = null,
        val versionCode: Long? = null,
        val versionName: String? = null
    )

    private val APPLICATION_ID_REGEX =
        Regex("""applicationId\s*(?:=|\s)\s*["']([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z][a-zA-Z0-9_]*)+)["']""")

    private val NAMESPACE_REGEX =
        Regex("""namespace\s*(?:=|\s)\s*["']([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z][a-zA-Z0-9_]*)+)["']""")

    private val VERSION_CODE_REGEX =
        Regex("""versionCode\s*(?:=|\s)\s*(\d+)""")

    private val VERSION_NAME_REGEX =
        Regex("""versionName\s*(?:=|\s)\s*["']([^"'\n]+)["']""")

    private val APP_NAME_STRING_REGEX =
        Regex("""<string[^>]*name\s*=\s*["']app_name["'][^>]*>([^<]+)</string>""")

    private val ROOT_PROJECT_NAME_REGEX =
        Regex("""rootProject\.name\s*=\s*["']([^"'\n]+)["']""")

    private val MANIFEST_PACKAGE_REGEX =
        Regex("""package\s*=\s*["']([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z][a-zA-Z0-9_]*)+)["']""")

    private val README_HEADING_REGEX =
        Regex("""^#\s+([^\n#]+)""", RegexOption.MULTILINE)

    private val ANDROID_PLUGIN_REGEX =
        Regex("""com\.android\.application|android\.application|kotlin-android|org\.jetbrains\.kotlin\.android""")

    fun isAndroidGradleFile(content: String?): Boolean {
        if (content.isNullOrBlank()) return false
        return ANDROID_PLUGIN_REGEX.containsMatchIn(content) ||
            APPLICATION_ID_REGEX.containsMatchIn(content) ||
            content.contains("compileSdk")
    }

    fun parseGradle(content: String?): GradleMetadata {
        if (content.isNullOrBlank()) return GradleMetadata()
        // Ignore single-line commented applicationId / version lines
        val activeLines = content.lineSequence()
            .filter { !it.trimStart().startsWith("//") && !it.trimStart().startsWith("*") }
            .joinToString("\n")

        val appId = APPLICATION_ID_REGEX.find(activeLines)?.groupValues?.get(1)?.trim()
        val namespace = NAMESPACE_REGEX.find(activeLines)?.groupValues?.get(1)?.trim()
        val versionCode = VERSION_CODE_REGEX.find(activeLines)?.groupValues?.get(1)?.toLongOrNull()
        val versionName = VERSION_NAME_REGEX.find(activeLines)?.groupValues?.get(1)?.trim()

        return GradleMetadata(
            applicationId = appId?.takeIf { Formatters.isValidPackageName(it) },
            namespace = namespace?.takeIf { Formatters.isValidPackageName(it) },
            versionCode = versionCode,
            versionName = versionName?.takeIf { it.isNotBlank() && !it.contains('$') }
        )
    }

    fun parseAppNameFromStringsXml(content: String?): String? {
        if (content.isNullOrBlank()) return null
        return APP_NAME_STRING_REGEX.find(content)
            ?.groupValues
            ?.get(1)
            ?.trim()
            ?.replace("&amp;", "&")
            ?.takeIf { it.isNotBlank() && !it.equals("My Application", ignoreCase = true) }
    }

    fun parseRootProjectName(content: String?): String? {
        if (content.isNullOrBlank()) return null
        return ROOT_PROJECT_NAME_REGEX.find(content)
            ?.groupValues
            ?.get(1)
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals("My Application", ignoreCase = true) }
    }

    fun parseManifestPackage(content: String?): String? {
        if (content.isNullOrBlank()) return null
        return MANIFEST_PACKAGE_REGEX.find(content)
            ?.groupValues
            ?.get(1)
            ?.trim()
            ?.takeIf { Formatters.isValidPackageName(it) }
    }

    fun parseReadmeTitle(content: String?): String? {
        if (content.isNullOrBlank()) return null
        return README_HEADING_REGEX.find(content)
            ?.groupValues
            ?.get(1)
            ?.replace(Regex("""!\[[^\]]*\]\([^)]*\)"""), "")
            ?.replace(Regex("""\[([^\]]+)\]\([^)]*\)"""), "$1")
            ?.replace(Regex("""[—–\-|].*$"""), "")
            ?.trim()
            ?.takeIf { it.length in 2..48 }
    }

    fun parseReadmeSummary(content: String?): String? {
        if (content.isNullOrBlank()) return null
        return content.lineSequence()
            .map { it.trim() }
            .firstOrNull { line ->
                line.isNotBlank() &&
                    !line.startsWith("#") &&
                    !line.startsWith("!") &&
                    !line.startsWith("[!") &&
                    !line.startsWith("<") &&
                    !line.startsWith(">") &&
                    !line.startsWith("```") &&
                    !line.startsWith("|") &&
                    line.length >= 24
            }
            ?.replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
            ?.replace(Regex("""`([^`]+)`"""), "$1")
            ?.replace(Regex("""\[([^\]]+)\]\([^)]*\)"""), "$1")
            ?.take(160)
    }

    fun parseVersionCodeFromTagOrNotes(body: String?): Long? {
        if (body.isNullOrBlank()) return null
        val regex = Regex("""version\s*code\s*[:=]\s*`?(\d+)`?""", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.get(1)?.toLongOrNull()
    }

    fun pickBestGradlePath(paths: List<String>): String? {
        val candidates = paths.filter { path ->
            path.endsWith("build.gradle.kts") || path.endsWith("build.gradle")
        }
        return candidates.firstOrNull { it.equals("app/build.gradle.kts", ignoreCase = true) }
            ?: candidates.firstOrNull { it.equals("app/build.gradle", ignoreCase = true) }
            ?: candidates.firstOrNull { it.endsWith("/app/build.gradle.kts", ignoreCase = true) }
            ?: candidates.firstOrNull { it.endsWith("/app/build.gradle", ignoreCase = true) }
            ?: candidates.firstOrNull { it.count { c -> c == '/' } == 1 && !it.startsWith("buildSrc/") }
            ?: candidates.firstOrNull { it == "build.gradle.kts" || it == "build.gradle" }
    }

    fun pickBestStringsPath(paths: List<String>): String? {
        return paths.firstOrNull { it.endsWith("src/main/res/values/strings.xml", ignoreCase = true) }
    }

    fun pickBestManifestPath(paths: List<String>): String? {
        return paths.firstOrNull { it.endsWith("src/main/AndroidManifest.xml", ignoreCase = true) }
    }

    fun pickBestIconPath(paths: List<String>): String? {
        val iconCandidates = paths.filter { path ->
            val lower = path.lowercase()
            (lower.endsWith("ic_launcher.png") ||
                lower.endsWith("ic_launcher.webp") ||
                lower.endsWith("ic_launcher_round.png") ||
                lower.endsWith("app_icon.png") ||
                lower.endsWith("icon.png")) &&
                !lower.contains("test/")
        }
        return iconCandidates.firstOrNull { it.contains("xxxhdpi", ignoreCase = true) }
            ?: iconCandidates.firstOrNull { it.contains("xxhdpi", ignoreCase = true) }
            ?: iconCandidates.firstOrNull { it.contains("drawable", ignoreCase = true) }
            ?: iconCandidates.firstOrNull { it.contains("xhdpi", ignoreCase = true) }
            ?: iconCandidates.firstOrNull()
    }
}
