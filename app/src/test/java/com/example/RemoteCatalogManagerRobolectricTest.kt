package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.RemoteCatalogManager
import com.squareup.moshi.Moshi
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemoteCatalogManagerRobolectricTest {

    private fun createManager(): RemoteCatalogManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return RemoteCatalogManager(
            context = context,
            okHttpClient = OkHttpClient(),
            moshi = Moshi.Builder().build()
        )
    }

    @Test
    fun `bundled default catalog loads and contains Glow Labs apps`() = runTest {
        val manager = createManager()
        val manifest = manager.loadBestLocalCatalog()
        assertEquals(1, manifest.catalogVersion)
        assertEquals("Glow Labs", manifest.organization)
        assertTrue(manifest.apps.any { it.name == "LUMA" })
        assertTrue(manifest.apps.any { it.name == "Financer Pro" })
        assertTrue(manifest.apps.any { it.name == "WideQR Scanner" })
    }

    @Test
    fun `parseAndValidate rejects invalid entries and deduplicates packages`() {
        val manager = createManager()
        val json = """
            {
              "catalogVersion": 2,
              "organization": "Glow Labs",
              "apps": [
                {
                  "name": "Valid App",
                  "packageName": "com.glowlabs.valid",
                  "owner": "glowlabs",
                  "repo": "valid-app"
                },
                {
                  "name": "Duplicate App",
                  "packageName": "com.glowlabs.valid",
                  "owner": "glowlabs",
                  "repo": "other-repo"
                },
                {
                  "name": "Bad Package",
                  "packageName": "not_a_package",
                  "owner": "glowlabs",
                  "repo": "bad-app"
                }
              ]
            }
        """.trimIndent()
        val parsed = manager.parseAndValidate(json)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.apps.size)
        assertEquals("Valid App", parsed.apps.first().name)
    }

    @Test
    fun `parseAndValidate returns null on malformed json`() {
        val manager = createManager()
        assertNull(manager.parseAndValidate("{broken"))
    }
}
