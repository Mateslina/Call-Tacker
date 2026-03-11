package cz.cvut.fit.calltracker.features.telecom.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun CallActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    enabled: Boolean = true
) {
    val content: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text)
        }
    }

    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.sizeIn(minWidth = 96.dp, minHeight = 48.dp),
            enabled = enabled
        ) {
            content()
        }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier.sizeIn(minWidth = 96.dp, minHeight = 48.dp),
            enabled = enabled
        ) {
            content()
        }
    }
}