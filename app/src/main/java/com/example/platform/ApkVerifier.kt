package com.example.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.domain.ApkVerificationResult
import com.example.domain.ChecksumExtractor
import com.example.domain.VerificationStatus
import com.example.domain.VersionComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Validates downloaded APKs before they are ever handed to Android PackageInstaller.
 * Checks archive integrity, package identity, downgrade safety, signing certificate match
 * (including key-rotation lineage), and optional published SHA-256 checksums.
 */
class ApkVerifier(
    private val context: Context,
    private val discoveryService: AppDiscoveryService
) {

    suspend fun verifyApk(
        apkFile: File,
        expectedPackageName: String,
        publishedSha256: String? = null,
        catalogExpectedSha256: String? = null
    ): ApkVerificationResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return@withContext ApkVerificationResult(
                status = VerificationStatus.FAILED_INVALID_APK,
                filePath = apkFile.absolutePath,
                fileSizeBytes = 0L,
                message = "Downloaded APK file is missing or empty."
            )
        }

        val computedFileSha = computeFileSha256(apkFile)
        val normalizedPublished = ChecksumExtractor.normalizeDigest(publishedSha256)

        if (normalizedPublished != null && !computedFileSha.equals(normalizedPublished, ignoreCase = true)) {
            return@withContext ApkVerificationResult(
                status = VerificationStatus.FAILED_CHECKSUM_MISMATCH,
                filePath = apkFile.absolutePath,
                fileSizeBytes = apkFile.length(),
                computedSha256 = computedFileSha,
                expectedSha256 = normalizedPublished,
                message = "File SHA-256 checksum does not match the release manifest."
            )
        }

        val pm = context.packageManager
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()

        if (archiveInfo == null) {
            return@withContext ApkVerificationResult(
                status = VerificationStatus.FAILED_INVALID_APK,
                filePath = apkFile.absolutePath,
                fileSizeBytes = apkFile.length(),
                computedSha256 = computedFileSha,
                expectedSha256 = normalizedPublished,
                message = "File is not a valid Android APK archive or is incomplete."
            )
        }

        val apkPackage = archiveInfo.packageName
        val apkVersionName = archiveInfo.versionName
        val apkVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }

        if (apkPackage != expectedPackageName) {
            return@withContext ApkVerificationResult(
                status = VerificationStatus.FAILED_PACKAGE_MISMATCH,
                filePath = apkFile.absolutePath,
                fileSizeBytes = apkFile.length(),
                computedSha256 = computedFileSha,
                expectedSha256 = normalizedPublished,
                apkPackageName = apkPackage,
                apkVersionName = apkVersionName,
                apkVersionCode = apkVersionCode,
                message = "Package mismatch: APK is \"$apkPackage\" but expected \"$expectedPackageName\"."
            )
        }

        val (apkSigner, apkLineage) = AppDiscoveryService.extractSignerDigests(archiveInfo)
        val installed = discoveryService.queryInstalledPackage(expectedPackageName)
        val normalizedCatalogCert = ChecksumExtractor.normalizeDigest(catalogExpectedSha256)

        if (installed != null) {
            if (VersionComparator.isDowngrade(installed.versionCode, apkVersionCode)) {
                return@withContext ApkVerificationResult(
                    status = VerificationStatus.FAILED_DOWNGRADE,
                    filePath = apkFile.absolutePath,
                    fileSizeBytes = apkFile.length(),
                    computedSha256 = computedFileSha,
                    expectedSha256 = normalizedPublished,
                    apkPackageName = apkPackage,
                    apkVersionName = apkVersionName,
                    apkVersionCode = apkVersionCode,
                    apkSignerSha256 = apkSigner,
                    installedSignerSha256 = installed.signerSha256,
                    message = "Downgrade blocked: APK versionCode $apkVersionCode is lower than installed ${installed.versionCode}."
                )
            }

            if (installed.signerSha256 != null) {
                val signatureCompatible = apkSigner != null && (
                    apkSigner.equals(installed.signerSha256, ignoreCase = true) ||
                        apkLineage.any { it.equals(installed.signerSha256, ignoreCase = true) } ||
                        installed.signerHistorySha256.any { it.equals(apkSigner, ignoreCase = true) }
                    )
                if (!signatureCompatible) {
                    return@withContext ApkVerificationResult(
                        status = VerificationStatus.FAILED_SIGNATURE_MISMATCH,
                        filePath = apkFile.absolutePath,
                        fileSizeBytes = apkFile.length(),
                        computedSha256 = computedFileSha,
                        expectedSha256 = normalizedPublished,
                        apkPackageName = apkPackage,
                        apkVersionName = apkVersionName,
                        apkVersionCode = apkVersionCode,
                        apkSignerSha256 = apkSigner,
                        installedSignerSha256 = installed.signerSha256,
                        message = "Signing certificate mismatch. This APK was signed with a different key than the installed app—likely a temporary CI debug key. Rebuild with the original persistent keystore, or back up data and reinstall once with the permanent release key."
                    )
                }
            }
        }

        if (normalizedCatalogCert != null) {
            val matchesCatalog = apkSigner?.equals(normalizedCatalogCert, ignoreCase = true) == true ||
                apkLineage.any { it.equals(normalizedCatalogCert, ignoreCase = true) }
            if (!matchesCatalog) {
                return@withContext ApkVerificationResult(
                    status = VerificationStatus.FAILED_SIGNATURE_MISMATCH,
                    filePath = apkFile.absolutePath,
                    fileSizeBytes = apkFile.length(),
                    computedSha256 = computedFileSha,
                    expectedSha256 = normalizedPublished,
                    apkPackageName = apkPackage,
                    apkVersionName = apkVersionName,
                    apkVersionCode = apkVersionCode,
                    apkSignerSha256 = apkSigner,
                    installedSignerSha256 = installed?.signerSha256,
                    message = "APK signing certificate does not match the pinned release fingerprint. Publishing aborted or incompatible keystore used."
                )
            }
        }

        val hasFullTrust = (installed != null && installed.signerSha256 != null && apkSigner != null) ||
            normalizedCatalogCert != null || normalizedPublished != null

        val status = if (hasFullTrust) VerificationStatus.VERIFIED else VerificationStatus.VERIFIED_WITH_WARNING
        val message = when {
            normalizedPublished != null && installed != null ->
                "Checksum, package ID, versionCode, and signing certificate verified."
            installed != null && apkSigner != null ->
                "Package ID, versionCode, and signing certificate match installed app."
            normalizedCatalogCert != null ->
                "Package ID and catalog signing certificate verified."
            else ->
                "Valid APK for $expectedPackageName. No installed signature or published checksum to compare against."
        }

        ApkVerificationResult(
            status = status,
            filePath = apkFile.absolutePath,
            fileSizeBytes = apkFile.length(),
            computedSha256 = computedFileSha,
            expectedSha256 = normalizedPublished,
            apkPackageName = apkPackage,
            apkVersionName = apkVersionName,
            apkVersionCode = apkVersionCode,
            apkSignerSha256 = apkSigner,
            installedSignerSha256 = installed?.signerSha256,
            message = message
        )
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
