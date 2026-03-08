package cz.cvut.fit.calltracker.core.telecom.ui

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.telecom.controller.CallController
import cz.cvut.fit.calltracker.core.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.core.telecom.session.CallSessionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay

@AndroidEntryPoint
class OngoingCallActivity : ComponentActivity() {

    @Inject lateinit var callController: CallController
    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callNotification: CallNotification

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureCallWindow()

        setContent {

            val state by callSessionManager.state.collectAsState()

            val number = state.number ?: "Unknown"
            val connectedAt = state.connectedAtElapsedRealtime

            var seconds by remember { mutableLongStateOf(0L) }

            LaunchedEffect(connectedAt) {
                while (connectedAt != null) {
                    seconds = (SystemClock.elapsedRealtime() - connectedAt) / 1000L
                    delay(1000)
                }
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Ongoing call")

                    Spacer(Modifier.height(8.dp))

                    Text(number)

                    Spacer(Modifier.height(12.dp))

                    Text(formatDuration(seconds))

                    Spacer(Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {

                        OutlinedButton(onClick = { finish() }) {
                            Text("Hide")
                        }

                        Button(
                            onClick = {
                                callController.disconnect()
                                callNotification.cancelOngoing()
                                finishAndRemoveTask()
                            }
                        ) {
                            Text("Hang up")
                        }
                    }
                }
            }
        }
    }

    private fun formatDuration(totalSec: Long): String {
        val m = totalSec / 60
        val s = totalSec % 60
        return "%d:%02d".format(m, s)
    }
}