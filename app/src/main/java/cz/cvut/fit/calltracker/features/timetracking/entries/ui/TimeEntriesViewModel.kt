package cz.cvut.fit.calltracker.features.timetracking.entries.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

@HiltViewModel
class TimeEntriesViewModel @Inject constructor(
    private val timesmithRepository: TimesmithRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimeEntriesUiState())
    val uiState: StateFlow<TimeEntriesUiState> = _uiState.asStateFlow()

    private var currentOffset = 0
    private val pageSize = 20
    private var isLoadMoreInProgress = false
    private var cachedSyncTagId: String? = null

    init {
        refresh()
    }

    fun onSearchQueryChanged(value: String) {
        _uiState.update {
            it.copy(searchQuery = value)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isRefreshing = false,
                    isLoadingMore = false,
                    errorTitle = null,
                    errorDescription = null,
                    errorMessage = null
                )
            }

            currentOffset = 0

            runCatching {
                val syncTagId = resolveSyncTagId()
                val entriesResponse = timesmithRepository.getTimeEntries(
                    limit = pageSize,
                    offset = 0,
                    tagId = syncTagId
                )
                val projects = timesmithRepository.getProjects()
                val tags = timesmithRepository.getTags()

                LoadedPage(
                    entries = entriesResponse.entries,
                    remoteCount = entriesResponse.entries.size,
                    projects = projects,
                    tags = tags
                )
            }.onSuccess { result ->
                val previousQuery = _uiState.value.searchQuery

                _uiState.value = TimeEntriesUiState(
                    isLoading = false,
                    isRefreshing = false,
                    isLoadingMore = false,
                    entries = result.entries,
                    projects = result.projects,
                    tags = result.tags,
                    total = result.entries.size,
                    canLoadMore = result.remoteCount == pageSize,
                    searchQuery = previousQuery
                )

                currentOffset = pageSize
            }.onFailure { throwable ->
                val mapped = mapLoadError(throwable)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorTitle = mapped.title,
                        errorDescription = mapped.description,
                        errorMessage = mapped.message
                    )
                }
            }
        }
    }

    fun onPullToRefresh() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    errorTitle = null,
                    errorDescription = null,
                    errorMessage = null
                )
            }

            currentOffset = 0

            runCatching {
                val syncTagId = resolveSyncTagId()
                val entriesResponse = timesmithRepository.getTimeEntries(
                    limit = pageSize,
                    offset = 0,
                    tagId = syncTagId
                )
                val projects = timesmithRepository.getProjects()
                val tags = timesmithRepository.getTags()

                LoadedPage(
                    entries = entriesResponse.entries,
                    remoteCount = entriesResponse.entries.size,
                    projects = projects,
                    tags = tags
                )
            }.onSuccess { result ->
                val previousQuery = _uiState.value.searchQuery

                _uiState.value = TimeEntriesUiState(
                    isLoading = false,
                    isRefreshing = false,
                    isLoadingMore = false,
                    entries = result.entries,
                    projects = result.projects,
                    tags = result.tags,
                    total = result.entries.size,
                    canLoadMore = result.remoteCount == pageSize,
                    searchQuery = previousQuery
                )

                currentOffset = pageSize
            }.onFailure { throwable ->
                val mapped = mapLoadError(throwable)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorTitle = mapped.title,
                        errorDescription = mapped.description,
                        errorMessage = mapped.message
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
                val syncTagId = resolveSyncTagId()
                timesmithRepository.getTimeEntries(
                    limit = pageSize,
                    offset = currentOffset,
                    tagId = syncTagId
                )
            }.onSuccess { response ->
                _uiState.update { current ->
                    val merged = (current.entries + response.entries).distinctBy { it.id }
                    current.copy(
                        isLoadingMore = false,
                        entries = merged,
                        total = merged.size,
                        canLoadMore = response.entries.size == pageSize
                    )
                }

                currentOffset += pageSize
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

    private suspend fun resolveSyncTagId(): String {
        cachedSyncTagId?.let { return it }

        val syncTag = timesmithRepository
            .getTags()
            .firstOrNull { it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true) }
            ?: throw MissingSyncTagException()

        cachedSyncTagId = syncTag.id
        return syncTag.id
    }

    private fun mapLoadError(throwable: Throwable): LoadError {
        return when (throwable) {
            is MissingSyncTagException -> LoadError(
                title = "CallTracker tag was not found",
                description = "Tracked calls can only be loaded from Timesmith entries marked with the required CallTracker sync tag.",
                message = "Missing CallTracker sync tag."
            )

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

    private data class LoadedPage(
        val entries: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry>,
        val remoteCount: Int,
        val projects: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject>,
        val tags: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag>
    )

    private data class LoadError(
        val title: String,
        val description: String,
        val message: String
    )

    private class MissingSyncTagException : IllegalStateException()
}