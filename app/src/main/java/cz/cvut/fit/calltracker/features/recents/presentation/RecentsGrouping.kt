package cz.cvut.fit.calltracker.features.recents.presentation

import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import java.util.Calendar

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
                items = groupAdjacentRecentCalls(todayItems)
            )
        )
    }

    if (yesterdayItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Yesterday",
                items = groupAdjacentRecentCalls(yesterdayItems)
            )
        )
    }

    if (earlierItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Earlier",
                items = groupAdjacentRecentCalls(earlierItems)
            )
        )
    }

    return sections
}

internal fun groupAdjacentRecentCalls(items: List<CallLogEntry>): List<GroupedRecentCall> {
    if (items.isEmpty()) return emptyList()

    val grouped = ArrayList<GroupedRecentCall>()
    var currentGroup = mutableListOf(items.first())

    for (index in 1 until items.size) {
        val previous = currentGroup.last()
        val current = items[index]

        if (shouldGroupRecents(previous, current)) {
            currentGroup.add(current)
        } else {
            grouped.add(
                GroupedRecentCall(
                    primaryEntry = currentGroup.first(),
                    entries = currentGroup.toList()
                )
            )
            currentGroup = mutableListOf(current)
        }
    }

    grouped.add(
        GroupedRecentCall(
            primaryEntry = currentGroup.first(),
            entries = currentGroup.toList()
        )
    )

    return grouped
}

internal fun shouldGroupRecents(
    first: CallLogEntry,
    second: CallLogEntry
): Boolean {
    return normalizePhoneNumber(first.number) == normalizePhoneNumber(second.number) &&
            first.type == second.type
}

internal fun normalizePhoneNumber(number: String): String =
    number.filter { it.isDigit() || it == '+' }