package cz.cvut.fit.calltracker.features.telecom.audio

import android.telecom.CallEndpoint
import android.telecom.InCallService
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TelecomServiceBridge @Inject constructor() {

    @Volatile
    private var inCallService: InCallService? = null

    @Volatile
    private var currentCallEndpoint: CallEndpoint? = null

    @Volatile
    private var availableCallEndpoints: List<CallEndpoint> = emptyList()

    fun attach(service: InCallService) {
        inCallService = service
    }

    fun detach(service: InCallService) {
        if (inCallService === service) {
            inCallService = null
            currentCallEndpoint = null
            availableCallEndpoints = emptyList()
        }
    }

    fun currentService(): InCallService? = inCallService

    fun setCurrentCallEndpoint(endpoint: CallEndpoint?) {
        currentCallEndpoint = endpoint
    }

    fun getCurrentCallEndpoint(): CallEndpoint? = currentCallEndpoint

    fun setAvailableCallEndpoints(endpoints: List<CallEndpoint>) {
        availableCallEndpoints = endpoints
    }

    fun getAvailableCallEndpoints(): List<CallEndpoint> = availableCallEndpoints
}