package com.example.platform

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.graphics.drawable.Drawable
import android.os.Build
import java.security.MessageDigest

data class InstalledPackageSnapshot(
    val packageName: String,
    val appLabel: String,
    val versionName: String?,
    val versionCode: Long,
    val signerSha256: String?,
    val signerHistorySha256: Set<String>
)

/**
 * Discovers installed applications using targeted Android PackageManager queries
 * compliant with Android 11+ (API 30+) package visibility restrictions.
 */
class AppDiscoveryService(private val context: Context) {

    fun queryInstalledPackage(packageName: String): InstalledPackageSnapshot? {
        val pm = context.packageManager
        val info = getPackageInfoCompat(pm, packageName) ?: return null
        val appLabel = runCatching {
            info.applicationInfo?.loadLabel(pm)?.toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

        val (currentSigner, historySigners) = extractSignerDigests(info)

        return InstalledPackageSnapshot(
            packageName = packageName,
            appLabel = appLabel,
            versionName = info.versionName,
            versionCode = versionCode,
            signerSha256 = currentSigner,
            signerHistorySha256 = historySigners
        )
    }

    fun loadAppIcon(packageName: String): Drawable? {
        return runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull()
    }

    /**
     * Lists user-launchable visible apps (for optional quick-picking when adding a custom GitHub repo).
     */
    fun getVisibleLaunchableApps(): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                pkg to label
            }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    private fun getPackageInfoCompat(pm: PackageManager, packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    companion object {
        fun extractSignerDigests(info: PackageInfo): Pair<String?, Set<String>> {
            val signatures: List<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = info.signingInfo
                when {
                    signingInfo == null -> emptyList()
                    signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners.toList()
                    else -> signingInfo.signingCertificateHistory.toList()
                }
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.toList().orEmpty()
            }

            val digests = signatures.map { sha256Hex(it.toByteArray()) }
            val current = digests.lastOrNull()
            return current to digests.toSet()
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
