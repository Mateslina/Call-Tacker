package cz.cvut.fit.calltracker

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import cz.cvut.fit.calltracker.core.navigation.AppNav
import cz.cvut.fit.calltracker.core.platform.dialer.DefaultDialerManager
import cz.cvut.fit.calltracker.core.ui.theme.CallTrackerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val phoneNumberState = mutableStateOf("")

    private val defaultDialerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // no-op
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setShowWhenLocked(true)
        setTurnScreenOn(true)

        @Suppress("DEPRECATION")
        window.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        enableEdgeToEdge()

        phoneNumberState.value = extractTelNumber(intent) ?: ""

        maybeRequestDefaultDialer()

        setContent {
            CallTrackerTheme {
                AppNav()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        phoneNumberState.value = extractTelNumber(intent) ?: ""
    }

    private fun maybeRequestDefaultDialer() {
        val intent = DefaultDialerManager.createRequestIntent(this) ?: return
        defaultDialerLauncher.launch(intent)
    }

    private fun extractTelNumber(intent: Intent?): String? {
        val data: Uri = intent?.data ?: return null
        if (data.scheme != "tel") return null
        return data.schemeSpecificPart?.trim()?.takeIf { it.isNotBlank() }
    }
}