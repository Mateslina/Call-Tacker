package cz.cvut.fit.calltracker.features.telecom.audio

interface CallAudioController {
    fun setMuted(muted: Boolean)
    fun setSpeakerOn(enabled: Boolean)
    fun isMuted(): Boolean
    fun isSpeakerOn(): Boolean

    fun getCurrentRoute(): AudioRouteOption?
    fun getAvailableRoutes(): List<AudioRouteOption>
    fun routeTo(route: AudioRouteType)
}