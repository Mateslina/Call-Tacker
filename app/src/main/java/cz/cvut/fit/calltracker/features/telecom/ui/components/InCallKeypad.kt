package cz.cvut.fit.calltracker.features.telecom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class KeypadDigit(
    val digit: Char,
    val letters: String = ""
)

private val KeySize = 76.dp
private val KeyRowSpacing = 10.dp
private val KeyColumnSpacing = 10.dp

@Composable
fun InCallKeypad(
    onDigitDown: (Char) -> Unit,
    onDigitUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        listOf(
            KeypadDigit('1'),
            KeypadDigit('2', "ABC"),
            KeypadDigit('3', "DEF")
        ),
        listOf(
            KeypadDigit('4', "GHI"),
            KeypadDigit('5', "JKL"),
            KeypadDigit('6', "MNO")
        ),
        listOf(
            KeypadDigit('7', "PQRS"),
            KeypadDigit('8', "TUV"),
            KeypadDigit('9', "WXYZ")
        ),
        listOf(
            KeypadDigit('*'),
            KeypadDigit('0', "+"),
            KeypadDigit('#')
        )
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(KeyColumnSpacing),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(KeyRowSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    DtmfKey(
                        digit = key.digit,
                        letters = key.letters,
                        onDown = { onDigitDown(key.digit) },
                        onUp = onDigitUp
                    )
                }
            }
        }
    }
}

@Composable
private fun DtmfKey(
    digit: Char,
    letters: String,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(KeySize)
            .background(
                color = Color(0xFF232323),
                shape = CircleShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onDown()
                    waitForUpOrCancellation()
                    onUp()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = digit.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )

            if (letters.isNotBlank()) {
                Text(
                    text = letters,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB8B8B8)
                )
            }
        }
    }
}