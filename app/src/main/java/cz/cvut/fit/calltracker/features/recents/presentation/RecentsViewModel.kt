package cz.cvut.fit.calltracker.features.recents.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContactByPhoneNumber
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.domain.usecase.GetRecentCalls
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsSyncer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RecentsViewModel @Inject constructor(
    private val getRecentCalls: GetRecentCalls,
    private val getContactByPhoneNumber: GetContactByPhoneNumber,
    private val accessManager: AppAccessManager,
    private val exportedCallsStore: ExportedCallsStore,
    private val exportedCallsSyncer: ExportedCallsSyncer,
    private val timesmithRepository: TimesmithRepository
) : ViewModel() {

    companion object {
        private const val PAGE_SIZE = 100
        private const val SEARCH_DEBOUNCE_MS = 300L
        private const val CACHE_RECONCILE_DEBOUNCE_MS = 250L
    }

    private val _state = MutableStateFlow(RecentsUiState().withDerivedValues())
    val state: StateFlow<RecentsUiState> = _state

    private val _effects = Channel<RecentsUiEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var pendingOpenContactNumber: String? = null
    private var hasLoadedOnce = false
    private var searchJob: Job? = null
    private var syncJob: Job? = null
    private var cacheReconcileJob: Job? = null

    private var isTimesmithLoggedIn = false
    private var hasSyncedForCurrentLogin = false

    init {
        exportedCallsStore.observeExportedCallLogIds()
            .onEach { exportedIds ->
                updateState { it.copy(exportedCallLogIds = exportedIds) }
            }
            .launchIn(viewModelScope)

        timesmithRepository.observeTrackedTimeEntries()
            .onEach {
                if (!isTimesmithLoggedIn) return@onEach
                scheduleCacheReconciliation()
            }
            .launchIn(viewModelScope)
    }

    fun onEvent(event: RecentsUiEvent) {
        when (event) {
            RecentsUiEvent.ScreenOpened -> {
                syncAccessFlags()
                refreshExportedFlags()

                val access = accessManager.getState()

                if (!access.hasReadCallLog) {
                    clearForMissingReadCallLogPermission()
                } else {
                    updateState { it.copy(hasReadCallLogPermission = true) }

                    if (!hasLoadedOnce || _state.value.items.isEmpty()) {
                        loadInitial(
                            forceRefresh = false,
                            isPullRefresh = false,
                            syncExportedFromRemoteAfterLoad = isTimesmithLoggedIn
                        )
                    } else if (isTimesmithLoggedIn) {
                        scheduleCacheReconciliation()
                    }
                }

                if (isTimesmithLoggedIn && !hasSyncedForCurrentLogin && _state.value.items.isNotEmpty()) {
                    syncExportedCallsFromRemote(localCalls = _state.value.items)
                }
            }

            RecentsUiEvent.PullToRefreshRequested -> {
                val access = accessManager.getState()

                if (!access.hasReadCallLog) {
                    clearForMissingReadCallLogPermission()
                } else {
                    updateState { it.copy(hasReadCallLogPermission = true) }
                    loadInitial(
                        forceRefresh = true,
                        isPullRefresh = true,
                        syncExportedFromRemoteAfterLoad = isTimesmithLoggedIn
                    )
                }
            }

            is RecentsUiEvent.ReadCallLogPermissionResult -> {
                syncAccessFlags()

                if (!event.granted) {
                    clearForMissingReadCallLogPermission(
                        message = "Call history permission denied"
                    )
                    return
                }

                updateState { it.copy(hasReadCallLogPermission = true) }

                loadInitial(
                    forceRefresh = true,
                    isPullRefresh = false,
                    syncExportedFromRemoteAfterLoad = isTimesmithLoggedIn
                )
            }

            is RecentsUiEvent.OpenContactDetailRequested -> {
                val number = event.number.trim()
                if (number.isBlank()) {
                    updateState { it.copy(message = "Phone number not available") }
                    return
                }

                pendingOpenContactNumber = number

                if (accessManager.getState().hasReadContacts) {
                    onEvent(RecentsUiEvent.ReadContactsPermissionResult(true))
                } else {
                    requestPermission(AppPermission.ReadContacts)
                }
            }

            is RecentsUiEvent.ExportToTimesmithRequested -> {
                val entries = event.entries.filter { it.id.isNotBlank() && it.durationSeconds >= 1L }

                if (entries.isEmpty()) {
                    updateState { it.copy(message = "Recent entry not available") }
                    return
                }

                viewModelScope.launch {
                    _effects.send(RecentsUiEffect.OpenTimesmithExport(entries))
                }
            }

            is RecentsUiEvent.SearchQueryChanged -> {
                updateState { it.copy(searchQuery = event.query) }
                scheduleSearchLoadIfNeeded()
            }

            is RecentsUiEvent.DirectionFilterSelected -> {
                updateState { it.copy(directionFilter = event.filter) }
            }

            is RecentsUiEvent.ExportFilterSelected -> {
                updateState { it.copy(exportFilter = event.filter) }
            }

            is RecentsUiEvent.TimesmithLoginStateChanged -> {
                handleTimesmithLoginStateChanged(event.isLoggedIn)
            }

            RecentsUiEvent.ReachedListEnd -> {
                val current = _state.value
                if (
                    current.searchQuery.isBlank() &&
                    current.hasMoreToLoad &&
                    !current.isLoading &&
                    !current.isRefreshing &&
                    !current.isLoadingMore &&
                    !current.isSearchingAll
                ) {
                    loadNextPage()
                }
            }

            is RecentsUiEvent.ReadContactsPermissionResult -> {
                if (!event.granted) {
                    pendingOpenContactNumber = null
                    updateState { it.copy(message = "Contacts permission denied") }
                    return
                }

                openResolvedContact()
            }

            RecentsUiEvent.MessageShown -> {
                updateState { it.copy(message = null) }
            }
        }
    }

    private fun handleTimesmithLoginStateChanged(loggedIn: Boolean) {
        if (!loggedIn) {
            isTimesmithLoggedIn = false
            hasSyncedForCurrentLogin = false
            syncJob?.cancel()
            cacheReconcileJob?.cancel()
            updateState { it.copy(isSyncingExportedCalls = false) }
            return
        }

        val loginStateChanged = !isTimesmithLoggedIn
        isTimesmithLoggedIn = true

        if (loginStateChanged) {
            hasSyncedForCurrentLogin = false
        }

        scheduleCacheReconciliation()

        if (!hasSyncedForCurrentLogin) {
            syncExportedCallsFromRemote(localCalls = _state.value.items)
        }
    }

    private fun syncExportedCallsFromRemote(
        localCalls: List<CallLogEntry>? = null,
        showErrorMessage: Boolean = true
    ) {
        if (!isTimesmithLoggedIn) return
        if (syncJob?.isActive == true) return

        syncJob = viewModelScope.launch {
            updateState {
                it.copy(
                    isSyncingExportedCalls = true,
                    message = null
                )
            }

            try {
                exportedCallsSyncer.syncRecentExportedCalls(localCalls = localCalls)
                hasSyncedForCurrentLogin = true
                refreshExportedFlags()

                updateState { it.copy(isSyncingExportedCalls = false) }
            } catch (_: Exception) {
                updateState {
                    it.copy(
                        isSyncingExportedCalls = false,
                        message = if (showErrorMessage) {
                            "Failed to sync exported calls"
                        } else {
                            it.message
                        }
                    )
                }
            }
        }
    }

    private fun scheduleCacheReconciliation() {
        if (!isTimesmithLoggedIn) return
        if (!accessManager.getState().hasReadCallLog) return

        cacheReconcileJob?.cancel()
        cacheReconcileJob = viewModelScope.launch {
            delay(CACHE_RECONCILE_DEBOUNCE_MS)
            runCatching {
                val localCalls = _state.value.items.takeIf { it.isNotEmpty() }
                exportedCallsSyncer.reconcileRecentExportedCallsFromCache(localCalls = localCalls)
            }
            refreshExportedFlags()
        }
    }

    private fun scheduleSearchLoadIfNeeded() {
        searchJob?.cancel()

        val current = _state.value
        if (current.searchQuery.isBlank() || !current.hasMoreToLoad) {
            updateState { it.copy(isSearchingAll = false) }
            return
        }

        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)

            val snapshot = _state.value
            if (
                snapshot.searchQuery.isNotBlank() &&
                snapshot.hasMoreToLoad &&
                !snapshot.isLoading &&
                !snapshot.isRefreshing &&
                !snapshot.isLoadingMore &&
                !snapshot.isSearchingAll
            ) {
                loadAllRemainingPagesForSearch()
            }
        }
    }

    private fun requestPermission(permission: AppPermission) {
        viewModelScope.launch {
            _effects.send(RecentsUiEffect.RequestPermission(permission))
        }
    }

    private fun syncAccessFlags() {
        val access = accessManager.getState()
        updateState { it.copy(hasReadCallLogPermission = access.hasReadCallLog) }
    }

    private fun refreshExportedFlags() {
        updateState { it.copy(exportedCallLogIds = exportedCallsStore.getExportedCallLogIds()) }
    }

    private fun clearForMissingReadCallLogPermission(message: String? = null) {
        hasLoadedOnce = false
        searchJob?.cancel()
        cacheReconcileJob?.cancel()

        updateState {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                isLoadingMore = false,
                isSearchingAll = false,
                isSyncingExportedCalls = false,
                hasReadCallLogPermission = false,
                items = emptyList(),
                exportedCallLogIds = exportedCallsStore.getExportedCallLogIds(),
                hasMoreToLoad = true,
                currentOffset = 0,
                searchQuery = "",
                message = message
            )
        }
    }

    private fun openResolvedContact() {
        viewModelScope.launch {
            val number = pendingOpenContactNumber
            pendingOpenContactNumber = null

            if (number.isNullOrBlank()) {
                updateState { it.copy(message = "Phone number not available") }
                return@launch
            }

            try {
                val contact = getContactByPhoneNumber(number)

                if (contact != null) {
                    _effects.send(RecentsUiEffect.OpenContactDetail(contact.lookupKey))
                } else {
                    updateState { it.copy(message = "Contact not found for this number") }
                }
            } catch (_: Exception) {
                updateState { it.copy(message = "Failed to open contact detail") }
            }
        }
    }

    private fun loadInitial(
        forceRefresh: Boolean,
        isPullRefresh: Boolean,
        syncExportedFromRemoteAfterLoad: Boolean
    ) {
        val current = _state.value
        if (
            current.isLoading ||
            current.isRefreshing ||
            current.isLoadingMore ||
            current.isSearchingAll
        ) {
            return
        }

        viewModelScope.launch {
            updateState {
                it.copy(
                    hasReadCallLogPermission = true,
                    isLoading = !isPullRefresh,
                    isRefreshing = isPullRefresh,
                    isLoadingMore = false,
                    isSearchingAll = false,
                    message = null
                )
            }

            try {
                val data = getRecentCalls(
                    offset = 0,
                    limit = PAGE_SIZE,
                    forceRefresh = forceRefresh
                )
                val unique = data.distinctBy(CallLogEntry::id)
                hasLoadedOnce = true

                updateState {
                    it.copy(
                        hasReadCallLogPermission = true,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        isSearchingAll = false,
                        items = unique,
                        currentOffset = unique.size,
                        hasMoreToLoad = data.size == PAGE_SIZE,
                        exportedCallLogIds = exportedCallsStore.getExportedCallLogIds()
                    )
                }

                if (_state.value.searchQuery.isNotBlank() && _state.value.hasMoreToLoad) {
                    scheduleSearchLoadIfNeeded()
                }

                if (isTimesmithLoggedIn) {
                    scheduleCacheReconciliation()
                }

                if (syncExportedFromRemoteAfterLoad && isTimesmithLoggedIn) {
                    syncExportedCallsFromRemote(
                        localCalls = unique,
                        showErrorMessage = false
                    )
                }
            } catch (_: Exception) {
                updateState {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        isSearchingAll = false,
                        message = if (isPullRefresh) {
                            "Failed to refresh recents"
                        } else {
                            "Failed to load recents"
                        }
                    )
                }
            }
        }
    }

    private fun loadNextPage() {
        val current = _state.value
        if (
            current.isLoading ||
            current.isRefreshing ||
            current.isLoadingMore ||
            current.isSearchingAll ||
            !current.hasMoreToLoad
        ) {
            return
        }

        viewModelScope.launch {
            val offset = _state.value.currentOffset

            updateState {
                it.copy(
                    isLoadingMore = true,
                    message = null
                )
            }

            try {
                val page = getRecentCalls(
                    offset = offset,
                    limit = PAGE_SIZE,
                    forceRefresh = false
                )

                updateState { state ->
                    val merged = (state.items + page).distinctBy(CallLogEntry::id)
                    state.copy(
                        isLoadingMore = false,
                        items = merged,
                        currentOffset = merged.size,
                        hasMoreToLoad = page.size == PAGE_SIZE,
                        exportedCallLogIds = exportedCallsStore.getExportedCallLogIds()
                    )
                }

                if (isTimesmithLoggedIn) {
                    scheduleCacheReconciliation()
                }
            } catch (_: Exception) {
                updateState {
                    it.copy(
                        isLoadingMore = false,
                        message = "Failed to load more recents"
                    )
                }
            }
        }
    }

    private fun loadAllRemainingPagesForSearch() {
        val current = _state.value
        if (
            current.isLoading ||
            current.isRefreshing ||
            current.isSearchingAll ||
            !current.hasMoreToLoad
        ) {
            return
        }

        viewModelScope.launch {
            updateState {
                it.copy(
                    isSearchingAll = true,
                    message = null
                )
            }

            try {
                while (true) {
                    val snapshot = _state.value
                    if (!snapshot.hasMoreToLoad) break
                    if (snapshot.searchQuery.isBlank()) break

                    val page = getRecentCalls(
                        offset = snapshot.currentOffset,
                        limit = PAGE_SIZE,
                        forceRefresh = false
                    )

                    updateState { state ->
                        val merged = (state.items + page).distinctBy(CallLogEntry::id)
                        state.copy(
                            items = merged,
                            currentOffset = merged.size,
                            hasMoreToLoad = page.size == PAGE_SIZE,
                            exportedCallLogIds = exportedCallsStore.getExportedCallLogIds()
                        )
                    }

                    if (isTimesmithLoggedIn) {
                        scheduleCacheReconciliation()
                    }

                    if (page.isEmpty()) {
                        updateState { it.copy(hasMoreToLoad = false) }
                        break
                    }
                }

                updateState { it.copy(isSearchingAll = false) }
            } catch (_: Exception) {
                updateState {
                    it.copy(
                        isSearchingAll = false,
                        message = "Failed to search all calls"
                    )
                }
            }
        }
    }

    private fun updateState(transform: (RecentsUiState) -> RecentsUiState) {
        _state.update { current ->
            transform(current).withDerivedValues()
        }
    }
}
