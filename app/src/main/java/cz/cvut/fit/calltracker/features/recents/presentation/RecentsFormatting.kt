package cz.cvut.fit.calltracker.features.recents.presentation

import android.provider.CallLog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.Voicemail
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun recentCallMeta(type: Int): RecentCallMeta =
    when (type) {
        CallLog.Calls.OUTGOING_TYPE -> RecentCallMeta(
            label = "Outgoing",
            icon = Icons.Default.CallMade,
            kind = RecentCallKind.POSITIVE
        )

        CallLog.Calls.INCOMING_TYPE -> RecentCallMeta(
            label = "Incoming",
            icon = Icons.Default.CallReceived,
            kind = RecentCallKind.NORMAL
        )

        CallLog.Calls.MISSED_TYPE -> RecentCallMeta(
            label = "Missed",
            icon = Icons.Default.CallMissed,
            kind = RecentCallKind.NEGATIVE
        )

        CallLog.Calls.REJECTED_TYPE -> RecentCallMeta(
            label = "Rejected",
            icon = Icons.Default.CallEnd,
            kind = RecentCallKind.NEGATIVE
        )

        CallLog.Calls.BLOCKED_TYPE -> RecentCallMeta(
            label = "Blocked",
            icon = Icons.Default.PhoneDisabled,
            kind = RecentCallKind.NEGATIVE
        )

        CallLog.Calls.VOICEMAIL_TYPE -> RecentCallMeta(
            label = "Voicemail",
            icon = Icons.Default.Voicemail,
            kind = RecentCallKind.NEUTRAL
        )

        CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> RecentCallMeta(
            label = "Answered elsewhere",
            icon = Icons.Default.Phone,
            kind = RecentCallKind.NEUTRAL
        )

        else -> RecentCallMeta(
            label = "Other",
            icon = Icons.Default.Call,
            kind = RecentCallKind.NORMAL
        )
    }

internal fun durationLabel(
    type: Int,
    durationSeconds: Long,
    count: Int
): String {
    return when (type) {
        CallLog.Calls.MISSED_TYPE -> {
            if (count > 1) "$count missed calls" else "Not answered"
        }

        CallLog.Calls.REJECTED_TYPE -> {
            if (count > 1) "$count declined calls" else "Declined"
        }

        CallLog.Calls.BLOCKED_TYPE -> {
            if (count > 1) "$count blocked calls" else "Blocked by system"
        }

        else -> {
            val prefix = if (count > 1) "Total " else "Duration "
            prefix + formatDuration(durationSeconds)
        }
    }
}

internal fun sectionTitleForDate(dateMillis: Long): String {
    val now = Calendar.getInstance()
    val todayYear = now.get(Calendar.YEAR)
    val todayDay = now.get(Calendar.DAY_OF_YEAR)

    val yesterday = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val yesterdayYear = yesterday.get(Calendar.YEAR)
    val yesterdayDay = yesterday.get(Calendar.DAY_OF_YEAR)

    val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
    val year = cal.get(Calendar.YEAR)
    val day = cal.get(Calendar.DAY_OF_YEAR)

    return when {
        year == todayYear && day == todayDay -> "Today"
        year == yesterdayYear && day == yesterdayDay -> "Yesterday"
        else -> "Earlier"
    }
}

internal fun formatRecentDate(
    dateMillis: Long,
    sectionTitle: String
): String {
    val date = Date(dateMillis)

    return when (sectionTitle) {
        "Today" -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        "Yesterday" -> "Yesterday"
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(date)
    }
}

internal fun formatDuration(durationSeconds: Long): String {
    val hours = durationSeconds / 3600
    val minutes = (durationSeconds % 3600) / 60
    val seconds = durationSeconds % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}