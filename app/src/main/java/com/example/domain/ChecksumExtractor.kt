package com.example.domain

/**
 * Extracts published SHA-256 digests from GitHub release notes or `.sha256` sidecar contents.
 * Never fabricates digests when none are published.
 */
object ChecksumExtractor {
    private val SHA256_REGEX = Regex("""\b([a-fA-F0-9]{64})\b""")
    private val LABELED_SHA256_REGEX =
        Regex("""(?:sha[-_ ]?256)\s*[:=]\s*`?([a-fA-F0-9]{64})`?""", RegexOption.IGNORE_CASE)

    fun extractFromReleaseBody(body: String?, assetName: String? = null): String? {
        if (body.isNullOrBlank()) return null

        // First look for a line referencing the exact APK asset name alongside a 64-hex hash
        if (!assetName.isNullOrBlank()) {
            body.lineSequence().forEach { line ->
                if (line.contains(assetName, ignoreCase = true)) {
                    SHA256_REGEX.find(line)?.groupValues?.get(1)?.let { return it.lowercase() }
                }
            }
        }

        // Next look for an explicitly labeled SHA-256 line
        LABELED_SHA256_REGEX.find(body)?.groupValues?.get(1)?.let { return it.lowercase() }

        return null
    }

    fun extractFromSha256File(content: String?, assetName: String? = null): String? {
        if (content.isNullOrBlank()) return null
        val lines = content.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (!assetName.isNullOrBlank()) {
            lines.firstOrNull { it.contains(assetName, ignoreCase = true) }?.let { line ->
                SHA256_REGEX.find(line)?.groupValues?.get(1)?.let { return it.lowercase() }
            }
        }
        return lines.firstNotNullOfOrNull { SHA256_REGEX.find(it)?.groupValues?.get(1)?.lowercase() }
    }

    fun normalizeDigest(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val stripped = input.replace(":", "").replace(" ", "").trim().lowercase()
        return if (stripped.length == 64 && stripped.all { it in '0'..'9' || it in 'a'..'f' }) stripped else null
    }

    fun formatFingerprint(hex: String?): String {
        val norm = normalizeDigest(hex) ?: return "Unavailable"
        return norm.uppercase().chunked(2).joinToString(":")
    }
}
