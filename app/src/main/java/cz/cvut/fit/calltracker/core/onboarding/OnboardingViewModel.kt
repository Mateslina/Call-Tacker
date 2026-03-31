package cz.cvut.fit.calltracker.core.onboarding

import androidx.lifecycle.ViewModel
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.access.AppAccessState
import cz.cvut.fit.calltracker.core.battery.BatteryOptimizationManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OnboardingUiState(
    val showOnboarding: Boolean = true,
    val access: AppAccessState = AppAccessState(),
    val isIgnoringBatteryOptimizations: Boolean = true,
    val isBatteryOptimizationSupported: Boolean = false,
    val manufacturerName: String = "your device"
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
            access.hasReadPhoneState && access.hasReadCallLog && isIgnoringBatteryOptimizations ->
                "App is ready for reliable tracking"
            access.hasReadPhoneState && access.hasReadCallLog ->
                "Core setup is ready"
            else ->
                "Finish the required permissions"
        }

    val readinessDescription: String
        get() = when {
            access.hasReadPhoneState && access.hasReadCallLog && isIgnoringBatteryOptimizations ->
                "Automatic tracking can start after onboarding and should stay more reliable in the background."
            access.hasReadPhoneState && access.hasReadCallLog ->
                "Recents and call tracking can work now, but disabling battery optimization is strongly recommended for background reliability."
            else ->
                "Phone state and call log access are required for automatic call tracking to work correctly."
        }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val accessManager: AppAccessManager,
    private val onboardingPreferences: OnboardingPreferences,
    private val batteryOptimizationManager: BatteryOptimizationManager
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
            access = accessManager.getState(),
            isIgnoringBatteryOptimizations = batteryOptimizationManager.isIgnoringBatteryOptimizations(),
            isBatteryOptimizationSupported = batteryOptimizationManager.isBatteryOptimizationSupported(),
            manufacturerName = batteryOptimizationManager.manufacturerName()
        )
    }
}
