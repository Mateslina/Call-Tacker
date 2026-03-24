package cz.cvut.fit.calltracker.features.timetracking.settings

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimeTrackingSettings @Inject constructor(
    private val store: TimeTrackingSettingsStore
) {

    fun getDefaultProject(): String? = store.getDefaultProject()

    fun setDefaultProject(projectId: String?) {
        store.setDefaultProject(projectId)
    }

    fun getDefaultTags(): List<String> = store.getDefaultTags()

    fun setDefaultTags(tagIds: List<String>) {
        store.setDefaultTags(tagIds)
    }

    fun isDefaultBillable(): Boolean = store.getDefaultBillable()

    fun setDefaultBillable(billable: Boolean) {
        store.setDefaultBillable(billable)
    }
}