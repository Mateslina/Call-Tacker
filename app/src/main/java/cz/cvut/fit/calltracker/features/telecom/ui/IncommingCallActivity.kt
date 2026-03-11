package cz.cvut.fit.calltracker.features.telecom.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import cz.cvut.fit.calltracker.features.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.features.telecom.notification.FullScreenIntentGate
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.ui.components.CallActionButton
import cz.cvut.fit.calltracker.features.telecom.ui.components.CallerHeader
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import cz.cvut.fit.calltracker.features.telecom.session.CallStatus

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
            val fsiAllowed = FullScreenIntentGate.canUse(this@IncomingCallActivity)

            LaunchedEffect(state.status) {
                if (state.status != CallStatus.Ringing) {
                    finish()
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CallerHeader(
                            title = state.title,
                            subtitle = state.subtitle,
                            statusLabel = state.statusLabel
                        )

                        Spacer(Modifier.height(28.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CallActionButton(
                                text = "Decline",
                                onClick = {
                                    callController.decline()
                                    callNotification.cancelIncoming()
                                    finishAndRemoveTask()
                                },
                                outlined = true,
                                modifier = Modifier.weight(1f)
                            )

                            CallActionButton(
                                text = "Answer",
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
                                                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                                            )
                                        }
                                    )

                                    finish()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!fsiAllowed) {
                            Spacer(Modifier.height(20.dp))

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
}