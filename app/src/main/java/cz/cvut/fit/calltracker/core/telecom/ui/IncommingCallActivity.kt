// core/platform/telecom/IncomingCallActivity.kt (full file, updated Answer button)
package cz.cvut.fit.calltracker.core.telecom.ui

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.telecom.controller.CallController
import cz.cvut.fit.calltracker.core.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.core.telecom.notification.FullScreenIntentGate
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class IncomingCallActivity : ComponentActivity() {

    @Inject lateinit var callController: CallController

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
            val fsiAllowed = remember { FullScreenIntentGate.canUse(this@IncomingCallActivity) }

            Box(Modifier.fillMaxSize().padding(24.dp)) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Incoming call")
                    Spacer(Modifier.height(8.dp))
                    Text(num)

                    Spacer(Modifier.height(24.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = {
                            callController.decline()
                            CallNotification.cancelIncoming(this@IncomingCallActivity)
                            finishAndRemoveTask()
                        }) { Text("Decline") }

                        Button(onClick = {
                            callController.answer()
                            CallNotification.cancelIncoming(this@IncomingCallActivity)

                            startActivity(
                                Intent(this@IncomingCallActivity, OngoingCallActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    putExtra(OngoingCallActivity.Companion.EXTRA_NUMBER, number)
                                }
                            )

                            finish()
                        }) { Text("Answer") }
                    }

                    if (!fsiAllowed) {
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(onClick = {
                            FullScreenIntentGate.openSettings(this@IncomingCallActivity)
                        }) {
                            Text("Enable full-screen incoming calls")
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    companion object {
        const val EXTRA_NUMBER = "extra_number"
    }
}