package cz.cvut.fit.calltracker.core.onboarding

import cz.cvut.fit.calltracker.core.access.AppPermission

sealed interface OnboardingAction {
    data class RequestPermission(val permission: AppPermission) : OnboardingAction
    data class RequestRuntimePermission(val permission: String) : OnboardingAction
    data object OpenBatteryOptimizationSettings : OnboardingAction
    data object OpenAppBatterySettings : OnboardingAction
    data object Continue : OnboardingAction
}
