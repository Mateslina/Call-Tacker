package cz.cvut.fit.calltracker.features.settings.domain

fun formatTimeEntryIdentity(
    mode: TimeEntryTitleMode,
    displayName: String?,
    number: String?
): String? {
    val safeName = displayName?.trim().orEmpty()
    val safeNumber = number?.trim().orEmpty()

    return when (mode) {
        TimeEntryTitleMode.CONTACT_NAME -> {
            safeName.ifBlank { safeNumber.ifBlank { null } }
        }

        TimeEntryTitleMode.PHONE_NUMBER -> {
            safeNumber.ifBlank { safeName.ifBlank { null } }
        }

        TimeEntryTitleMode.BOTH -> {
            when {
                safeName.isNotBlank() && safeNumber.isNotBlank() -> "$safeName · $safeNumber"
                safeName.isNotBlank() -> safeName
                safeNumber.isNotBlank() -> safeNumber
                else -> null
            }
        }
    }
}