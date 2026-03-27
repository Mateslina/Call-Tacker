package cz.cvut.fit.calltracker.features.timetracking.export

import android.util.Log
import cz.cvut.fit.calltracker.core.network.NetworkMonitor
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.features.timetracking.export.domain.CallExportRepository
import cz.cvut.fit.calltracker.features.timetracking.settings.TimeTrackingSettings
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
                if (!settings.isAutomaticCallSyncEnabled()) return@collectLatest
                if (!timesmithRepository.isLoggedIn()) return@collectLatest

                runCatching {
                    callExportRepository.processPendingExports()
                }.onSuccess { syncedCount ->
                    if (syncedCount > 0) {
                        Log.d(TAG, "Processed $syncedCount pending exports after reconnect")
                    }
                }.onFailure { throwable ->
                    Log.e(TAG, "Failed to process pending exports", throwable)
                }
            }
        }
    }

    private companion object {
        private const val TAG = "PendingExportsSync"
    }
}