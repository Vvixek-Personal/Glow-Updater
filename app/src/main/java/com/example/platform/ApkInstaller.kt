package com.example.platform

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.domain.InstallOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

/**
 * Integrates with Android's PackageInstaller session API for legitimate user-confirmed APK updates.
 * Never bypasses Android security prompts or attempts silent installation.
 */
class ApkInstaller(private val context: Context) {

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun startInstallSession(
        apkFile: File,
        expectedPackageName: String,
        targetVersionName: String?
    ): InstallOutcome = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return@withContext InstallOutcome.Failure(
                expectedPackageName,
                "APK file is missing or incomplete."
            )
        }

        if (!canRequestPackageInstalls()) {
            return@withContext InstallOutcome.Failure(
                expectedPackageName,
                "Permission to install unknown apps is disabled for Glow Updater."
            )
        }

        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(expectedPackageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }

        var sessionId = -1
        try {
            sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)
            session.use { s ->
                s.openWrite("base.apk", 0L, apkFile.length()).use { out ->
                    FileInputStream(apkFile).use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                    s.fsync(out)
                }

                val callbackIntent = Intent(context, InstallResultReceiver::class.java).apply {
                    action = InstallResultReceiver.ACTION_INSTALL_RESULT
                    putExtra(InstallResultReceiver.EXTRA_PACKAGE_NAME, expectedPackageName)
                    putExtra(InstallResultReceiver.EXTRA_VERSION_NAME, targetVersionName)
                }

                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else 0

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    flags
                )
                s.commit(pendingIntent.intentSender)
            }
            InstallOutcome.PendingUserAction(expectedPackageName)
        } catch (ex: Exception) {
            if (sessionId != -1) {
                runCatching { packageInstaller.abandonSession(sessionId) }
            }
            InstallOutcome.Failure(
                expectedPackageName,
                ex.message?.takeIf { it.isNotBlank() } ?: "Unable to start Android installer session."
            )
        }
    }

    companion object {
        private val _installOutcomes = MutableSharedFlow<InstallOutcome>(extraBufferCapacity = 16)
        val installOutcomes: SharedFlow<InstallOutcome> = _installOutcomes.asSharedFlow()

        private val _packageChangedEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
        val packageChangedEvents: SharedFlow<String> = _packageChangedEvents.asSharedFlow()

        fun emitOutcome(outcome: InstallOutcome) {
            _installOutcomes.tryEmit(outcome)
        }

        fun emitPackageChanged(packageName: String) {
            _packageChangedEvents.tryEmit(packageName)
        }
    }
}
