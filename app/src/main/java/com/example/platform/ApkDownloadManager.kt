package com.example.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.domain.DownloadProgress
import com.example.domain.DownloadStatus
import com.example.domain.Formatters
import com.example.domain.StorageInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

sealed class DownloadResult {
    data class Success(val file: File, val bytesDownloaded: Long) : DownloadResult()
    data class Cancelled(val message: String = "Download cancelled.") : DownloadResult()
    data class Failure(val message: String) : DownloadResult()
}

/**
 * Streams APK assets into app-controlled storage (`filesDir/updates/`) with real-time progress,
 * speed/ETA calculation, Wi-Fi-only guard, deduplication, cancellation, and safe temp-file rename.
 */
class ApkDownloadManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val updatesDir: File
        get() = File(context.filesDir, "updates").apply { mkdirs() }

    private val activeCalls = ConcurrentHashMap<String, Call>()

    private val _downloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadProgress>> = _downloads.asStateFlow()

    fun isOnUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun updateState(packageName: String, transform: (DownloadProgress?) -> DownloadProgress?) {
        _downloads.update { map ->
            val updated = transform(map[packageName])
            if (updated == null) map - packageName else map + (packageName to updated)
        }
    }

    fun cancelDownload(packageName: String) {
        activeCalls.remove(packageName)?.cancel()
        updateState(packageName) { current ->
            current?.copy(status = DownloadStatus.CANCELLED, speedBytesPerSec = 0L, etaSeconds = null)
        }
    }

    fun getApkTargetFile(packageName: String, versionTag: String): File {
        val safePkg = packageName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val safeTag = versionTag.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(updatesDir, "${safePkg}-${safeTag}.apk")
    }

    suspend fun downloadApk(
        packageName: String,
        appName: String,
        versionTag: String,
        downloadUrl: String,
        expectedSizeBytes: Long,
        wifiOnly: Boolean
    ): DownloadResult = withContext(Dispatchers.IO) {
        if (!Formatters.isTrustedHttpsUrl(downloadUrl)) {
            val msg = "Refusing insecure download URL. HTTPS is required."
            emitFailed(packageName, appName, versionTag, msg)
            return@withContext DownloadResult.Failure(msg)
        }

        if (!isOnline()) {
            val msg = "No internet connection. Please reconnect and try again."
            emitFailed(packageName, appName, versionTag, msg)
            return@withContext DownloadResult.Failure(msg)
        }

        if (wifiOnly && !isOnUnmeteredWifi()) {
            val msg = "Wi-Fi-only downloads is enabled. Connect to Wi-Fi or adjust Settings."
            emitFailed(packageName, appName, versionTag, msg)
            return@withContext DownloadResult.Failure(msg)
        }

        if (activeCalls.containsKey(packageName)) {
            return@withContext DownloadResult.Failure("A download for $appName is already in progress.")
        }

        val targetFile = getApkTargetFile(packageName, versionTag)
        val partFile = File(updatesDir, "${targetFile.name}.part")
        if (partFile.exists()) partFile.delete()

        _downloads.update {
            it + (
                packageName to DownloadProgress(
                    packageName = packageName,
                    appName = appName,
                    versionTag = versionTag,
                    status = DownloadStatus.DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = expectedSizeBytes
                )
            )
        }

        val request = Request.Builder()
            .url(downloadUrl)
            .header("Accept", "application/vnd.android.package-archive, application/octet-stream")
            .build()

        val call = okHttpClient.newCall(request)
        activeCalls[packageName] = call

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val msg = "Download failed (HTTP ${response.code})."
                    emitFailed(packageName, appName, versionTag, msg)
                    return@withContext DownloadResult.Failure(msg)
                }

                val body = response.body ?: run {
                    val msg = "Server returned an empty APK response."
                    emitFailed(packageName, appName, versionTag, msg)
                    return@withContext DownloadResult.Failure(msg)
                }

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes
                var downloaded = 0L
                val startTimeMs = System.currentTimeMillis()
                var lastEmitMs = 0L
                var lastBytesAtEmit = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 160L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                val elapsedSec = ((now - startTimeMs).coerceAtLeast(1L)) / 1000.0
                                val avgSpeed = (downloaded / elapsedSec).toLong()
                                val deltaSec = ((now - lastEmitMs).coerceAtLeast(1L)) / 1000.0
                                val instantSpeed = if (lastEmitMs > 0L) {
                                    ((downloaded - lastBytesAtEmit) / deltaSec).toLong()
                                } else avgSpeed
                                val speed = ((avgSpeed * 0.4) + (instantSpeed * 0.6)).toLong().coerceAtLeast(0L)
                                val eta = if (totalBytes > 0L && speed > 0L) {
                                    ((totalBytes - downloaded).coerceAtLeast(0L) / speed)
                                } else null

                                lastEmitMs = now
                                lastBytesAtEmit = downloaded

                                _downloads.update {
                                    it + (
                                        packageName to DownloadProgress(
                                            packageName = packageName,
                                            appName = appName,
                                            versionTag = versionTag,
                                            status = DownloadStatus.DOWNLOADING,
                                            downloadedBytes = downloaded,
                                            totalBytes = totalBytes,
                                            speedBytesPerSec = speed,
                                            etaSeconds = eta
                                        )
                                    )
                                }
                            }
                        }
                        output.fd.sync()
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                return@withContext DownloadResult.Success(targetFile, downloaded)
            }
        } catch (ex: CancellationException) {
            partFile.delete()
            updateState(packageName) {
                DownloadProgress(
                    packageName = packageName,
                    appName = appName,
                    versionTag = versionTag,
                    status = DownloadStatus.CANCELLED
                )
            }
            return@withContext DownloadResult.Cancelled()
        } catch (ex: Exception) {
            partFile.delete()
            if (call.isCanceled()) {
                return@withContext DownloadResult.Cancelled()
            }
            val msg = ex.message?.takeIf { it.isNotBlank() } ?: "Interrupted download. Please retry."
            emitFailed(packageName, appName, versionTag, msg)
            return@withContext DownloadResult.Failure(msg)
        } finally {
            activeCalls.remove(packageName)
        }
    }

    fun getStorageInfo(): StorageInfo {
        val files = updatesDir.listFiles { file ->
            file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))
        }.orEmpty()
        return StorageInfo(
            apkCount = files.count { it.name.endsWith(".apk") },
            totalBytes = files.sumOf { it.length() }
        )
    }

    fun clearAllDownloads(): Long {
        val files = updatesDir.listFiles().orEmpty()
        val freed = files.sumOf { it.length() }
        files.forEach { it.delete() }
        _downloads.update { map ->
            map.filterValues {
                it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING
            }
        }
        return freed
    }

    fun deleteFile(filePath: String) {
        runCatching {
            val file = File(filePath)
            if (file.exists() && file.canonicalPath.startsWith(updatesDir.canonicalPath)) {
                file.delete()
            }
        }
    }

    private fun emitFailed(packageName: String, appName: String, versionTag: String, message: String) {
        _downloads.update {
            it + (
                packageName to DownloadProgress(
                    packageName = packageName,
                    appName = appName,
                    versionTag = versionTag,
                    status = DownloadStatus.FAILED,
                    errorMessage = message
                )
            )
        }
    }
}
