package cz.cvut.fit.calltracker.features.recents.domain.model

data class CallLogEntry(
    val id: String,
    val number: String,
    val displayName: String? = null,
    val type: Int,
    val dateMillis: Long,
    val durationSeconds: Long
)