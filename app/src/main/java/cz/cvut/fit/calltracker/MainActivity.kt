package cz.cvut.fit.calltracker

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cz.cvut.fit.calltracker.core.navigation.AppNav
import cz.cvut.fit.calltracker.core.onboarding.OnboardingPreferences
import cz.cvut.fit.calltracker.core.platform.DefaultDialerManager
import cz.cvut.fit.calltracker.core.ui.theme.CallTrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var onboardingPreferences: OnboardingPreferences

    private var pendingDialNumber by mutableStateOf("")
    private var pendingAutoPlaceCall by mutableStateOf(false)

    private var hasPromptedDefaultDialerThisForegroundSession = false
    private var isDefaultDialerRequestInFlight = false

    private val defaultDialerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            isDefaultDialerRequestInFlight = false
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

        applyIntent(intent)

        setContent {
            CallTrackerTheme {
                AppNav(
                    initialDialNumber = pendingDialNumber,
                    shouldAutoPlaceInitialCall = pendingAutoPlaceCall,
                    onInitialDialRequestConsumed = ::clearPendingDialRequest
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        maybeRequestDefaultDialer()
    }

    override fun onStop() {
        hasPromptedDefaultDialerThisForegroundSession = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntent(intent)
    }

    private fun maybeRequestDefaultDialer() {
        if (!onboardingPreferences.isCompleted()) return
        if (isDefaultDialerRequestInFlight) return
        if (hasPromptedDefaultDialerThisForegroundSession) return
        if (DefaultDialerManager.isAppDefaultDialer(this)) return

        val intent = DefaultDialerManager.createRequestIntent(this) ?: return

        hasPromptedDefaultDialerThisForegroundSession = true
        isDefaultDialerRequestInFlight = true
        defaultDialerLauncher.launch(intent)
    }

    private fun applyIntent(intent: Intent?) {
        val request = extractTelRequest(intent)
        pendingDialNumber = request?.number.orEmpty()
        pendingAutoPlaceCall = request?.shouldAutoPlaceCall == true
    }

    private fun clearPendingDialRequest() {
        pendingDialNumber = ""
        pendingAutoPlaceCall = false
    }

    private fun extractTelRequest(intent: Intent?): TelRequest? {
        val data: Uri = intent?.data ?: return null
        if (data.scheme != "tel") return null

        val number = data.schemeSpecificPart
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val action = intent.action
        val shouldAutoPlaceCall = action == Intent.ACTION_CALL

        return TelRequest(
            number = number,
            shouldAutoPlaceCall = shouldAutoPlaceCall
        )
    }

    private data class TelRequest(
        val number: String,
        val shouldAutoPlaceCall: Boolean
    )
}