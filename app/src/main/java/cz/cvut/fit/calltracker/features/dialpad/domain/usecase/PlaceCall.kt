package cz.cvut.fit.calltracker.features.dialpad.domain.usecase

import cz.cvut.fit.calltracker.features.dialpad.domain.CallPlacerRepository
import javax.inject.Inject

class PlaceCall @Inject constructor(
    private val repo: CallPlacerRepository
) {
    operator fun invoke(number: String) {
        repo.placeCall(number)
    }
}