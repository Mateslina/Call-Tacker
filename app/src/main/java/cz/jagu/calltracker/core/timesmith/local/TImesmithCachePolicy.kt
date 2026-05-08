package cz.jagu.calltracker.core.timesmith.local

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimesmithCachePolicy @Inject constructor() {

    private val ttlMap = mapOf(
        CACHE_KEY_PROJECTS to 15 * 60 * 1000L,
        CACHE_KEY_TAGS to 15 * 60 * 1000L,
        CACHE_KEY_WORKSPACES to 60 * 60 * 1000L,
        CACHE_KEY_ENTRIES to 5 * 60 * 1000L,
        CACHE_KEY_INTEGRATIONS to 15 * 60 * 1000L
    )

    fun isValid(
        key: String,
        lastUpdated: Long?,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (lastUpdated == null) return false
        val ttl = ttlMap[key] ?: return false
        return now - lastUpdated < ttl
    }

    companion object {
        const val CACHE_KEY_PROJECTS = "projects"
        const val CACHE_KEY_TAGS = "tags"
        const val CACHE_KEY_WORKSPACES = "workspaces"
        const val CACHE_KEY_ENTRIES = "entries"
        const val CACHE_KEY_INTEGRATIONS = "integrations"
    }
}