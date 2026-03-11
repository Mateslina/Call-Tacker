package cz.cvut.fit.calltracker.features.telecom.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

private data class KeypadDigit(
    val digit: Char,
    val letters: String = ""
)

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
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    DtmfKey(
                        digit = key.digit,
                        letters = key.letters,
                        onDown = { onDigitDown(key.digit) },
                        onUp = onDigitUp,
                        modifier = Modifier.weight(1f)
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
    onUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = {},
        modifier = modifier
            .sizeIn(minHeight = 60.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onDown()
                    waitForUpOrCancellation()
                    onUp()
                }
            }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 2.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = digit.toString(),
                style = MaterialTheme.typography.titleLarge
            )
            if (letters.isNotBlank()) {
                Text(
                    text = letters,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}