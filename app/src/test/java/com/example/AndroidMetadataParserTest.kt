package com.example

import com.example.domain.AndroidMetadataParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidMetadataParserTest {

    @Test
    fun `parse gradle kts metadata accurately`() {
        val gradle = """
            plugins {
                id("com.android.application")
            }
            android {
                namespace = "com.example"
                defaultConfig {
                    // applicationId = "com.ignored.comment"
                    applicationId = "com.glowlabs.luma"
                    versionCode = 24
                    versionName = "2.1.0"
                }
            }
        """.trimIndent()

        assertTrue(AndroidMetadataParser.isAndroidGradleFile(gradle))
        val parsed = AndroidMetadataParser.parseGradle(gradle)
        assertEquals("com.glowlabs.luma", parsed.applicationId)
        assertEquals("com.example", parsed.namespace)
        assertEquals(24L, parsed.versionCode)
        assertEquals("2.1.0", parsed.versionName)
    }

    @Test
    fun `parse groovy gradle metadata`() {
        val groovy = """
            apply plugin: 'com.android.application'
            android {
                defaultConfig {
                    applicationId "com.glowlabs.wideqr"
                    versionCode 7
                    versionName "1.4.2"
                }
            }
        """.trimIndent()

        val parsed = AndroidMetadataParser.parseGradle(groovy)
        assertEquals("com.glowlabs.wideqr", parsed.applicationId)
        assertEquals(7L, parsed.versionCode)
        assertEquals("1.4.2", parsed.versionName)
    }

    @Test
    fun `extract app name from strings xml and settings gradle`() {
        val strings = """<resources><string name="app_name">Financer &amp; Pro</string></resources>"""
        assertEquals("Financer & Pro", AndroidMetadataParser.parseAppNameFromStringsXml(strings))

        val settings = """rootProject.name = "Glow Updater""""
        assertEquals("Glow Updater", AndroidMetadataParser.parseRootProjectName(settings))
    }

    @Test
    fun `pick best gradle, strings, manifest, and icon paths`() {
        val paths = listOf(
            "build.gradle.kts",
            "app/build.gradle.kts",
            "app/src/main/res/values/strings.xml",
            "app/src/main/AndroidManifest.xml",
            "app/src/main/res/mipmap-hdpi/ic_launcher.png",
            "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"
        )
        assertEquals("app/build.gradle.kts", AndroidMetadataParser.pickBestGradlePath(paths))
        assertEquals("app/src/main/res/values/strings.xml", AndroidMetadataParser.pickBestStringsPath(paths))
        assertEquals("app/src/main/AndroidManifest.xml", AndroidMetadataParser.pickBestManifestPath(paths))
        assertEquals("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png", AndroidMetadataParser.pickBestIconPath(paths))
    }

    @Test
    fun `parse readme title, summary, and versionCode from release notes`() {
        val readme = """
            # LUMA — Minimal Companion
            A calm and fast utility built for Android devices by Glow Labs.
        """.trimIndent()
        assertEquals("LUMA", AndroidMetadataParser.parseReadmeTitle(readme))
        assertEquals("A calm and fast utility built for Android devices by Glow Labs.", AndroidMetadataParser.parseReadmeSummary(readme))
        assertEquals(42L, AndroidMetadataParser.parseVersionCodeFromTagOrNotes("Release Version Code: 42"))
        assertFalse(AndroidMetadataParser.isAndroidGradleFile("console.log('not android')"))
    }
}
