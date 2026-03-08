package cz.cvut.fit.calltracker.core.telecom.events

import kotlinx.coroutines.flow.SharedFlow

interface CallEventBus {

    val events: SharedFlow<CallEvent>

    suspend fun emit(event: CallEvent)
}