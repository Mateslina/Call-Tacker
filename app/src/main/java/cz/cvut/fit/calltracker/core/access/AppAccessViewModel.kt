package cz.cvut.fit.calltracker.core.access

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class AppAccessViewModel @Inject constructor(
    private val accessManager: AppAccessManager
) : ViewModel() {

    private val _state = MutableStateFlow(accessManager.getState())
    val state: StateFlow<AppAccessState> = _state.asStateFlow()

    fun refresh() {
        _state.value = accessManager.getState()
    }
}