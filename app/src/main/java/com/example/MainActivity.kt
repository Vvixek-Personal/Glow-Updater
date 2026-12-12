package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.platform.NotificationHelper
import com.example.ui.GlowUpdaterRoot
import com.example.ui.GlowViewModel
import com.example.ui.theme.GlowUpdaterTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GlowViewModel by viewModels()
    private var pendingDeepLinkPackage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkPackage = intent?.getStringExtra(NotificationHelper.EXTRA_TARGET_PACKAGE)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            GlowUpdaterTheme(appearanceMode = prefs.appearanceMode) {
                GlowUpdaterRoot(
                    viewModel = viewModel,
                    deepLinkPackage = pendingDeepLinkPackage,
                    onDeepLinkConsumed = { pendingDeepLinkPackage = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkPackage = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_PACKAGE)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPlatformState()
    }
}
