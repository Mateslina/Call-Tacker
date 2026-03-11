package cz.cvut.fit.calltracker.features.telecom.audio

data class AudioRouteOption(
    val id: String,
    val label: String,
    val type: AudioRouteType
)

enum class AudioRouteType {
    EARPIECE,
    SPEAKER,
    BLUETOOTH,
    WIRED_HEADSET,
    STREAMING,
    UNKNOWN
}