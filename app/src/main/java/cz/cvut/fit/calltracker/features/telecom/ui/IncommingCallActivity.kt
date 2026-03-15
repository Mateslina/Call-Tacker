package cz.cvut.fit.calltracker.features.telecom.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.CallUiState
import cz.cvut.fit.calltracker.features.telecom.ui.components.SwipeToAnswerControl
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class IncomingCallActivity : ComponentActivity() {

    companion object {
        @Volatile
        private var visibleInForeground: Boolean = false

        fun isVisibleInForeground(): Boolean = visibleInForeground
    }

    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callController: CallController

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

            LaunchedEffect(state.incomingCallId, state.primaryCallId, state.calls) {
                if (state.incomingCall == null) {
                    finish()

                    if (state.primaryCall != null) {
                        OngoingCallActivity.start(this@IncomingCallActivity)
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black
            ) {
                IncomingCallScreen(
                    state = state,
                    onAnswer = {
                        state.incomingCallId?.let { callController.answer(it) } ?: callController.answer()
                    },
                    onDecline = {
                        state.incomingCallId?.let { callController.decline(it) } ?: callController.decline()
                    }
                )
            }
        }
    }
}

@Composable
private fun IncomingCallScreen(
    state: CallUiState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val incomingCall = state.incomingCall

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        if (incomingCall == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No incoming call",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge
                )
            }
            return
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Incoming call",
                color = Color(0xFFBDBDBD),
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(24.dp))

            Box(
                modifier = Modifier
                    .size(120.dp)
                    .background(Color(0xFF1E1E1E), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = incomingInitials(incomingCall.title),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = incomingCall.title,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium
            )

            incomingCall.subtitle?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = it,
                    color = Color(0xFFBDBDBD),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = incomingCall.statusLabel,
                color = Color(0xFF9E9E9E),
                style = MaterialTheme.typography.bodyLarge
            )

            if (state.primaryCall != null && state.primaryCallId != state.incomingCallId) {
                Spacer(modifier = Modifier.height(24.dp))
                ActiveCallInfoCard(
                    title = state.primaryCall?.title ?: "Other call",
                    subtitle = state.primaryCall?.statusLabel ?: "In progress"
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            SwipeToAnswerControl(
                onAnswer = onAnswer,
                onDecline = onDecline,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ActiveCallInfoCard(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = Color(0xFF171717),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Another call is already active",
            color = Color(0xFFBDBDBD),
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = subtitle,
            color = Color(0xFF9E9E9E),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun incomingInitials(title: String): String {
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