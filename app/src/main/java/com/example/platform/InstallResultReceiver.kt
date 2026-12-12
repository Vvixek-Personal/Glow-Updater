package com.example.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.example.GlowUpdaterApp
import com.example.data.local.ActivityLogEntity
import com.example.domain.ActivityEventType
import com.example.domain.InstallOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_RESULT) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val pkgName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return
        val versionName = intent.getStringExtra(EXTRA_VERSION_NAME)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirmIntent) }
                }
                ApkInstaller.emitOutcome(InstallOutcome.PendingUserAction(pkgName))
            }

            PackageInstaller.STATUS_SUCCESS -> {
                ApkInstaller.emitOutcome(InstallOutcome.Success(pkgName, versionName))
                logAndRefresh(
                    context = context,
                    pkgName = pkgName,
                    eventType = ActivityEventType.INSTALL_SUCCEEDED,
                    message = "Installed ${versionName ?: "update"} successfully.",
                    isError = false,
                    refreshInstalled = true
                )
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                ApkInstaller.emitOutcome(InstallOutcome.Cancelled(pkgName))
                logAndRefresh(
                    context = context,
                    pkgName = pkgName,
                    eventType = ActivityEventType.INSTALL_CANCELLED,
                    message = "Installation was cancelled.",
                    isError = false,
                    refreshInstalled = false
                )
            }

            else -> {
                val reason = mapInstallFailure(status, statusMessage)
                ApkInstaller.emitOutcome(InstallOutcome.Failure(pkgName, reason))
                logAndRefresh(
                    context = context,
                    pkgName = pkgName,
                    eventType = ActivityEventType.INSTALL_FAILED,
                    message = reason,
                    isError = true,
                    refreshInstalled = false
                )
            }
        }
    }

    private fun mapInstallFailure(status: Int, rawMessage: String?): String = when (status) {
        PackageInstaller.STATUS_FAILURE_CONFLICT ->
            "Conflict with existing app (signature mismatch or downgrade)."
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
            "Package is incompatible with this device or Android version."
        PackageInstaller.STATUS_FAILURE_INVALID ->
            "APK package is invalid or corrupted."
        PackageInstaller.STATUS_FAILURE_STORAGE ->
            "Insufficient storage space to install update."
        PackageInstaller.STATUS_FAILURE_BLOCKED ->
            "Installation was blocked by Android security policy."
        else ->
            rawMessage?.takeIf { it.isNotBlank() } ?: "Installation failed (code $status)."
    }

    private fun logAndRefresh(
        context: Context,
        pkgName: String,
        eventType: ActivityEventType,
        message: String,
        isError: Boolean,
        refreshInstalled: Boolean
    ) {
        val pending = goAsync()
        val app = context.applicationContext as? GlowUpdaterApp ?: run {
            pending.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val managed = app.container.database.managedAppDao().getByPackage(pkgName)
                app.container.database.activityLogDao().insert(
                    ActivityLogEntity(
                        eventType = eventType.id,
                        packageName = pkgName,
                        appName = managed?.displayName ?: pkgName,
                        fromVersion = managed?.installedVersionName,
                        toVersion = managed?.latestTag,
                        message = message,
                        isError = isError
                    )
                )
                if (refreshInstalled) {
                    app.container.updaterRepository.refreshInstalledStates()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.glowlabs.updater.ACTION_INSTALL_RESULT"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_VERSION_NAME = "extra_version_name"
    }
}
