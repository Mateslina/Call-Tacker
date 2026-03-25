package cz.cvut.fit.calltracker.core.timesmith.domain

import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntriesResponse
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithUser
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest

interface TimesmithRepository {

    suspend fun login(
        email: String,
        password: String
    ): TimesmithUser

    suspend fun getCurrentUser(): TimesmithUser

    suspend fun refreshToken(): String

    fun isLoggedIn(): Boolean

    fun logout()

    suspend fun getProjects(): List<TimesmithProject>

    suspend fun getTags(): List<TimesmithTag>

    suspend fun getTimeEntries(
        limit: Int,
        offset: Int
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
}