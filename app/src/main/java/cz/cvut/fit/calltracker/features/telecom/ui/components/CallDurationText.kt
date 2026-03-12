package cz.cvut.fit.calltracker.features.telecom.ui.components

import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

@Composable
fun CallDurationText(
    connectedAtElapsedRealtime: Long?,
    showHoursWhenZero: Boolean = false,
    color: Color = Color.White
) {
    var elapsedSeconds by remember(connectedAtElapsedRealtime) {
        mutableLongStateOf(0L)
    }

    LaunchedEffect(connectedAtElapsedRealtime) {
        if (connectedAtElapsedRealtime == null) {
            elapsedSeconds = 0L
            return@LaunchedEffect
        }

        while (true) {
            elapsedSeconds =
                ((SystemClock.elapsedRealtime() - connectedAtElapsedRealtime) / 1000L)
                    .coerceAtLeast(0L)
            delay(1000L)
        }
    }

    Text(
        text = formatDuration(
            totalSeconds = elapsedSeconds,
            showHoursWhenZero = showHoursWhenZero
        ),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Medium,
        color = color
    )
}

private fun formatDuration(
    totalSeconds: Long,
    showHoursWhenZero: Boolean
): String {
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L

    return when {
        hours > 0L || showHoursWhenZero -> {
            "%02d:%02d:%02d".format(hours, minutes, seconds)
        }
        else -> {
            "%02d:%02d".format(minutes, seconds)
        }
    }
}