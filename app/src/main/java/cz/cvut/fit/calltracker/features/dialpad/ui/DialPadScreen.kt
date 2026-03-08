package cz.cvut.fit.calltracker.features.dialpad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun DialPadScreen(
    contentPadding: PaddingValues,
    number: String,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCallClicked: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(text = number.ifBlank { "Enter number" })

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBackspace) { Text("⌫") }
            Button(onClick = onClear) { Text("Clear") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("1") }) { Text("1") }
            Button(onClick = { onDigit("2") }) { Text("2") }
            Button(onClick = { onDigit("3") }) { Text("3") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("4") }) { Text("4") }
            Button(onClick = { onDigit("5") }) { Text("5") }
            Button(onClick = { onDigit("6") }) { Text("6") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("7") }) { Text("7") }
            Button(onClick = { onDigit("8") }) { Text("8") }
            Button(onClick = { onDigit("9") }) { Text("9") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("*") }) { Text("*") }
            Button(onClick = { onDigit("0") }) { Text("0") }
            Button(onClick = { onDigit("#") }) { Text("#") }
        }

        Button(
            enabled = number.isNotBlank(),
            onClick = onCallClicked
        ) {
            Text("Call")
        }
    }
}