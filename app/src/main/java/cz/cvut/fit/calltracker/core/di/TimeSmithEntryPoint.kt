package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TimesmithEntryPoint {
    fun timesmithRepository(): TimesmithRepository
    fun exportedCallsStore(): ExportedCallsStore
}