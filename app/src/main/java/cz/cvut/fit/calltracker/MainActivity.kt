package cz.cvut.fit.calltracker

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import cz.cvut.fit.calltracker.core.ui.theme.CallTrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import cz.cvut.fit.calltracker.core.navigation.AppNav

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CallTrackerTheme {
                AppNav()
            }
        }
    }
}