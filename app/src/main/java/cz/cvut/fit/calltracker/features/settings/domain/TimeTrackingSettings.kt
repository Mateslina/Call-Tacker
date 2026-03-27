package cz.cvut.fit.calltracker.features.settings.domain

import cz.cvut.fit.calltracker.features.settings.data.TimeTrackingSettingsStore
import javax.inject.Inject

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

    fun isAutomaticCallSyncEnabled(): Boolean = store.isAutomaticCallSyncEnabled()

    fun setAutomaticCallSyncEnabled(enabled: Boolean) {
        store.setAutomaticCallSyncEnabled(enabled)
    }
}