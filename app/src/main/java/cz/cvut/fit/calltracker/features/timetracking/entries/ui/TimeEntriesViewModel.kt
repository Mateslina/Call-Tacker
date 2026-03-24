package cz.cvut.fit.calltracker.features.timetracking.entries.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TimeEntriesViewModel @Inject constructor(
    private val timesmithRepository: TimesmithRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimeEntriesUiState())
    val uiState: StateFlow<TimeEntriesUiState> = _uiState.asStateFlow()

    private var currentOffset = 0
    private val pageSize = 20
    private var isLoadMoreInProgress = false

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isRefreshing = false,
                    errorMessage = null
                )
            }

            currentOffset = 0

            runCatching {
                timesmithRepository.getTimeEntries(
                    limit = pageSize,
                    offset = 0
                )
            }.onSuccess { response ->
                val filtered = response.entries.filter(::isCallTrackedEntry)

                _uiState.value = TimeEntriesUiState(
                    isLoading = false,
                    isRefreshing = false,
                    entries = filtered,
                    total = filtered.size,
                    canLoadMore = response.entries.size == pageSize
                )
                currentOffset = pageSize
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = throwable.message ?: "Nepodařilo se načíst time entries."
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
                    errorMessage = null
                )
            }

            currentOffset = 0

            runCatching {
                timesmithRepository.getTimeEntries(
                    limit = pageSize,
                    offset = 0
                )
            }.onSuccess { response ->
                val filtered = response.entries.filter(::isCallTrackedEntry)

                _uiState.value = TimeEntriesUiState(
                    isLoading = false,
                    isRefreshing = false,
                    entries = filtered,
                    total = filtered.size,
                    canLoadMore = response.entries.size == pageSize
                )
                currentOffset = pageSize
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = throwable.message ?: "Nepodařilo se obnovit time entries."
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

        viewModelScope.launch {
            runCatching {
                timesmithRepository.getTimeEntries(
                    limit = pageSize,
                    offset = currentOffset
                )
            }.onSuccess { response ->
                val filtered = response.entries.filter(::isCallTrackedEntry)

                _uiState.update { current ->
                    val merged = (current.entries + filtered).distinctBy { it.id }
                    current.copy(
                        entries = merged,
                        total = merged.size,
                        canLoadMore = response.entries.size == pageSize
                    )
                }

                currentOffset += pageSize
                isLoadMoreInProgress = false
            }.onFailure {
                isLoadMoreInProgress = false
            }
        }
    }

    fun onErrorMessageShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun isCallTrackedEntry(entry: TimesmithTimeEntry): Boolean {
        val description = entry.description.orEmpty()

        return description.startsWith("Hovor –") ||
                description.startsWith("Příchozí hovor –") ||
                description.startsWith("Odchozí hovor –") ||
                description.startsWith("Zmeškaný hovor –")
    }
}