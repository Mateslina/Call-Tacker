package cz.jagu.calltracker.core.timesmith.model

data class TimesmithIntegrationAdapter(
    val id: String,
    val name: String,
    val capabilities: Map<String, Any?>? = null,
    val settingsFields: List<Map<String, Any?>>? = null,
    val instances: List<TimesmithIntegrationInstance> = emptyList()
)

data class TimesmithIntegrationInstance(
    val instanceId: String,
    val name: String,
    val enabled: Boolean,
    val settings: Map<String, Any?>? = null,

    /**
     * Remote project id -> local Timesmith project id.
     *
     * Example from API:
     * {
     *   "projectMappings": {
     *     "redmineProjectId": "timesmithProjectId"
     *   }
     * }
     */
    val projectMappings: Map<String, String> = emptyMap(),

    /**
     * Remote activity/tag id -> local Timesmith tag id.
     *
     * Example from API:
     * {
     *   "tagMappings": {
     *     "redmineActivityId": "timesmithTagId"
     *   }
     * }
     */
    val tagMappings: Map<String, String> = emptyMap()
)

data class TimesmithRemoteProject(
    val id: String? = null,
    val name: String? = null,
    val key: String? = null,
    val url: String? = null
)

data class TimesmithRemoteActivity(
    val id: String? = null,
    val name: String? = null
)

data class TimesmithRemoteIssue(
    val id: String? = null,
    val key: String? = null,
    val title: String? = null,
    val subject: String? = null,
    val url: String? = null,
    val projectId: String? = null
)