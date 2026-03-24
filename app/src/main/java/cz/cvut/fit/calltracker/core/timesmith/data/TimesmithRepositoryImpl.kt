package cz.cvut.fit.calltracker.core.timesmith.data

import android.util.Log
import cz.cvut.fit.calltracker.core.timesmith.api.TimesmithApiDescription
import cz.cvut.fit.calltracker.core.timesmith.auth.TimesmithAccessTokenStore
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithLoginRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithUser
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import javax.inject.Inject
import javax.inject.Singleton
import retrofit2.HttpException

@Singleton
class TimesmithRepositoryImpl @Inject constructor(
    private val api: TimesmithApiDescription,
    private val tokenStore: TimesmithAccessTokenStore
) : TimesmithRepository {

    override suspend fun login(
        email: String,
        password: String
    ): TimesmithUser {
        val response = api.login(
            TimesmithLoginRequest(
                email = email,
                password = password
            )
        )
        tokenStore.setAccessToken(response.token)
        return response.user
    }

    override suspend fun getCurrentUser(): TimesmithUser {
        return api.getMe().user
    }

    override suspend fun refreshToken(): String {
        val token = api.getFreshToken().token
        tokenStore.setAccessToken(token)
        return token
    }

    override fun isLoggedIn(): Boolean {
        return !tokenStore.getAccessToken().isNullOrBlank()
    }

    override fun logout() {
        tokenStore.clear()
    }

    override suspend fun getProjects(): List<TimesmithProject> {
        return api.getProjects()
    }

    override suspend fun getTags(): List<TimesmithTag> {
        return api.getTags()
    }

    override suspend fun getCurrentTimer(): TimesmithTimeEntry? {
        return try {
            val response = api.getCurrentTimeEntry()

            when {
                response.code() == 204 -> {
                    Log.d(TAG, "getCurrentTimer: 204 No Content")
                    null
                }

                response.isSuccessful -> {
                    val body = response.body()
                    if (body == null) {
                        Log.d(TAG, "getCurrentTimer: successful response with empty body")
                    } else {
                        Log.d(TAG, "getCurrentTimer: active timer id=${body.id}")
                    }
                    body
                }

                response.code() == 404 -> {
                    Log.d(TAG, "getCurrentTimer: 404 Not Found")
                    null
                }

                else -> {
                    throw HttpException(response)
                }
            }
        } catch (e: HttpException) {
            if (e.code() == 404) {
                Log.d(TAG, "getCurrentTimer: 404 Not Found")
                null
            } else {
                throw e
            }
        }
    }

    override suspend fun startTimer(
        request: StartTimesmithTimerRequest
    ): TimesmithTimeEntry {
        Log.d(
            TAG,
            "startTimer: description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}"
        )
        return api.startTimer(request)
    }

    override suspend fun stopCurrentTimer(): TimesmithTimeEntry? {
        return try {
            val stopped = api.stopTimer()
            Log.d(TAG, "stopCurrentTimer: stopped id=${stopped.id}")
            stopped
        } catch (e: HttpException) {
            if (e.code() == 404) {
                Log.d(TAG, "stopCurrentTimer: 404 Not Found")
                null
            } else {
                throw e
            }
        }
    }

    override suspend fun updateTimeEntry(
        id: String,
        request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry {
        Log.d(
            TAG,
            "updateTimeEntry: id=$id, description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}"
        )
        return api.updateTimeEntry(id, request)
    }

    private companion object {
        private const val TAG = "TimesmithRepository"
    }
}