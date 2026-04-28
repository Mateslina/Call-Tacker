package cz.jagu.calltracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.jagu.calltracker.core.navigation.AppNav
import cz.jagu.calltracker.core.ui.theme.CallTrackerTheme
import cz.jagu.calltracker.features.settings.domain.TimeTrackingSettings
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var timeTrackingSettings: TimeTrackingSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            val themeMode by timeTrackingSettings.observeAppThemeMode()
                .collectAsStateWithLifecycle(
                    initialValue = timeTrackingSettings.getAppThemeMode()
                )

            CallTrackerTheme(themeMode = themeMode) {
                AppNav()
            }
        }
    }
}