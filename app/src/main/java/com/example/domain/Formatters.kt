package com.example.domain

import java.util.Locale

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown size"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / kb)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / mb)
            else -> String.format(Locale.US, "%.2f GB", bytes / gb)
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long?): String {
        if (seconds == null || seconds <= 0L) return ""
        return when {
            seconds < 60L -> "${seconds}s left"
            seconds < 3600L -> "${seconds / 60L}m ${seconds % 60L}s left"
            else -> "${seconds / 3600L}h ${(seconds % 3600L) / 60L}m left"
        }
    }

    fun formatRelativeTime(epochMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
        if (epochMillis == null || epochMillis <= 0L) return "Never"
        val deltaSec = ((nowMillis - epochMillis) / 1000L).coerceAtLeast(0L)
        return when {
            deltaSec < 45L -> "Just now"
            deltaSec < 3600L -> "${deltaSec / 60L}m ago"
            deltaSec < 86400L -> "${deltaSec / 3600L}h ago"
            deltaSec < 86400L * 7L -> "${deltaSec / 86400L}d ago"
            else -> {
                val sdf = java.text.SimpleDateFormat("MMM d, yyyy", Locale.US)
                sdf.format(java.util.Date(epochMillis))
            }
        }
    }

    fun formatIsoDate(isoString: String?): String {
        if (isoString.isNullOrBlank()) return ""
        return runCatching {
            val parser = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }
            val date = parser.parse(isoString) ?: return isoString.take(10)
            java.text.SimpleDateFormat("MMM d, yyyy", Locale.US).format(date)
        }.getOrElse { isoString.take(10) }
    }

    fun isValidGitHubSegment(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty() || trimmed.length > 100) return false
        return trimmed.matches(Regex("""^[A-Za-z0-9._-]+$"""))
    }

    fun isValidPackageName(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.matches(Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$"""))
    }

    fun parseRepoInput(input: String): Pair<String, String>? {
        val trimmed = input.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix("/")
            .removeSuffix(".git")
        val parts = trimmed.split("/").filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1]
        if (!isValidGitHubSegment(owner) || !isValidGitHubSegment(repo)) return null
        return owner to repo
    }

    fun isTrustedHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return runCatching {
            val uri = java.net.URI(url.trim())
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }
}
