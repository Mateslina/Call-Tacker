package cz.cvut.fit.calltracker.core.telecom.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.telecom.controller.CallController
import cz.cvut.fit.calltracker.core.telecom.notification.CallNotification
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import javax.inject.Inject

@AndroidEntryPoint
class OngoingCallActivity : ComponentActivity() {

    @Inject
    lateinit var callController: CallController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        val number = intent?.getStringExtra(EXTRA_NUMBER)

        setContent {
            val num = remember { number ?: "Unknown" }

            val startedAt = remember { SystemClock.elapsedRealtime() }
            var seconds by remember { mutableLongStateOf(0L) }

            LaunchedEffect(Unit) {
                while (true) {
                    seconds = (SystemClock.elapsedRealtime() - startedAt) / 1000L
                    delay(1000)
                }
            }

            Box(Modifier.Companion.fillMaxSize().padding(24.dp)) {
                Column(
                    modifier = Modifier.Companion.align(Alignment.Companion.Center),
                    horizontalAlignment = Alignment.Companion.CenterHorizontally
                ) {
                    Text("Ongoing call")
                    Spacer(Modifier.Companion.height(8.dp))
                    Text(num)
                    Spacer(Modifier.Companion.height(12.dp))
                    Text(formatDuration(seconds))

                    Spacer(Modifier.Companion.height(24.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { finish() }) { Text("Hide") }

                        Button(onClick = {
                            callController.disconnect()
                            CallNotification.cancelOngoing(this@OngoingCallActivity)
                            finishAndRemoveTask()
                        }) { Text("Hang up") }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun formatDuration(totalSec: Long): String {
        val m = totalSec / 60
        val s = totalSec % 60
        return "%d:%02d".format(m, s)
    }

    companion object {
        const val EXTRA_NUMBER = "extra_number"
    }
}