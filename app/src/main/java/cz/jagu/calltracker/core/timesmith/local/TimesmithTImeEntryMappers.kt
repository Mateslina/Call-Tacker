package cz.jagu.calltracker.core.timesmith.local

import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryTag

fun TimesmithTimeEntryWithTagsLocal.toDomain(): TimesmithTimeEntry {
    val tagIds = tags.map { it.id }

    return TimesmithTimeEntry(
        id = entry.id,
        description = entry.description,
        billable = entry.billable,
        startTime = entry.startTime,
        endTime = entry.endTime,
        duration = entry.duration,
        projectId = entry.projectId,
        tagIds = tagIds,
        timeEntryTags = tagIds.map {
            TimesmithTimeEntryTag(
                timeEntryId = entry.id,
                tagId = it,
                tag = null
            )
        },
        timeEntryLinksPayload = links.map { link ->
            link.toDomain()
        }
    )
}