package cz.cvut.fit.calltracker.core.access

data class AppAccessState(
    val isDefaultDialer: Boolean = false,
    val hasReadPhoneState: Boolean = false,
    val hasReadContacts: Boolean = false,
    val hasWriteContacts: Boolean = false,
    val hasReadCallLog: Boolean = false,
    val hasWriteCallLog: Boolean = false,
    val hasCallPhone: Boolean = false,
    val hasPostNotifications: Boolean = false
) {
    val canShowContacts: Boolean
        get() = hasReadContacts

    val canSearchContacts: Boolean
        get() = hasReadContacts

    val canOpenContactDetail: Boolean
        get() = hasReadContacts

    val canEditContacts: Boolean
        get() = hasReadContacts && hasWriteContacts

    val canShowRecents: Boolean
        get() = isDefaultDialer && hasReadCallLog

    val canDeleteRecents: Boolean
        get() = isDefaultDialer && hasReadCallLog && hasWriteCallLog

    val canPlaceCalls: Boolean
        get() = hasCallPhone

    val canShowDialpadSuggestions: Boolean
        get() = hasReadContacts

    val canUseFullDialerFeatures: Boolean
        get() = isDefaultDialer

    val canUseBasicCallTimeTracking: Boolean
        get() = hasReadPhoneState && hasReadCallLog

    val canUseEnhancedCallTimeTrackingMapping: Boolean
        get() = canUseBasicCallTimeTracking && hasReadContacts
}