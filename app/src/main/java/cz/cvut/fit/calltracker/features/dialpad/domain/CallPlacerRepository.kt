package cz.cvut.fit.calltracker.features.dialpad.domain

interface CallPlacerRepository {
    fun placeCall(number: String)
}