package cz.cvut.fit.calltracker.features.timetracking

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTimeTrackingInitializer @Inject constructor(
    private val coordinator: CallTimeTrackingCoordinator
) {
    fun init() {
        coordinator.start()
    }
}