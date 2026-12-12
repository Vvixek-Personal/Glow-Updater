package com.example.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.GlowUpdaterApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Listens for package install/replace/remove events so Glow Updater updates its monitored
 * app inventory and re-verifies installed versions automatically.
 */
class PackageChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_PACKAGE_ADDED &&
            action != Intent.ACTION_PACKAGE_REMOVED &&
            action != Intent.ACTION_PACKAGE_REPLACED
        ) return

        val packageName = intent.data?.schemeSpecificPart ?: return
        ApkInstaller.emitPackageChanged(packageName)

        val pending = goAsync()
        val app = context.applicationContext as? GlowUpdaterApp ?: run {
            pending.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.updaterRepository.refreshInstalledStates()
            } finally {
                pending.finish()
            }
        }
    }
}
