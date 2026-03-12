package cz.cvut.fit.calltracker.features.telecom.session

import android.telecom.Call
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

class CallRegistry {

    private val calls = LinkedHashMap<String, Call>()

    private val _callsFlow = MutableStateFlow<Map<String, Call>>(emptyMap())
    val callsFlow: StateFlow<Map<String, Call>> = _callsFlow

    fun addCall(call: Call): String {
        val id = UUID.randomUUID().toString()
        calls[id] = call
        emit()
        return id
    }

    fun removeCall(call: Call) {
        val entry = calls.entries.firstOrNull { it.value == call } ?: return
        calls.remove(entry.key)
        emit()
    }

    fun getCall(id: String): Call? = calls[id]

    fun getCallId(call: Call): String? {
        return calls.entries.firstOrNull { it.value == call }?.key
    }

    fun getCalls(): Map<String, Call> = calls

    private fun emit() {
        _callsFlow.value = calls.toMap()
    }
}