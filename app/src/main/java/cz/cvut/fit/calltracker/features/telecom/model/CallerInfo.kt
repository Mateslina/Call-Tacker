package cz.cvut.fit.calltracker.features.telecom.model

data class CallerInfo(
    val rawNumber: String? = null,
    val formattedNumber: String? = null,
    val displayName: String? = null
) {
    val primaryLabel: String
        get() = displayName ?: formattedNumber ?: rawNumber ?: "Unknown"

    val secondaryLabel: String?
        get() = if (displayName != null) {
            formattedNumber ?: rawNumber
        } else {
            null
        }
}