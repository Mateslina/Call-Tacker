package cz.cvut.fit.calltracker.core.calling.domain.model

import android.telecom.PhoneAccountHandle

sealed interface PreparedCall {
    data class Ready(
        val accountHandle: PhoneAccountHandle? = null
    ) : PreparedCall

    data class NeedsAccountSelection(
        val options: List<CallAccountItem>
    ) : PreparedCall

    data object Emergency : PreparedCall
}