package cz.cvut.fit.calltracker.features.timetracking.list.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.network.NetworkMonitor
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

@HiltViewModel
class TimeEntriesViewModel @Inject constructor(
    private val timesmithRepository: TimesmithRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TimeEntriesUiState(
            isLoading = true
        )
    )
    val uiState: StateFlow<TimeEntriesUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null
    private var isLoadMoreInProgress = false

    init {
        observeNetworkStatus()
        observeCachedData()
        refresh()
    }

    private fun observeNetworkStatus() {
        viewModelScope.launch {
            networkMonitor.observeIsOnline().collect { isOnline ->
                _uiState.update {
                    it.copy(isOffline = !isOnline)
                }
            }
        }
    }

    fun onSearchQueryChanged(value: String) {
        _uiState.update {
            it.copy(searchQuery = value)
        }
    }

    fun refresh() {
        val hadAnyData = _uiState.value.entries.isNotEmpty() ||
                _uiState.value.projects.isNotEmpty() ||
                _uiState.value.tags.isNotEmpty()

        _uiState.update {
            it.copy(
                isLoading = !hadAnyData,
                isRefreshing = false,
                isLoadingMore = false,
                errorTitle = null,
                errorDescription = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            runCatching {
                timesmithRepository.refreshProjects(force = false)
                timesmithRepository.refreshTags(force = false)
                timesmithRepository.refreshTrackedTimeEntries(force = false)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        canLoadMore = timesmithRepository.canLoadMoreTrackedTimeEntries()
                    )
                }
            }.onFailure { throwable ->
                val mapped = mapLoadError(throwable)

                _uiState.update { current ->
                    val hasCachedData = current.entries.isNotEmpty() ||
                            current.projects.isNotEmpty() ||
                            current.tags.isNotEmpty()

                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorTitle = if (hasCachedData) null else mapped.title,
                        errorDescription = if (hasCachedData) null else mapped.description,
                        errorMessage = mapped.message,
                        canLoadMore = if (hasCachedData) current.canLoadMore else false
                    )
                }
            }
        }
    }

    fun onPullToRefresh() {
        _uiState.update {
            it.copy(
                isRefreshing = true,
                errorTitle = null,
                errorDescription = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            runCatching {
                timesmithRepository.refreshProjects(force = true)
                timesmithRepository.refreshTags(force = true)
                timesmithRepository.refreshTrackedTimeEntries(force = true)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        canLoadMore = timesmithRepository.canLoadMoreTrackedTimeEntries()
                    )
                }
            }.onFailure { throwable ->
                val mapped = mapLoadError(throwable)

                _uiState.update { current ->
                    val hasCachedData = current.entries.isNotEmpty() ||
                            current.projects.isNotEmpty() ||
                            current.tags.isNotEmpty()

                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorTitle = if (hasCachedData) null else mapped.title,
                        errorDescription = if (hasCachedData) null else mapped.description,
                        errorMessage = mapped.message,
                        canLoadMore = if (hasCachedData) current.canLoadMore else false
                    )
                }
            }
        }
    }

    fun loadMoreIfNeeded(lastVisibleEntryId: String?) {
        val state = _uiState.value
        if (!state.canLoadMore || isLoadMoreInProgress) return
        if (state.entries.isEmpty()) return
        if (lastVisibleEntryId == null) return
        if (state.entries.lastOrNull()?.id != lastVisibleEntryId) return

        isLoadMoreInProgress = true
        _uiState.update { it.copy(isLoadingMore = true) }

        viewModelScope.launch {
            runCatching {
                timesmithRepository.loadMoreTrackedTimeEntries()
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        canLoadMore = timesmithRepository.canLoadMoreTrackedTimeEntries()
                    )
                }
                isLoadMoreInProgress = false
            }.onFailure {
                _uiState.update { current ->
                    current.copy(isLoadingMore = false)
                }
                isLoadMoreInProgress = false
            }
        }
    }

    fun onErrorMessageShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun observeCachedData() {
        observeJob?.cancel()
        observeJob = combine(
            timesmithRepository.observeTrackedTimeEntries(),
            timesmithRepository.observeProjects(),
            timesmithRepository.observeTags()
        ) { entries, projects, tags ->
            Triple(entries, projects, tags)
        }.onEach { (entries, projects, tags) ->
            _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    isRefreshing = false,
                    isLoadingMore = false,
                    entries = entries,
                    projects = projects,
                    tags = tags,
                    total = entries.size,
                    canLoadMore = timesmithRepository.canLoadMoreTrackedTimeEntries()
                )
            }
        }.launchIn(viewModelScope)
    }

    private fun mapLoadError(throwable: Throwable): LoadError {
        return when (throwable) {
            is IOException -> LoadError(
                title = "No internet connection",
                description = "Check your connection and try again.",
                message = "No internet connection."
            )

            is HttpException -> {
                if (throwable.code() in 500..599) {
                    LoadError(
                        title = "Timesmith is not responding",
                        description = "The entries could not be loaded right now. Try again in a moment.",
                        message = "Timesmith is temporarily unavailable."
                    )
                } else {
                    LoadError(
                        title = "Entries could not be loaded",
                        description = "Try again in a moment.",
                        message = "Failed to load tracked calls."
                    )
                }
            }

            else -> LoadError(
                title = "Entries could not be loaded",
                description = "Try again in a moment.",
                message = throwable.message ?: "Failed to load tracked calls."
            )
        }
    }

    private data class LoadError(
        val title: String,
        val description: String,
        val message: String
    )
}