package cz.cvut.fit.calltracker.core.access

data class AppAccessState(
    val hasReadPhoneState: Boolean = false,
    val hasReadContacts: Boolean = false,
    val hasReadCallLog: Boolean = false,
    val hasPostNotifications: Boolean = false
) {
    val canShowRecents: Boolean
        get() = hasReadCallLog

    val canUseBasicCallTimeTracking: Boolean
        get() = hasReadPhoneState

    val canUseEnhancedCallTimeTrackingMapping: Boolean
        get() = hasReadPhoneState && hasReadContacts
}