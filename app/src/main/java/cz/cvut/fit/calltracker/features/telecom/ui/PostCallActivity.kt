package cz.cvut.fit.calltracker.features.telecom.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Message
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.calling.domain.model.CallAccountItem
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PlaceCallWithAccount
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PrepareCall
import cz.cvut.fit.calltracker.core.calling.ui.SimPickerBottomSheet
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.EndedCallUiState
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay

@AndroidEntryPoint
class PostCallActivity : ComponentActivity() {

    companion object {
        @Volatile
        private var visibleInForeground: Boolean = false

        fun isVisibleInForeground(): Boolean = visibleInForeground

        fun start(context: Context) {
            val intent = Intent(context, PostCallActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            }
            context.startActivity(intent)
        }
    }

    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var prepareCall: PrepareCall
    @Inject lateinit var placeCallWithAccount: PlaceCallWithAccount

    private var pendingCallNumber: String? by mutableStateOf(null)
    private var showSimPicker by mutableStateOf(false)
    private var simOptions: List<CallAccountItem> by mutableStateOf(emptyList())

    private val requestCallPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                pendingCallNumber = null
                showSimPicker = false
                simOptions = emptyList()
                return@registerForActivityResult
            }

            continueCallbackFlow()
        }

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

        setContent {
            val state by callSessionManager.state.collectAsState()
            val endedCall = state.lastEndedCall

            LaunchedEffect(endedCall?.id, state.hasCall, showSimPicker) {
                if (state.hasCall || endedCall == null) {
                    finish()
                    return@LaunchedEffect
                }

                if (showSimPicker) return@LaunchedEffect

                delay(4000L)

                if (!state.hasCall && !showSimPicker) {
                    callSessionManager.dismissPostCall()
                    finish()
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black
            ) {
                if (endedCall != null && !state.hasCall) {
                    PostCallScreen(
                        endedCall = endedCall,
                        onCallBack = {
                            val number = endedCall.number?.trim()
                            if (number.isNullOrBlank()) {
                                callSessionManager.dismissPostCall()
                                finish()
                                return@PostCallScreen
                            }

                            pendingCallNumber = number
                            requestCallPermission.launch(Manifest.permission.CALL_PHONE)
                        },
                        onMessage = {
                            endedCall.number
                                ?.takeIf { it.isNotBlank() }
                                ?.let { number ->
                                    runCatching {
                                        startActivity(
                                            Intent(
                                                Intent.ACTION_SENDTO,
                                                Uri.parse("smsto:${Uri.encode(number)}")
                                            )
                                        )
                                    }
                                }

                            callSessionManager.dismissPostCall()
                            finish()
                        },
                        onClose = {
                            callSessionManager.dismissPostCall()
                            finish()
                        }
                    )

                    if (showSimPicker) {
                        SimPickerBottomSheet(
                            options = simOptions,
                            onDismiss = {
                                pendingCallNumber = null
                                showSimPicker = false
                                simOptions = emptyList()
                            },
                            onSelect = { account ->
                                val number = pendingCallNumber
                                pendingCallNumber = null
                                showSimPicker = false
                                simOptions = emptyList()

                                if (number.isNullOrBlank()) return@SimPickerBottomSheet

                                placeCallWithAccount(number, account.handle)
                                callSessionManager.dismissPostCall()
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }

    private fun continueCallbackFlow() {
        val number = pendingCallNumber?.takeIf { it.isNotBlank() } ?: return

        when (val prepared = prepareCall(number)) {
            is PreparedCall.Ready -> {
                pendingCallNumber = null
                showSimPicker = false
                simOptions = emptyList()
                placeCallWithAccount(number, prepared.accountHandle)
                callSessionManager.dismissPostCall()
                finish()
            }

            PreparedCall.Emergency -> {
                pendingCallNumber = null
                showSimPicker = false
                simOptions = emptyList()
                placeCallWithAccount(number, null)
                callSessionManager.dismissPostCall()
                finish()
            }

            is PreparedCall.NeedsAccountSelection -> {
                showSimPicker = true
                simOptions = prepared.options
            }
        }
    }
}

@Composable
private fun PostCallScreen(
    endedCall: EndedCallUiState,
    onCallBack: () -> Unit,
    onMessage: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF171717),
                        Color(0xFF101010),
                        Color.Black
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.size(28.dp))

        Box(
            modifier = Modifier
                .size(104.dp)
                .background(
                    color = Color(0xFF242424),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CallEnd,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.size(24.dp))

        Text(
            text = endedCall.summaryLabel,
            color = Color(0xFF9ED0FF),
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(modifier = Modifier.size(10.dp))

        Text(
            text = endedCall.title,
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )

        endedCall.subtitle?.takeIf { it.isNotBlank() }?.let {
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = it,
                color = Color(0xFFC9C9C9),
                style = MaterialTheme.typography.bodyLarge
            )
        }

        Spacer(modifier = Modifier.size(16.dp))

        Text(
            text = "Duration ${formatDuration(endedCall.durationSeconds)}",
            color = Color(0xFFEAEAEA),
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PostCallActionButton(
                icon = Icons.Default.Call,
                text = "Call back",
                onClick = onCallBack,
                modifier = Modifier.weight(1f),
                enabled = !endedCall.number.isNullOrBlank()
            )

            PostCallActionButton(
                icon = Icons.Default.Message,
                text = "Message",
                onClick = onMessage,
                modifier = Modifier.weight(1f),
                enabled = !endedCall.number.isNullOrBlank()
            )
        }

        Spacer(modifier = Modifier.size(14.dp))

        PostCallActionButton(
            icon = Icons.Default.Close,
            text = "Close",
            onClick = onClose,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PostCallActionButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val background = if (enabled) Color(0xFF1D1D1D) else Color(0xFF111111)
    val content = if (enabled) Color.White else Color(0xFF666666)

    Row(
        modifier = modifier
            .background(background, RoundedCornerShape(22.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content
        )

        Spacer(modifier = Modifier.size(10.dp))

        Text(
            text = text,
            color = content,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L

    return when {
        hours > 0L -> "%02d:%02d:%02d".format(hours, minutes, seconds)
        else -> "%02d:%02d".format(minutes, seconds)
    }
}