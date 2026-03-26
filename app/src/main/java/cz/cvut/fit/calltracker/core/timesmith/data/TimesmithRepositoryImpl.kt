package cz.cvut.fit.calltracker.core.timesmith.data

import android.util.Log
import cz.cvut.fit.calltracker.core.timesmith.api.TimesmithApiDescription
import cz.cvut.fit.calltracker.core.timesmith.auth.TimesmithAccessTokenStore
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.CreateTimesmithTagRequest
import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithLoginRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntriesResponse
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

    override suspend fun createTag(
        name: String,
        color: String?
    ): TimesmithTag {
        val tag = api.createTag(
            CreateTimesmithTagRequest(
                name = name,
                color = color
            )
        )
        Log.d(TAG, "createTag response: id=${tag.id}, name=${tag.name}, color=${tag.color}")
        return tag
    }

    override suspend fun getTimeEntries(
        limit: Int,
        offset: Int,
        from: String?,
        to: String?,
        projectId: String?,
        tagId: String?
    ): TimesmithTimeEntriesResponse {
        return api.getTimeEntries(
            limit = limit,
            offset = offset,
            from = from,
            to = to,
            projectId = projectId,
            tagId = tagId
        )
    }

    override suspend fun createTimeEntry(
        request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry {
        Log.d(
            TAG,
            "createTimeEntry request: description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}, startTime=${request.startTime}, endTime=${request.endTime}"
        )
        val entry = api.createTimeEntry(request)
        logEntry("createTimeEntry response", entry)
        return entry
    }

    override suspend fun getTimeEntry(
        id: String
    ): TimesmithTimeEntry {
        val entry = api.getTimeEntry(id)
        logEntry("getTimeEntry", entry)
        return entry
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
                        logEntry("getCurrentTimer", body)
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
            "startTimer request: description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}"
        )
        val entry = api.startTimer(request)
        logEntry("startTimer response", entry)
        return entry
    }

    override suspend fun stopCurrentTimer(): TimesmithTimeEntry? {
        return try {
            val stopped = api.stopTimer()
            logEntry("stopCurrentTimer", stopped)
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
            "updateTimeEntry request: id=$id, description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}, startTime=${request.startTime}, endTime=${request.endTime}"
        )
        val entry = api.updateTimeEntry(id, request)
        logEntry("updateTimeEntry response", entry)
        return entry
    }

    private fun logEntry(prefix: String, entry: TimesmithTimeEntry) {
        Log.d(
            TAG,
            "$prefix: id=${entry.id}, description=${entry.description}, projectId=${entry.projectId}, rawTagIds=${entry.tagIds}, safeTagIds=${entry.safeTagIds}, billable=${entry.billable}, startTime=${entry.startTime}, endTime=${entry.endTime}, duration=${entry.duration}"
        )
    }

    private companion object {
        private const val TAG = "TimesmithRepository"
    }
}