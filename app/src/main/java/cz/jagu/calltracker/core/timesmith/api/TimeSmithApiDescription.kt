package cz.jagu.calltracker.core.timesmith.api

import com.google.gson.JsonElement
import cz.jagu.calltracker.core.timesmith.model.CreateTimesmithTagRequest
import cz.jagu.calltracker.core.timesmith.model.DeleteTimeEntryLinkResponse
import cz.jagu.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.jagu.calltracker.core.timesmith.model.TimeEntryLinkRequest
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationAdapter
import cz.jagu.calltracker.core.timesmith.model.TimesmithLoginRequest
import cz.jagu.calltracker.core.timesmith.model.TimesmithLoginResponse
import cz.jagu.calltracker.core.timesmith.model.TimesmithMeResponse
import cz.jagu.calltracker.core.timesmith.model.TimesmithProject
import cz.jagu.calltracker.core.timesmith.model.TimesmithTag
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntriesResponse
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryLink
import cz.jagu.calltracker.core.timesmith.model.TimesmithTokenResponse
import cz.jagu.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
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

    @GET("api/integrations")
    suspend fun getIntegrations(): List<TimesmithIntegrationAdapter>

    @GET("api/integrations/{id}/projects")
    suspend fun getIntegrationProjects(
        @Path("id") instanceId: String
    ): JsonElement

    @GET("api/integrations/{id}/activities")
    suspend fun getIntegrationActivities(
        @Path("id") instanceId: String
    ): JsonElement

    @GET("api/integrations/{id}/issues")
    suspend fun searchIntegrationIssues(
        @Path("id") instanceId: String,
        @Query("q") query: String? = null,
        @Query("projectId") projectId: String? = null
    ): JsonElement

    @PUT("api/time-entries/{id}/links/{instanceId}")
    suspend fun upsertTimeEntryLink(
        @Path("id") timeEntryId: String,
        @Path("instanceId") instanceId: String,
        @Body request: TimeEntryLinkRequest
    ): TimesmithTimeEntryLink

    @DELETE("api/time-entries/{id}/links/{instanceId}")
    suspend fun deleteTimeEntryLink(
        @Path("id") timeEntryId: String,
        @Path("instanceId") instanceId: String
    ): DeleteTimeEntryLinkResponse

    @GET("api/time-entries/{id}/links/{instanceId}")
    suspend fun getTimeEntryLink(
        @Path("id") timeEntryId: String,
        @Path("instanceId") instanceId: String
    ): Response<TimesmithTimeEntryLink>
}