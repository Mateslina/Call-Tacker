package cz.cvut.fit.calltracker.core.timesmith.auth

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface TimesmithAccessTokenProvider {
    fun getAccessToken(): String?
}

@Singleton
class TimesmithAccessTokenStore @Inject constructor(
    @ApplicationContext private val context: Context
) : TimesmithAccessTokenProvider {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun getAccessToken(): String? {
        return prefs.getString(KEY_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() }
    }

    fun setAccessToken(token: String) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, token)
            .apply()
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "timesmith_auth_prefs"
        private const val KEY_ACCESS_TOKEN = "access_token"
    }
}