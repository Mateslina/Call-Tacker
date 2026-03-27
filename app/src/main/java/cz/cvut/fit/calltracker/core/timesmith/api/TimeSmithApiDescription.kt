package cz.cvut.fit.calltracker.core.timesmith.api

import cz.cvut.fit.calltracker.core.timesmith.model.CreateTimesmithTagRequest
import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithLoginRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithLoginResponse
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithMeResponse
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntriesResponse
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTokenResponse
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface TimesmithApiDescription {

    @POST("api/auth/login")
    suspend fun login(
        @Body request: TimesmithLoginRequest
    ): TimesmithLoginResponse

    @GET("api/auth/me")
    suspend fun getMe(): TimesmithMeResponse

    @GET("api/auth/token")
    suspend fun getFreshToken(): TimesmithTokenResponse

    @GET("api/projects")
    suspend fun getProjects(): List<TimesmithProject>

    @GET("api/tags")
    suspend fun getTags(): List<TimesmithTag>

    @POST("api/tags")
    suspend fun createTag(
        @Body request: CreateTimesmithTagRequest
    ): TimesmithTag

    @GET("api/time-entries")
    suspend fun getTimeEntries(
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("projectId") projectId: String? = null,
        @Query("tagId") tagId: String? = null
    ): TimesmithTimeEntriesResponse

    @POST("api/time-entries")
    suspend fun createTimeEntry(
        @Body request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry

    @GET("api/time-entries/{id}")
    suspend fun getTimeEntry(
        @Path("id") id: String
    ): TimesmithTimeEntry

    @GET("api/time-entries/current")
    suspend fun getCurrentTimeEntry(): Response<TimesmithTimeEntry>

    @POST("api/time-entries/start")
    suspend fun startTimer(
        @Body request: StartTimesmithTimerRequest
    ): TimesmithTimeEntry

    @POST("api/time-entries/stop")
    suspend fun stopTimer(): TimesmithTimeEntry

    @PUT("api/time-entries/{id}")
    suspend fun updateTimeEntry(
        @Path("id") id: String,
        @Body request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry

    @DELETE("api/time-entries/{id}")
    suspend fun deleteTimeEntry(
        @Path("id") id: String
    ): Response<Unit>
}