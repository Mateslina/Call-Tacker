package cz.jagu.calltracker.features.timetracking.export

import cz.jagu.calltracker.core.network.NetworkMonitor
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.features.settings.domain.TimeTrackingSettings
import cz.jagu.calltracker.features.timetracking.export.domain.CallExportRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Singleton
class PendingExportsSyncInitializer @Inject constructor(
    private val networkMonitor: NetworkMonitor,
    private val timesmithRepository: TimesmithRepository,
    private val callExportRepository: CallExportRepository,
    private val settings: TimeTrackingSettings
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var started = false

    fun init() {
        if (started) return
        started = true

        scope.launch {
            networkMonitor.observeIsOnline().collectLatest { isOnline ->
                if (!isOnline) return@collectLatest
                if (!timesmithRepository.isLoggedIn()) return@collectLatest

                val automaticProcessingEnabled =
                    settings.isAutomaticCallTrackingEnabled() ||
                            settings.isAutomaticCallSyncEnabled()

                if (!automaticProcessingEnabled) return@collectLatest

                runCatching {
                    callExportRepository.processPendingExports()
                }
            }
        }
    }
}
