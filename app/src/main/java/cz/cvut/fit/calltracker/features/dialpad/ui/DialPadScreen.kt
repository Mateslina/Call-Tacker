package cz.cvut.fit.calltracker.features.dialpad.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val KEY_SIZE = 72

@Composable
fun DialPadScreen(
    contentPadding: PaddingValues,
    number: String,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCallClicked: () -> Unit
) {

    val haptics = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .navigationBarsPadding()
            .padding(horizontal = 28.dp)
    ) {

        Spacer(Modifier.height(80.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            contentAlignment = Alignment.Center
        ) {
            if (number.isNotBlank()) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        DialPadKeyRow(
            keys = listOf(
                DialKey("1", ""),
                DialKey("2", "ABC"),
                DialKey("3", "DEF")
            )
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDigit(it)
        }

        Spacer(Modifier.height(10.dp))

        DialPadKeyRow(
            keys = listOf(
                DialKey("4", "GHI"),
                DialKey("5", "JKL"),
                DialKey("6", "MNO")
            )
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDigit(it)
        }

        Spacer(Modifier.height(10.dp))

        DialPadKeyRow(
            keys = listOf(
                DialKey("7", "PQRS"),
                DialKey("8", "TUV"),
                DialKey("9", "WXYZ")
            )
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDigit(it)
        }

        Spacer(Modifier.height(10.dp))

        DialPadKeyRow(
            keys = listOf(
                DialKey("*", ""),
                DialKey("0", "+"),
                DialKey("#", "")
            )
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDigit(it)
        }

        Spacer(Modifier.height(14.dp))

        BottomActions(
            hasNumber = number.isNotBlank(),
            onCallClicked = onCallClicked,
            onBackspace = onBackspace,
            onClear = onClear
        )

        Spacer(Modifier.weight(1f))
    }
}

private data class DialKey(
    val value: String,
    val letters: String
)

@Composable
private fun DialPadKeyRow(
    keys: List<DialKey>,
    onDigit: (String) -> Unit
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        keys.forEach { key ->
            DialPadKeyButton(
                value = key.value,
                letters = key.letters,
                onClick = { onDigit(key.value) }
            )
        }
    }
}

@Composable
private fun DialPadKeyButton(
    value: String,
    letters: String,
    onClick: () -> Unit
) {

    Card(
        modifier = Modifier.size(KEY_SIZE.dp),
        onClick = onClick,
        shape = CircleShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold
                )

                if (letters.isNotBlank()) {
                    Text(
                        text = letters,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomActions(
    hasNumber: Boolean,
    onCallClicked: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
    ) {

        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .size(KEY_SIZE.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            onClick = onCallClicked
        ) {

            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Call"
                )
            }
        }

        if (hasNumber) {

            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(KEY_SIZE.dp)
                    .combinedClickable(
                        onClick = onBackspace,
                        onLongClick = onClear
                    ),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {

                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Backspace,
                        contentDescription = "Delete"
                    )
                }
            }
        }
    }
}