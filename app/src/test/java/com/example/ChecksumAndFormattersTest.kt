package com.example

import com.example.domain.ChecksumExtractor
import com.example.domain.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecksumAndFormattersTest {
    private val sampleHash = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    @Test
    fun `extract checksum matching asset name`() {
        val body = """
            ## Release Notes
            - Improved stability
            luma-v1.0.20.apk $sampleHash
        """.trimIndent()
        assertEquals(sampleHash, ChecksumExtractor.extractFromReleaseBody(body, "luma-v1.0.20.apk"))
    }

    @Test
    fun `extract labeled sha256 from body`() {
        val body = "SHA-256: `$sampleHash`"
        assertEquals(sampleHash, ChecksumExtractor.extractFromReleaseBody(body))
    }

    @Test
    fun `extract checksum from sha256 sidecar file`() {
        val fileContent = "$sampleHash  financer-pro-release.apk"
        assertEquals(sampleHash, ChecksumExtractor.extractFromSha256File(fileContent, "financer-pro-release.apk"))
    }

    @Test
    fun `normalize colon separated fingerprint`() {
        val colonFormatted = sampleHash.uppercase().chunked(2).joinToString(":")
        assertEquals(sampleHash, ChecksumExtractor.normalizeDigest(colonFormatted))
        assertNull(ChecksumExtractor.normalizeDigest("not-a-hash"))
    }

    @Test
    fun `parse github repo inputs`() {
        assertEquals("glowlabs" to "luma", Formatters.parseRepoInput("glowlabs/luma"))
        assertEquals("glowlabs" to "luma", Formatters.parseRepoInput("https://github.com/glowlabs/luma.git"))
        assertNull(Formatters.parseRepoInput("invalid"))
        assertNull(Formatters.parseRepoInput("bad owner/repo"))
    }

    @Test
    fun `validate package names and https urls`() {
        assertTrue(Formatters.isValidPackageName("com.glowlabs.updater"))
        assertFalse(Formatters.isValidPackageName("invalid"))
        assertFalse(Formatters.isValidPackageName("com..broken"))
        assertTrue(Formatters.isTrustedHttpsUrl("https://api.github.com/repos/a/b"))
        assertFalse(Formatters.isTrustedHttpsUrl("http://insecure.example.com/app.apk"))
    }

    @Test
    fun `format byte sizes and speeds`() {
        assertEquals("Unknown size", Formatters.formatBytes(-1L))
        assertEquals("512 B", Formatters.formatBytes(512L))
        assertEquals("2.0 MB", Formatters.formatBytes(2L * 1024L * 1024L))
        assertEquals("500.0 KB/s", Formatters.formatSpeed(500L * 1024L))
        assertNotNull(Formatters.formatEta(95L))
    }
}
