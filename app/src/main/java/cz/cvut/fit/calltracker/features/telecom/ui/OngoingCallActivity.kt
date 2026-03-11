package cz.cvut.fit.calltracker.features.telecom.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.telecom.audio.CallAudioController
import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import cz.cvut.fit.calltracker.features.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.CallStatus
import cz.cvut.fit.calltracker.features.telecom.ui.components.CallActionButton
import cz.cvut.fit.calltracker.features.telecom.ui.components.CallDurationText
import cz.cvut.fit.calltracker.features.telecom.ui.components.CallerHeader
import cz.cvut.fit.calltracker.features.telecom.ui.components.InCallKeypad
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class OngoingCallActivity : ComponentActivity() {

    @Inject lateinit var callController: CallController
    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callNotification: CallNotification
    @Inject lateinit var callAudioController: CallAudioController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureCallWindow()

        setContent {
            val state by callSessionManager.state.collectAsState()
            val verticalScroll = rememberScrollState()
            val digitsScroll = rememberScrollState()
            var audioMenuExpanded by remember { mutableStateOf(false) }

            LaunchedEffect(state.status) {
                if (
                    state.status == CallStatus.Idle ||
                    state.status == CallStatus.Disconnected ||
                    state.status == CallStatus.Ringing
                ) {
                    finish()
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(verticalScroll)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CallerHeader(
                            title = state.title,
                            subtitle = state.subtitle,
                            statusLabel = when (state.status) {
                                CallStatus.Dialing -> "Calling"
                                CallStatus.Connecting -> "Ringing"
                                CallStatus.Active -> state.statusLabel
                                else -> state.statusLabel
                            }
                        )

                        Spacer(Modifier.height(18.dp))

                        if (state.status == CallStatus.Active || state.isOnHold) {
                            CallDurationText(
                                connectedAtElapsedRealtime = state.connectedAtElapsedRealtime
                            )
                        } else {
                            Text(
                                text = when (state.status) {
                                    CallStatus.Dialing -> "Dialing…"
                                    CallStatus.Connecting -> "Waiting for answer…"
                                    else -> ""
                                },
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }

                        if (state.enteredDigits.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(digitsScroll),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = state.enteredDigits,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            OutlinedButton(
                                onClick = { callSessionManager.clearEnteredDigits() }
                            ) {
                                Text("Clear digits")
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CallActionButton(
                                text = if (state.isMuted) "Muted" else "Mute",
                                onClick = {
                                    val newMuted = !state.isMuted
                                    callAudioController.setMuted(newMuted)
                                    callSessionManager.updateAudioState(
                                        isMuted = newMuted,
                                        isSpeakerOn = state.isSpeakerOn
                                    )
                                },
                                outlined = state.isMuted,
                                modifier = Modifier.weight(1f)
                            )

                            Box(modifier = Modifier.weight(1f)) {
                                CallActionButton(
                                    text = state.audioRouteLabel,
                                    onClick = {
                                        audioMenuExpanded = true
                                    },
                                    outlined = state.isSpeakerOn || state.isBluetoothActive,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                DropdownMenu(
                                    expanded = audioMenuExpanded,
                                    onDismissRequest = { audioMenuExpanded = false }
                                ) {
                                    state.availableAudioRoutes.forEach { route ->
                                        DropdownMenuItem(
                                            text = { Text(route.label) },
                                            onClick = {
                                                callAudioController.routeTo(route.type)
                                                audioMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CallActionButton(
                                text = if (state.isOnHold) "Resume" else "Hold",
                                onClick = {
                                    if (state.isOnHold) {
                                        callController.unhold()
                                    } else {
                                        callController.hold()
                                    }
                                },
                                outlined = state.isOnHold,
                                enabled = state.canHold,
                                modifier = Modifier.weight(1f)
                            )

                            CallActionButton(
                                text = if (state.isKeypadVisible) "Hide keypad" else "Keypad",
                                onClick = {
                                    callSessionManager.setKeypadVisible(!state.isKeypadVisible)
                                },
                                outlined = state.isKeypadVisible,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (state.canSwap || state.canMerge) {
                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.canSwap) {
                                    CallActionButton(
                                        text = "Swap",
                                        onClick = { callController.swapConference() },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (state.canMerge) {
                                    CallActionButton(
                                        text = "Merge",
                                        onClick = { callController.mergeConference() },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (state.isKeypadVisible) {
                            Spacer(Modifier.height(16.dp))

                            InCallKeypad(
                                onDigitDown = { digit ->
                                    callSessionManager.appendDtmfDigit(digit)
                                    callController.playDtmfTone(digit)
                                },
                                onDigitUp = {
                                    callController.stopDtmfTone()
                                }
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        CallActionButton(
                            text = if (state.status == CallStatus.Active) "Hang up" else "Cancel call",
                            onClick = {
                                callController.disconnect()
                                callNotification.cancelOngoing()
                                finishAndRemoveTask()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}