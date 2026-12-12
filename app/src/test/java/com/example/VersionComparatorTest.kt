package com.example

import com.example.domain.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun `compare semantic tags with v prefix`() {
        assertTrue(VersionComparator.compareStrings("1.0.19", "v1.0.20")!! > 0)
        assertEquals(0, VersionComparator.compareStrings("1.2.0", "v1.2"))
        assertTrue(VersionComparator.compareStrings("2.0.0", "v1.9.9")!! < 0)
    }

    @Test
    fun `handle release prefix normalization`() {
        val parsed = VersionComparator.parse("release-v2.3.4-beta.1")
        assertNotNull(parsed)
        assertEquals(listOf(2, 3, 4), parsed!!.coreParts)
        assertTrue(parsed.isPreRelease)
    }

    @Test
    fun `stable outranks prerelease with same core version`() {
        assertTrue(VersionComparator.compareStrings("1.5.0-beta.2", "v1.5.0")!! > 0)
        assertTrue(VersionComparator.compareStrings("1.5.0", "v1.5.0-rc.1")!! < 0)
    }

    @Test
    fun `prerelease numeric comparison orders correctly`() {
        assertTrue(VersionComparator.compareStrings("1.0.0-alpha.2", "1.0.0-alpha.10")!! > 0)
    }

    @Test
    fun `versionCode takes precedence over version string`() {
        assertTrue(
            VersionComparator.isUpdateAvailable(
                installedVersionName = "2.0.0",
                installedVersionCode = 10L,
                remoteTag = "v1.9.9",
                remoteVersionCode = 11L
            )
        )
        assertFalse(
            VersionComparator.isUpdateAvailable(
                installedVersionName = "1.0.0",
                installedVersionCode = 20L,
                remoteTag = "v2.0.0",
                remoteVersionCode = 19L
            )
        )
    }

    @Test
    fun `prerelease blocked on stable channel`() {
        assertFalse(
            VersionComparator.isUpdateAvailable(
                installedVersionName = "1.0.0",
                installedVersionCode = 1L,
                remoteTag = "v1.1.0-beta.1",
                allowPreRelease = false,
                remoteIsPreRelease = true
            )
        )
        assertTrue(
            VersionComparator.isUpdateAvailable(
                installedVersionName = "1.0.0",
                installedVersionCode = 1L,
                remoteTag = "v1.1.0-beta.1",
                allowPreRelease = true,
                remoteIsPreRelease = true
            )
        )
    }

    @Test
    fun `unparseable strings return null safely`() {
        assertNull(VersionComparator.compareStrings("nightly", "latest"))
        assertFalse(
            VersionComparator.isUpdateAvailable(
                installedVersionName = "custom",
                installedVersionCode = null,
                remoteTag = "snapshot"
            )
        )
    }

    @Test
    fun `downgrade detection uses versionCode`() {
        assertTrue(VersionComparator.isDowngrade(installedVersionCode = 12L, candidateApkVersionCode = 11L))
        assertFalse(VersionComparator.isDowngrade(installedVersionCode = 12L, candidateApkVersionCode = 12L))
        assertFalse(VersionComparator.isDowngrade(installedVersionCode = 12L, candidateApkVersionCode = 13L))
    }
}
