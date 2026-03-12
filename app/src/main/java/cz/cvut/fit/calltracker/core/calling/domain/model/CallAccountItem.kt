package cz.cvut.fit.calltracker.core.calling.domain.model

import android.telecom.PhoneAccountHandle

data class CallAccountItem(
    val handle: PhoneAccountHandle,
    val label: String,
    val address: String? = null
)