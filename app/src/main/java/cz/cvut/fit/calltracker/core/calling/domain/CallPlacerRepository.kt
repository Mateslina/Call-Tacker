package cz.cvut.fit.calltracker.core.calling.domain

import android.telecom.PhoneAccountHandle
import cz.cvut.fit.calltracker.core.calling.domain.model.CallAccountItem
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall

interface CallPlacerRepository {
    fun getCallAccounts(): List<CallAccountItem>
    fun prepareCall(number: String): PreparedCall
    fun placeCall(number: String, accountHandle: PhoneAccountHandle? = null)
}