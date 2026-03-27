package cz.cvut.fit.calltracker.core.network

import kotlinx.coroutines.flow.Flow

interface NetworkMonitor {
    fun observeIsOnline(): Flow<Boolean>
}