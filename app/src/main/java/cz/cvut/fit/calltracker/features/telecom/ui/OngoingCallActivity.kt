package cz.cvut.fit.calltracker.features.telecom.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteOption
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType
import cz.cvut.fit.calltracker.features.telecom.audio.CallAudioController
import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import cz.cvut.fit.calltracker.features.telecom.session.CallItemUiState
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.CallStatus
import cz.cvut.fit.calltracker.features.telecom.session.CallUiState
import cz.cvut.fit.calltracker.features.telecom.ui.components.CallDurationText
import cz.cvut.fit.calltracker.features.telecom.ui.components.InCallKeypad
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class OngoingCallActivity : ComponentActivity() {

    companion object {
        @Volatile
        private var visibleInForeground: Boolean = false

        fun isVisibleInForeground(): Boolean = visibleInForeground
    }

    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callController: CallController
    @Inject lateinit var callAudioController: CallAudioController

    override fun onStart() {
        super.onStart()
        visibleInForeground = true
    }

    override fun onStop() {
        visibleInForeground = false
        super.onStop()
    }

    override fun onDestroy() {
        visibleInForeground = false
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureCallWindow()

        setContent {
            val state by callSessionManager.state.collectAsState()

            LaunchedEffect(state.hasCall) {
                if (!state.hasCall) {
                    this@OngoingCallActivity.finish()
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black
            ) {
                OngoingCallScreen(
                    state = state,
                    onSelectCall = { callId ->
                        callSessionManager.selectCall(callId)
                    },
                    onSwitchToCall = { call ->
                        callSessionManager.selectCall(call.id)

                        if (state.calls.size == 2 && call.isOnHold) {
                            callController.unhold(call.id)
                        }
                    },
                    onHangUp = {
                        callController.disconnect()
                    },
                    onToggleHold = {
                        val displayCall =
                            state.selectedCall ?: state.primaryCall ?: state.calls.firstOrNull()

                        if (displayCall?.isOnHold == true) {
                            callController.unhold(displayCall.id)
                        } else {
                            callController.hold()
                        }
                    },
                    onToggleKeypad = {
                        val willShow = !state.isKeypadVisible
                        callSessionManager.setKeypadVisible(willShow)
                        if (!willShow) {
                            callSessionManager.clearEnteredDigits()
                        }
                    },
                    onToggleMute = {
                        val newMuted = !state.isMuted
                        callAudioController.setMuted(newMuted)
                        callSessionManager.updateAudioState(
                            isMuted = newMuted,
                            isSpeakerOn = state.isSpeakerOn
                        )
                    },
                    onDigitDown = { digit ->
                        callSessionManager.appendDtmfDigit(digit)
                        callController.playDtmfTone(digit)
                    },
                    onDigitUp = {
                        callController.stopDtmfTone()
                    },
                    onBackspaceDigit = {
                        val current = state.enteredDigits
                        if (current.isNotEmpty()) {
                            callSessionManager.clearEnteredDigits()
                            current.dropLast(1).forEach(callSessionManager::appendDtmfDigit)
                        }
                    },
                    onClearDigits = {
                        callSessionManager.clearEnteredDigits()
                    },
                    onSwap = {
                        callController.swapConference()
                    },
                    onMerge = {
                        callController.mergeConference()
                    },
                    onRouteSelected = { route ->
                        callAudioController.routeTo(route.type)
                        callSessionManager.updateAvailableAudioRoutes(
                            currentRoute = route,
                            availableRoutes = state.availableAudioRoutes
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OngoingCallScreen(
    state: CallUiState,
    onSelectCall: (String) -> Unit,
    onSwitchToCall: (CallItemUiState) -> Unit,
    onHangUp: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleKeypad: () -> Unit,
    onToggleMute: () -> Unit,
    onDigitDown: (Char) -> Unit,
    onDigitUp: () -> Unit,
    onBackspaceDigit: () -> Unit,
    onClearDigits: () -> Unit,
    onSwap: () -> Unit,
    onMerge: () -> Unit,
    onRouteSelected: (AudioRouteOption) -> Unit
) {
    val displayCall = state.selectedCall ?: state.primaryCall ?: state.calls.firstOrNull()
    val visibleSecondaryCalls = state.calls.filter { it.id != displayCall?.id }
    val holdButtonEnabled = (displayCall?.isOnHold == true) || state.canHold

    if (state.isKeypadVisible) {
        FullscreenKeypadScreen(
            call = displayCall,
            enteredDigits = state.enteredDigits,
            onCloseKeypad = onToggleKeypad,
            onBackspaceDigit = onBackspaceDigit,
            onClearDigits = onClearDigits,
            onDigitDown = onDigitDown,
            onDigitUp = onDigitUp,
            onHangUp = onHangUp
        )
        return
    }

    var audioMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF171717),
                        Color(0xFF101010),
                        Color(0xFF000000)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (displayCall != null) {
                CallerHeroSection(
                    call = displayCall,
                    connectedAtElapsedRealtime = displayCall.connectedAtElapsedRealtime
                )
            } else {
                EmptyPrimaryCallCard()
            }
        }

        if (visibleSecondaryCalls.isNotEmpty()) {
            CallSwitchPanel(
                calls = visibleSecondaryCalls,
                selectedCallId = state.selectedCallId,
                autoSwitchOnClick = state.calls.size == 2,
                onSelectCall = onSelectCall,
                onSwitchToCall = onSwitchToCall
            )

            Spacer(modifier = Modifier.height(18.dp))
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ActionCircleButton(
                icon = Icons.Default.Mic,
                activeIcon = Icons.Default.MicOff,
                label = if (state.isMuted) "Muted" else "Mute",
                active = state.isMuted,
                onClick = onToggleMute
            )

            Box {
                ActionCircleButton(
                    icon = audioRouteIcon(state.currentAudioRoute?.type),
                    label = state.audioRouteLabel,
                    active = state.currentAudioRoute?.type == AudioRouteType.SPEAKER ||
                            state.currentAudioRoute?.type == AudioRouteType.BLUETOOTH,
                    onClick = { audioMenuExpanded = true }
                )

                DropdownMenu(
                    expanded = audioMenuExpanded,
                    onDismissRequest = { audioMenuExpanded = false }
                ) {
                    state.availableAudioRoutes.forEach { route ->
                        DropdownMenuItem(
                            text = { Text(route.label) },
                            onClick = {
                                onRouteSelected(route)
                                audioMenuExpanded = false
                            }
                        )
                    }
                }
            }

            ActionCircleButton(
                icon = Icons.Default.Dialpad,
                label = "Keypad",
                onClick = onToggleKeypad
            )

            ActionCircleButton(
                icon = if (displayCall?.isOnHold == true) {
                    Icons.Default.PlayCircle
                } else {
                    Icons.Default.PauseCircle
                },
                label = if (displayCall?.isOnHold == true) "Resume" else "Hold",
                active = displayCall?.isOnHold == true,
                enabled = holdButtonEnabled,
                onClick = onToggleHold
            )

            if (state.canSwap) {
                ActionCircleButton(
                    icon = Icons.Default.SwapCalls,
                    label = "Swap",
                    onClick = onSwap
                )
            }

            if (state.canMerge) {
                ActionCircleButton(
                    icon = Icons.Default.Merge,
                    label = "Merge",
                    onClick = onMerge
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        HangUpButton(onClick = onHangUp)
    }
}

@Composable
private fun CallSwitchPanel(
    calls: List<CallItemUiState>,
    selectedCallId: String?,
    autoSwitchOnClick: Boolean,
    onSelectCall: (String) -> Unit,
    onSwitchToCall: (CallItemUiState) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = if (calls.size == 1) "Other call" else "Other calls",
            color = Color(0xFFB8B8B8),
            style = MaterialTheme.typography.labelLarge
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (calls.size == 1) {
            val call = calls.first()
            WideCallSwitchCard(
                call = call,
                isSelected = call.id == selectedCallId,
                onClick = {
                    if (autoSwitchOnClick) onSwitchToCall(call) else onSelectCall(call.id)
                }
            )
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                calls.forEach { call ->
                    WideCallSwitchCard(
                        call = call,
                        isSelected = call.id == selectedCallId,
                        onClick = {
                            if (autoSwitchOnClick) onSwitchToCall(call) else onSelectCall(call.id)
                        },
                        modifier = Modifier.width(220.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WideCallSwitchCard(
    call: CallItemUiState,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = if (isSelected) Color(0xFF2A2A2A) else Color(0xFF171717)
    val badge = when {
        isSelected -> "Selected"
        call.isOnHold -> "Tap to switch"
        else -> "Tap to view"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = background,
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = if (isSelected) Color(0xFF9ED0FF) else Color(0xFF2C2C2C),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initialsFromTitle(call.title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = call.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val secondary = call.subtitle ?: call.number.orEmpty()
                if (secondary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = secondary,
                        color = Color(0xFFBDBDBD),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (call.isOnHold) "On hold • $badge" else "${call.statusLabel} • $badge",
                    color = if (call.isOnHold) Color(0xFFFFD166) else Color(0xFF9ED0FF),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun FullscreenKeypadScreen(
    call: CallItemUiState?,
    enteredDigits: String,
    onCloseKeypad: () -> Unit,
    onBackspaceDigit: () -> Unit,
    onClearDigits: () -> Unit,
    onDigitDown: (Char) -> Unit,
    onDigitUp: () -> Unit,
    onHangUp: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF101010),
                        Color(0xFF080808),
                        Color.Black
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = Color(0xFF1D1D1D),
                            shape = CircleShape
                        )
                        .clickable(onClick = onCloseKeypad),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close keypad",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            KeypadDisplay(
                call = call,
                enteredDigits = enteredDigits
            )

            Spacer(modifier = Modifier.height(20.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                InCallKeypad(
                    onDigitDown = onDigitDown,
                    onDigitUp = onDigitUp,
                    modifier = Modifier.widthIn(max = 276.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            FullscreenKeypadBottomBar(
                hasDigits = enteredDigits.isNotEmpty(),
                onBackspaceDigit = onBackspaceDigit,
                onClearDigits = onClearDigits,
                onHangUp = onHangUp
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun KeypadDisplay(
    call: CallItemUiState?,
    enteredDigits: String
) {
    val showDigits = enteredDigits.isNotBlank()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            if (showDigits) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = enteredDigits,
                        color = Color.White,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = call?.title ?: "Unknown caller",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val secondary = call?.subtitle ?: call?.number.orEmpty()
                    if (secondary.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = secondary,
                            color = Color(0xFFC9C9C9),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallerHeroSection(
    call: CallItemUiState,
    connectedAtElapsedRealtime: Long?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .background(
                    color = Color(0xFF242424),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsFromTitle(call.title),
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = call.title,
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (!call.subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = call.subtitle!!,
                color = Color(0xFFC7C7C7),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = callStatusLabel(call),
            color = Color(0xFF9ED0FF),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )

        if (call.status == CallStatus.Active || call.isOnHold) {
            Spacer(modifier = Modifier.height(8.dp))
            CallDurationText(
                connectedAtElapsedRealtime = connectedAtElapsedRealtime,
                color = Color(0xFFF4F4F4)
            )
        }
    }
}

@Composable
private fun HangUpButton(
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(
                    color = Color(0xFFE53935),
                    shape = CircleShape
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CallEnd,
                contentDescription = "Hang up",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullscreenKeypadBottomBar(
    hasDigits: Boolean,
    onBackspaceDigit: () -> Unit,
    onClearDigits: () -> Unit,
    onHangUp: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(76.dp)
                .background(
                    color = Color(0xFFE53935),
                    shape = CircleShape
                )
                .clickable(onClick = onHangUp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CallEnd,
                contentDescription = "Hang up",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        if (hasDigits) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(58.dp)
                    .background(
                        color = Color(0xFF1D1D1D),
                        shape = CircleShape
                    )
                    .combinedClickable(
                        onClick = onBackspaceDigit,
                        onLongClick = onClearDigits
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Backspace,
                    contentDescription = "Delete digit",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyPrimaryCallCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = Color(0xFF171717),
                shape = RoundedCornerShape(26.dp)
            )
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "No active call",
            color = Color.White,
            style = MaterialTheme.typography.titleLarge
        )
    }
}

@Composable
private fun ActionCircleButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    activeIcon: ImageVector? = null
) {
    val shownIcon = if (active && activeIcon != null) activeIcon else icon

    val containerColor = when {
        !enabled -> Color(0xFF121212)
        active -> Color(0xFF2B2B2B)
        else -> Color(0xFF1D1D1D)
    }

    val contentColor = when {
        !enabled -> Color(0xFF666666)
        active -> Color.White
        else -> Color(0xFFEAEAEA)
    }

    Column(
        modifier = modifier.width(84.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(
                    color = containerColor,
                    shape = CircleShape
                )
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = shownIcon,
                contentDescription = null,
                tint = contentColor
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

private fun audioRouteIcon(type: AudioRouteType?): ImageVector {
    return when (type) {
        AudioRouteType.BLUETOOTH -> Icons.Default.BluetoothAudio
        AudioRouteType.SPEAKER -> Icons.Default.VolumeUp
        AudioRouteType.WIRED_HEADSET,
        AudioRouteType.EARPIECE -> Icons.Default.PhoneInTalk
        else -> Icons.Default.GraphicEq
    }
}

private fun callStatusLabel(call: CallItemUiState): String {
    return when {
        call.isOnHold -> "On hold"
        call.status == CallStatus.Dialing -> "Calling…"
        call.status == CallStatus.Connecting -> "Connecting…"
        call.status == CallStatus.Active -> "Call in progress"
        else -> call.statusLabel
    }
}

private fun initialsFromTitle(title: String): String {
    val words = title
        .trim()
        .split("\\s+".toRegex())
        .filter { it.isNotBlank() }

    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words.first().take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}