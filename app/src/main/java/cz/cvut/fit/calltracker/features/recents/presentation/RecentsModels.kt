package cz.cvut.fit.calltracker.features.recents.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

internal data class RecentSection(
    val title: String,
    val items: List<GroupedRecentCall>
)

internal data class GroupedRecentCall(
    val primaryEntry: CallLogEntry,
    val entries: List<CallLogEntry>
) {
    val key: String =
        buildString {
            append(primaryEntry.id)
            append("_")
            append(primaryEntry.number)
            append("_")
            append(primaryEntry.type)
            append("_")
            append(entries.size)
        }

    val count: Int = entries.size
    val totalDurationSeconds: Long = entries.sumOf { it.durationSeconds }
}

internal enum class RecentCallKind {
    NORMAL,
    POSITIVE,
    NEGATIVE,
    NEUTRAL
}

internal data class RecentCallMeta(
    val label: String,
    val icon: ImageVector,
    val kind: RecentCallKind
)