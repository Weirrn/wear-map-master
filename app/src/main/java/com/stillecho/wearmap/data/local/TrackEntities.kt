package com.stillecho.wearmap.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "track_sessions")
data class TrackSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long? = null,
    val totalDistanceMeters: Double = 0.0,
    val durationMillis: Long = 0,
    val pointCount: Int = 0,
    val status: String,
    val coordinateSystem: String = COORDINATE_SYSTEM_GCJ02,
) {
    companion object {
        const val COORDINATE_SYSTEM_GCJ02 = "GCJ-02"
    }
}

@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = TrackSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index(value = ["sessionId", "timestampEpochMillis"], unique = true)],
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double,
    val accuracyMeters: Float,
    val speedMetersPerSecond: Float,
    val bearingDegrees: Float,
    val timestampEpochMillis: Long,
    val coordinateSystem: String = TrackSessionEntity.COORDINATE_SYSTEM_GCJ02,
)
