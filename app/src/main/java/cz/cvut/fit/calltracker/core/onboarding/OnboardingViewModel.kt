package cz.cvut.fit.calltracker.core.onboarding

import androidx.lifecycle.ViewModel
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.access.AppAccessState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OnboardingUiState(
    val showOnboarding: Boolean = true,
    val access: AppAccessState = AppAccessState()
) {
    val requiredGrantedCount: Int
        get() = listOf(
            access.hasReadPhoneState,
            access.hasReadCallLog
        ).count { it }

    val optionalGrantedCount: Int
        get() = listOf(
            access.hasReadContacts,
            access.hasPostNotifications
        ).count { it }

    val grantedCount: Int
        get() = requiredGrantedCount + optionalGrantedCount

    val totalCount: Int
        get() = 4

    val canContinue: Boolean
        get() = access.hasReadPhoneState && access.hasReadCallLog

    val readinessTitle: String
        get() = when {
            access.hasReadPhoneState && access.hasReadCallLog && access.hasReadContacts ->
                "Aplikace je připravená"
            access.hasReadPhoneState && access.hasReadCallLog ->
                "Základ aplikace je připraven"
            else ->
                "Je potřeba dokončit základní oprávnění"
        }

    val readinessDescription: String
        get() = when {
            access.hasReadPhoneState && access.hasReadCallLog && access.hasReadContacts ->
                "Máš povolená všechna důležitá oprávnění pro recents, export i lepší mapování hovorů na kontakty."
            access.hasReadPhoneState && access.hasReadCallLog ->
                "Recents i export už budou fungovat. Přístup ke kontaktům ještě doporučujeme pro lepší přiřazování jmen a mapování."
            else ->
                "Pro správné fungování aplikace je potřeba povolit stav telefonu a historii hovorů."
        }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val accessManager: AppAccessManager,
    private val onboardingPreferences: OnboardingPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(buildState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun refresh() {
        _state.value = buildState()
    }

    fun completeOnboarding() {
        onboardingPreferences.setCompleted(true)
        _state.value = buildState()
    }

    private fun buildState(): OnboardingUiState {
        return OnboardingUiState(
            showOnboarding = !onboardingPreferences.isCompleted(),
            access = accessManager.getState()
        )
    }
}