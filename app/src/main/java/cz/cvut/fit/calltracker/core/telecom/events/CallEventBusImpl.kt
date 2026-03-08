package cz.cvut.fit.calltracker.core.telecom.events

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallEventBusImpl @Inject constructor() : CallEventBus {
    private val _events = MutableSharedFlow<CallEvent>(
        replay = 0,
        extraBufferCapacity = 64
    )

    override val events: SharedFlow<CallEvent> = _events

    override suspend fun emit(event: CallEvent) {
        _events.emit(event)
    }
}