package cz.cvut.fit.calltracker.features.settings.domain

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import cz.cvut.fit.calltracker.features.settings.data.TimeTrackingSettingsStore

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

    fun getAppThemeMode(): AppThemeMode = store.getAppThemeMode()

    fun setAppThemeMode(mode: AppThemeMode) {
        store.setAppThemeMode(mode)
    }

    fun observeAppThemeMode(): Flow<AppThemeMode> = store.observeAppThemeMode()

    fun getTimeEntryTitleMode(): TimeEntryTitleMode = store.getTimeEntryTitleMode()

    fun setTimeEntryTitleMode(mode: TimeEntryTitleMode) {
        store.setTimeEntryTitleMode(mode)
    }

    fun setTimesmithAccount(
        name: String?,
        email: String?
    ) {
        store.setTimesmithAccount(name = name, email = email)
    }

    fun getTimesmithUserName(): String? = store.getTimesmithUserName()

    fun getTimesmithUserEmail(): String? = store.getTimesmithUserEmail()

    fun clearTimesmithAccount() {
        store.clearTimesmithAccount()
    }
}