package cz.cvut.fit.calltracker.core.calling.domain.usecase

import android.telecom.PhoneAccountHandle
import cz.cvut.fit.calltracker.core.calling.domain.CallPlacerRepository
import javax.inject.Inject

class PlaceCallWithAccount @Inject constructor(
    private val repo: CallPlacerRepository
) {
    operator fun invoke(number: String, accountHandle: PhoneAccountHandle? = null) {
        repo.placeCall(number, accountHandle)
    }
}