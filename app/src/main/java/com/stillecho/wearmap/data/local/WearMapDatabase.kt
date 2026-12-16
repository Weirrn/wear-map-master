package com.stillecho.wearmap.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [TrackSessionEntity::class, TrackPointEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class WearMapDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
}
