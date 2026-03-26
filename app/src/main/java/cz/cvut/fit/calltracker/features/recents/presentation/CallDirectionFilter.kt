package cz.cvut.fit.calltracker.features.recents.presentation

enum class CallDirectionFilter(
    val label: String
) {
    ALL("All"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing")
}

enum class ExportStatusFilter(
    val label: String
) {
    ALL("All"),
    EXPORTED("Exported"),
    NOT_EXPORTED("Not exported")
}