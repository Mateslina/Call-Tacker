package cz.cvut.fit.calltracker.features.timetracking

import cz.cvut.fit.calltracker.features.timetracking.export.PendingExportsSyncInitializer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTimeTrackingInitializer @Inject constructor(
    private val coordinator: CallTimeTrackingCoordinator,
    private val pendingExportsSyncInitializer: PendingExportsSyncInitializer
) {
    fun init() {
        coordinator.start()
        pendingExportsSyncInitializer.init()
    }
}