package cz.cvut.fit.calltracker.core.calling.domain.usecase

import cz.cvut.fit.calltracker.core.calling.domain.CallPlacerRepository
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import javax.inject.Inject

class PrepareCall @Inject constructor(
    private val repo: CallPlacerRepository
) {
    operator fun invoke(number: String): PreparedCall = repo.prepareCall(number)
}