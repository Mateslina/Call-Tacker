package cz.cvut.fit.calltracker.features.telecom.audio

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallAudioControllerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telecomServiceBridge: TelecomServiceBridge
) : CallAudioController {

    private val audioManager: AudioManager
        get() = context.getSystemService(AudioManager::class.java)

    private val endpointExecutor = Executors.newSingleThreadExecutor()

    override fun setMuted(muted: Boolean) {
        val service = telecomServiceBridge.currentService()
        if (service != null) {
            service.setMuted(muted)
        } else {
            @Suppress("DEPRECATION")
            run {
                audioManager.isMicrophoneMute = muted
            }
        }
    }

    override fun setSpeakerOn(enabled: Boolean) {
        routeTo(if (enabled) AudioRouteType.SPEAKER else AudioRouteType.EARPIECE)
    }

    override fun isMuted(): Boolean {
        val service = telecomServiceBridge.currentService()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && service != null) {
            service.currentCallEndpoint.let { false } // mute is delivered separately in your session state
        } else {
            service?.callAudioState?.isMuted ?: audioManager.isMicrophoneMute
        }
    }

    override fun isSpeakerOn(): Boolean {
        return getCurrentRoute()?.type == AudioRouteType.SPEAKER
    }

    override fun getCurrentRoute(): AudioRouteOption? {
        val service = telecomServiceBridge.currentService()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && service != null) {
            telecomServiceBridge.getCurrentCallEndpoint()?.toAudioRouteOption()
        } else {
            service?.callAudioState?.let { audioState ->
                mapLegacyCurrentRoute(audioState.route)
            }
        }
    }

    override fun getAvailableRoutes(): List<AudioRouteOption> {
        val service = telecomServiceBridge.currentService()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && service != null) {
            telecomServiceBridge
                .getAvailableCallEndpoints()
                .map { it.toAudioRouteOption() }
                .distinctBy { it.id }
        } else {
            val audioState = service?.callAudioState ?: return emptyList()
            mapLegacySupportedRoutes(audioState.supportedRouteMask)
        }
    }

    override fun routeTo(route: AudioRouteType) {
        val service = telecomServiceBridge.currentService() ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val target = telecomServiceBridge
                .getAvailableCallEndpoints()
                .firstOrNull { endpoint -> endpoint.toAudioRouteType() == route }
                ?: return

            service.requestCallEndpointChange(
                target,
                endpointExecutor
            ) { /* ignore for now */ }
        } else {
            @Suppress("DEPRECATION")
            when (route) {
                AudioRouteType.SPEAKER -> service.setAudioRoute(CallAudioState.ROUTE_SPEAKER)
                AudioRouteType.BLUETOOTH -> service.setAudioRoute(CallAudioState.ROUTE_BLUETOOTH)
                AudioRouteType.WIRED_HEADSET -> service.setAudioRoute(CallAudioState.ROUTE_WIRED_HEADSET)
                AudioRouteType.EARPIECE -> service.setAudioRoute(CallAudioState.ROUTE_EARPIECE)
                AudioRouteType.STREAMING,
                AudioRouteType.UNKNOWN -> Unit
            }
        }
    }

    private fun mapLegacyCurrentRoute(route: Int): AudioRouteOption {
        val type = when (route) {
            CallAudioState.ROUTE_EARPIECE -> AudioRouteType.EARPIECE
            CallAudioState.ROUTE_SPEAKER -> AudioRouteType.SPEAKER
            CallAudioState.ROUTE_BLUETOOTH -> AudioRouteType.BLUETOOTH
            CallAudioState.ROUTE_WIRED_HEADSET -> AudioRouteType.WIRED_HEADSET
            else -> AudioRouteType.UNKNOWN
        }

        return AudioRouteOption(
            id = type.name,
            label = type.defaultLabel(),
            type = type
        )
    }

    private fun mapLegacySupportedRoutes(mask: Int): List<AudioRouteOption> {
        val routes = mutableListOf<AudioRouteOption>()

        if (mask and CallAudioState.ROUTE_EARPIECE == CallAudioState.ROUTE_EARPIECE) {
            routes += AudioRouteOption(
                id = AudioRouteType.EARPIECE.name,
                label = "Phone",
                type = AudioRouteType.EARPIECE
            )
        }

        if (mask and CallAudioState.ROUTE_WIRED_HEADSET == CallAudioState.ROUTE_WIRED_HEADSET) {
            routes += AudioRouteOption(
                id = AudioRouteType.WIRED_HEADSET.name,
                label = "Wired headset",
                type = AudioRouteType.WIRED_HEADSET
            )
        }

        if (mask and CallAudioState.ROUTE_BLUETOOTH == CallAudioState.ROUTE_BLUETOOTH) {
            routes += AudioRouteOption(
                id = AudioRouteType.BLUETOOTH.name,
                label = "Bluetooth",
                type = AudioRouteType.BLUETOOTH
            )
        }

        if (mask and CallAudioState.ROUTE_SPEAKER == CallAudioState.ROUTE_SPEAKER) {
            routes += AudioRouteOption(
                id = AudioRouteType.SPEAKER.name,
                label = "Speaker",
                type = AudioRouteType.SPEAKER
            )
        }

        return routes
    }

    private fun CallEndpoint.toAudioRouteOption(): AudioRouteOption {
        val type = toAudioRouteType()
        return AudioRouteOption(
            id = identifier.toString(),
            label = endpointName.toString(),
            type = type
        )
    }

    private fun CallEndpoint.toAudioRouteType(): AudioRouteType =
        when (endpointType) {
            CallEndpoint.TYPE_EARPIECE -> AudioRouteType.EARPIECE
            CallEndpoint.TYPE_SPEAKER -> AudioRouteType.SPEAKER
            CallEndpoint.TYPE_BLUETOOTH -> AudioRouteType.BLUETOOTH
            CallEndpoint.TYPE_WIRED_HEADSET -> AudioRouteType.WIRED_HEADSET
            CallEndpoint.TYPE_STREAMING -> AudioRouteType.STREAMING
            else -> AudioRouteType.UNKNOWN
        }

    private fun AudioRouteType.defaultLabel(): String =
        when (this) {
            AudioRouteType.EARPIECE -> "Phone"
            AudioRouteType.SPEAKER -> "Speaker"
            AudioRouteType.BLUETOOTH -> "Bluetooth"
            AudioRouteType.WIRED_HEADSET -> "Wired headset"
            AudioRouteType.STREAMING -> "Streaming"
            AudioRouteType.UNKNOWN -> "Unknown"
        }
}