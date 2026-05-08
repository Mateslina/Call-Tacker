package cz.jagu.calltracker.core.di

import android.content.Context
import androidx.room.Room
import cz.jagu.calltracker.core.timesmith.local.PendingTimesmithExportDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithDatabase
import cz.jagu.calltracker.core.timesmith.local.TimesmithIntegrationDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithMetadataDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithTimeEntryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TimesmithDatabaseModule {

    @Provides
    @Singleton
    fun provideTimesmithDatabase(
        @ApplicationContext context: Context
    ): TimesmithDatabase {
        return Room.databaseBuilder(
            context,
            TimesmithDatabase::class.java,
            "timesmith_cache.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideTimesmithMetadataDao(
        database: TimesmithDatabase
    ): TimesmithMetadataDao {
        return database.metadataDao()
    }

    @Provides
    fun provideTimesmithTimeEntryDao(
        database: TimesmithDatabase
    ): TimesmithTimeEntryDao {
        return database.timeEntryDao()
    }

    @Provides
    fun providePendingTimesmithExportDao(
        database: TimesmithDatabase
    ): PendingTimesmithExportDao {
        return database.pendingExportDao()
    }

    @Provides
    fun provideTimesmithIntegrationDao(
        database: TimesmithDatabase
    ): TimesmithIntegrationDao {
        return database.integrationDao()
    }
}