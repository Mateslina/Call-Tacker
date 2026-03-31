package cz.cvut.fit.calltracker.core.onboarding

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OnboardingPreferences @Inject constructor(
    @ApplicationContext context: Context
) {
    private val preferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun isCompleted(): Boolean {
        return preferences.getBoolean(KEY_COMPLETED, false)
    }

    fun setCompleted(completed: Boolean) {
        preferences.edit {
            putBoolean(KEY_COMPLETED, completed)
        }
    }

    fun getDefaultDialerNoticeSnoozedUntilMillis(): Long {
        return preferences.getLong(KEY_DEFAULT_DIALER_NOTICE_SNOOZED_UNTIL, 0L)
    }

    fun snoozeDefaultDialerNotice(
        nowMillis: Long = System.currentTimeMillis(),
        durationMillis: Long = DEFAULT_DIALER_NOTICE_SNOOZE_MILLIS
    ) {
        preferences.edit {
            putLong(
                KEY_DEFAULT_DIALER_NOTICE_SNOOZED_UNTIL,
                nowMillis + durationMillis
            )
        }
    }

    fun clearDefaultDialerNoticeSnooze() {
        preferences.edit {
            remove(KEY_DEFAULT_DIALER_NOTICE_SNOOZED_UNTIL)
        }
    }

    private companion object {
        const val PREFS_NAME = "onboarding_prefs"
        const val KEY_COMPLETED = "completed"
        const val KEY_DEFAULT_DIALER_NOTICE_SNOOZED_UNTIL =
            "default_dialer_notice_snoozed_until"

        const val DEFAULT_DIALER_NOTICE_SNOOZE_MILLIS = 24L * 60L * 60L * 1000L
    }
}
