package cz.cvut.fit.calltracker.startup

import cz.cvut.fit.calltracker.features.timetracking.export.PendingExportsSyncInitializer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimeTrackingStartup @Inject constructor(
    private val pendingExportsSyncInitializer: PendingExportsSyncInitializer
) {
    fun init() {
        pendingExportsSyncInitializer.init()
    }
}
