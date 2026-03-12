package cz.cvut.fit.calltracker.features.telecom.session

import android.telecom.Call
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TelecomCallStore @Inject constructor() {

    private val idCounter = AtomicLong(0L)

    private val callsById = LinkedHashMap<String, Call>()
    private val idsByIdentity = HashMap<Int, String>()

    @Synchronized
    fun addOrGetId(call: Call): String {
        val identity = System.identityHashCode(call)
        idsByIdentity[identity]?.let { existingId ->
            if (callsById[existingId] === call) return existingId
        }

        val id = "call_${idCounter.incrementAndGet()}"
        callsById[id] = call
        idsByIdentity[identity] = id
        return id
    }

    @Synchronized
    fun remove(call: Call): String? {
        val identity = System.identityHashCode(call)
        val id = idsByIdentity.remove(identity) ?: return null
        callsById.remove(id)
        return id
    }

    @Synchronized
    fun getCall(id: String): Call? = callsById[id]

    @Synchronized
    fun getId(call: Call): String? {
        val identity = System.identityHashCode(call)
        val existingId = idsByIdentity[identity] ?: return null
        return if (callsById[existingId] === call) existingId else null
    }

    @Synchronized
    fun hasAnyCall(): Boolean = callsById.isNotEmpty()
}