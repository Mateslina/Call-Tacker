package cz.cvut.fit.calltracker.core.telecom.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.telecom.controller.CallController
import cz.cvut.fit.calltracker.core.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.core.telecom.notification.FullScreenIntentGate
import cz.cvut.fit.calltracker.core.telecom.session.CallSessionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class IncomingCallActivity : ComponentActivity() {

    @Inject lateinit var callController: CallController
    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callNotification: CallNotification

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureCallWindow()

        setContent {

            val state by callSessionManager.state.collectAsState()

            val number = state.number ?: "Unknown"
            val fsiAllowed = FullScreenIntentGate.canUse(this@IncomingCallActivity)

            Box(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {

                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Text("Incoming call")

                    Spacer(Modifier.height(8.dp))

                    Text(number)

                    Spacer(Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {

                        OutlinedButton(
                            onClick = {
                                callController.decline()
                                callNotification.cancelIncoming()
                                finishAndRemoveTask()
                            }
                        ) {
                            Text("Decline")
                        }

                        Button(
                            onClick = {
                                callController.answer()
                                callNotification.cancelIncoming()

                                startActivity(
                                    Intent(
                                        this@IncomingCallActivity,
                                        OngoingCallActivity::class.java
                                    ).apply {
                                        addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        )
                                    }
                                )

                                finish()
                            }
                        ) {
                            Text("Answer")
                        }
                    }

                    if (!fsiAllowed) {

                        Spacer(Modifier.height(16.dp))

                        OutlinedButton(
                            onClick = {
                                FullScreenIntentGate.openSettings(this@IncomingCallActivity)
                            }
                        ) {
                            Text("Enable full-screen incoming calls")
                        }
                    }
                }
            }
        }
    }
}