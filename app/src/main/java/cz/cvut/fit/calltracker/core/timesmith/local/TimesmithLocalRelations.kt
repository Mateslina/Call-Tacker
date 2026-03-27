package cz.cvut.fit.calltracker.core.timesmith.local

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class TimesmithTimeEntryWithTagsLocal(
    @Embedded
    val entry: TimesmithTimeEntryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = TimesmithTimeEntryTagCrossRefEntity::class,
            parentColumn = "timeEntryId",
            entityColumn = "tagId"
        )
    )
    val tags: List<TimesmithTagEntity>
)