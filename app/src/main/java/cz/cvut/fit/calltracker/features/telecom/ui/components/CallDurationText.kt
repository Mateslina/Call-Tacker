package cz.cvut.fit.calltracker.features.telecom.ui.components

import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.delay

@Composable
fun CallDurationText(
    connectedAtElapsedRealtime: Long?
) {
    var seconds by remember(connectedAtElapsedRealtime) { mutableLongStateOf(0L) }

    LaunchedEffect(connectedAtElapsedRealtime) {
        if (connectedAtElapsedRealtime == null) {
            seconds = 0L
            return@LaunchedEffect
        }

        while (true) {
            seconds = (SystemClock.elapsedRealtime() - connectedAtElapsedRealtime) / 1000L
            delay(1000L)
        }
    }

    Text(
        text = formatDuration(seconds),
        style = MaterialTheme.typography.headlineSmall
    )
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}