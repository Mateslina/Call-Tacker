package cz.jagu.calltracker.features.timetracking.matcher

import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment

data class PhoneNumberMapping(
    val normalizedNumber: String? = null,
    val contactLookupKey: String? = null,
    val projectId: String?,
    val tagIds: List<String>,
    val billable: Boolean,
    val integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
    val suppressIntegrationAutoMapping: Boolean = false
)