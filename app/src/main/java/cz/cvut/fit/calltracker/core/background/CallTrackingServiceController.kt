package cz.cvut.fit.calltracker.core.background

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.onboarding.OnboardingPreferences
import cz.cvut.fit.calltracker.features.settings.domain.TimeTrackingSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTrackingServiceController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val accessManager: AppAccessManager,
    private val onboardingPreferences: OnboardingPreferences,
    private val settings: TimeTrackingSettings
) {

    fun refreshTrackingState() {
        if (shouldRun()) {
            startService()
        } else {
            stopService()
        }
    }

    fun sync() {
        refreshTrackingState()
    }

    fun startIfEligible() {
        if (shouldRun()) {
            startService()
        }
    }

    fun stopService() {
        context.stopService(serviceIntent())
    }

    private fun shouldRun(): Boolean {
        val access = accessManager.getState()
        return onboardingPreferences.isCompleted() &&
                settings.isAutomaticCallTrackingEnabled() &&
                access.hasReadPhoneState &&
                access.hasReadCallLog
    }

    private fun startService() {
        ContextCompat.startForegroundService(context, serviceIntent())
    }

    private fun serviceIntent(): Intent {
        return Intent(context, CallTrackingForegroundService::class.java)
    }
}