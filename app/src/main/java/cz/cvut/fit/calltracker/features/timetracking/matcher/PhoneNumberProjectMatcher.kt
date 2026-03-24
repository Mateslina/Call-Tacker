package cz.cvut.fit.calltracker.features.timetracking.matcher

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhoneNumberProjectMatcher @Inject constructor(
    private val store: PhoneNumberMappingStore
) {

    fun resolveForNumber(number: String?): PhoneNumberMapping? {
        val normalized = PhoneNumberNormalizer.normalize(number)
        return store.getMapping(normalized)
    }

    fun saveMapping(
        number: String?,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean
    ) {
        val normalized = PhoneNumberNormalizer.normalize(number) ?: return

        store.saveMapping(
            PhoneNumberMapping(
                normalizedNumber = normalized,
                projectId = projectId,
                tagIds = tagIds,
                billable = billable
            )
        )
    }
}