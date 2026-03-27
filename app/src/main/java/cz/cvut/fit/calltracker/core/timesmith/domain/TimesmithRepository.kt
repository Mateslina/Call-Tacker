package cz.cvut.fit.calltracker.core.timesmith.domain

import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntriesResponse
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithUser
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import kotlinx.coroutines.flow.Flow

interface TimesmithRepository {

    suspend fun login(
        email: String,
        password: String
    ): TimesmithUser

    suspend fun getCurrentUser(): TimesmithUser

    suspend fun refreshToken(): String

    fun isLoggedIn(): Boolean

    fun logout()

    fun observeProjects(): Flow<List<TimesmithProject>>

    fun observeTags(): Flow<List<TimesmithTag>>

    fun observeTrackedTimeEntries(): Flow<List<TimesmithTimeEntry>>

    fun observeTrackedTimeEntry(id: String): Flow<TimesmithTimeEntry?>

    suspend fun refreshProjects(force: Boolean = false)

    suspend fun refreshTags(force: Boolean = false)

    suspend fun refreshTrackedTimeEntries(force: Boolean = false)

    suspend fun loadMoreTrackedTimeEntries()

    fun canLoadMoreTrackedTimeEntries(): Boolean

    suspend fun getCachedProjects(): List<TimesmithProject>

    suspend fun getCachedTags(): List<TimesmithTag>

    suspend fun getCachedTrackedTimeEntry(id: String): TimesmithTimeEntry?

    suspend fun getProjects(): List<TimesmithProject>

    suspend fun getTags(): List<TimesmithTag>

    suspend fun createTag(
        name: String,
        color: String? = null
    ): TimesmithTag

    suspend fun getTimeEntries(
        limit: Int,
        offset: Int,
        from: String? = null,
        to: String? = null,
        projectId: String? = null,
        tagId: String? = null
    ): TimesmithTimeEntriesResponse

    suspend fun createTimeEntry(
        request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry

    suspend fun getTimeEntry(
        id: String
    ): TimesmithTimeEntry

    suspend fun getCurrentTimer(): TimesmithTimeEntry?

    suspend fun startTimer(
        request: StartTimesmithTimerRequest
    ): TimesmithTimeEntry

    suspend fun stopCurrentTimer(): TimesmithTimeEntry?

    suspend fun updateTimeEntry(
        id: String,
        request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry

    suspend fun deleteTimeEntry(
        id: String
    )
}