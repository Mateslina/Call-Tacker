package cz.cvut.fit.calltracker.core.timesmith.local

import androidx.room.TypeConverter

class TimesmithTypeConverters {

    @TypeConverter
    fun fromPendingExportStatus(value: PendingTimesmithExportStatus): String {
        return value.name
    }

    @TypeConverter
    fun toPendingExportStatus(value: String): PendingTimesmithExportStatus {
        return PendingTimesmithExportStatus.valueOf(value)
    }
}