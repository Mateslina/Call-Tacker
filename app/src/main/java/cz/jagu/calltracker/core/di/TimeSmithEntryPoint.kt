package cz.jagu.calltracker.core.di

import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.features.timetracking.export.ExportedCallsStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TimesmithEntryPoint {
    fun timesmithRepository(): TimesmithRepository
    fun exportedCallsStore(): ExportedCallsStore
}