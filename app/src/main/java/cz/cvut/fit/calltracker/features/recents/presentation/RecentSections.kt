package cz.cvut.fit.calltracker.features.recents.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

data class RecentSection(
    val title: String,
    val items: List<GroupedRecentCall>
)

data class GroupedRecentCall(
    val primaryEntry: CallLogEntry,
    val entries: List<CallLogEntry>,
    val dayKey: String,
    val identityKey: String
) {
    val key: String = "${dayKey}_$identityKey"
    val count: Int = entries.size
    val totalDurationSeconds: Long = entries.sumOf { it.durationSeconds }
    val hasMixedTypes: Boolean = entries.map { it.type }.distinct().size > 1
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

internal fun buildRecentSections(items: List<CallLogEntry>): List<RecentSection> {
    val today = Calendar.getInstance()
    val todayYear = today.get(Calendar.YEAR)
    val todayDay = today.get(Calendar.DAY_OF_YEAR)

    val yesterday = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val yesterdayYear = yesterday.get(Calendar.YEAR)
    val yesterdayDay = yesterday.get(Calendar.DAY_OF_YEAR)

    val todayItems = ArrayList<CallLogEntry>()
    val yesterdayItems = ArrayList<CallLogEntry>()
    val earlierItems = ArrayList<CallLogEntry>()

    items.forEach { item ->
        val cal = Calendar.getInstance().apply { timeInMillis = item.dateMillis }
        val year = cal.get(Calendar.YEAR)
        val day = cal.get(Calendar.DAY_OF_YEAR)

        when {
            year == todayYear && day == todayDay -> todayItems.add(item)
            year == yesterdayYear && day == yesterdayDay -> yesterdayItems.add(item)
            else -> earlierItems.add(item)
        }
    }

    val sections = ArrayList<RecentSection>(3)

    if (todayItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Today",
                items = groupRecentCallsByDayAndIdentity(todayItems)
            )
        )
    }

    if (yesterdayItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Yesterday",
                items = groupRecentCallsByDayAndIdentity(yesterdayItems)
            )
        )
    }

    if (earlierItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Earlier",
                items = groupRecentCallsByDayAndIdentity(earlierItems)
            )
        )
    }

    return sections
}

internal fun groupRecentCallsByDayAndIdentity(items: List<CallLogEntry>): List<GroupedRecentCall> {
    if (items.isEmpty()) return emptyList()

    val groups = LinkedHashMap<String, MutableList<CallLogEntry>>()
    val metadata = LinkedHashMap<String, Pair<String, String>>()

    items.forEach { entry ->
        val dayKey = buildDayKey(entry.dateMillis)
        val identityKey = buildIdentityKey(entry)
        val key = "$dayKey|$identityKey"

        groups.getOrPut(key) { mutableListOf() }.add(entry)
        metadata.putIfAbsent(key, dayKey to identityKey)
    }

    return groups.map { (key, entries) ->
        val (dayKey, identityKey) = metadata.getValue(key)
        GroupedRecentCall(
            primaryEntry = entries.first(),
            entries = entries.toList(),
            dayKey = dayKey,
            identityKey = identityKey
        )
    }
}

private fun buildDayKey(dateMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val day = cal.get(Calendar.DAY_OF_MONTH)
    return "%04d-%02d-%02d".format(year, month, day)
}

private fun buildIdentityKey(entry: CallLogEntry): String =
    normalizePhoneNumber(entry.number)

internal fun normalizePhoneNumber(number: String): String {
    val digits = number.filter { it.isDigit() }

    return when {
        digits.length == 12 && digits.startsWith("420") -> digits.drop(3)
        digits.length == 9 -> digits
        else -> digits
    }
}

internal fun formatPhoneNumberForDisplay(number: String): String {
    val normalized = normalizePhoneNumber(number)

    return when {
        normalized.length == 9 -> normalized.chunked(3).joinToString(" ")
        number.isBlank() -> ""
        else -> {
            val compact = number
                .replace("(", "")
                .replace(")", "")
                .replace("-", "")
                .replace("  ", " ")
                .trim()

            val hasPlus = compact.startsWith("+")
            val digits = compact.filter { it.isDigit() }

            if (hasPlus && digits.length > 3) {
                val country = digits.take(digits.length - 9)
                val local = digits.takeLast(9)
                if (local.length == 9) {
                    "+$country ${local.chunked(3).joinToString(" ")}"
                } else {
                    compact
                }
            } else {
                compact
            }
        }
    }
}

internal fun normalizePhoneForSearch(value: String): String =
    value.filter { it.isDigit() }

internal fun normalizeTextForSearch(value: String): String {
    if (value.isBlank()) return ""

    val normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")

    return normalized.lowercase(Locale.getDefault()).trim()
}