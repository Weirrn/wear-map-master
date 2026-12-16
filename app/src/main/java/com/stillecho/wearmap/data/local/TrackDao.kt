package com.stillecho.wearmap.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Insert
    suspend fun insertSession(session: TrackSessionEntity): Long

    @Update
    suspend fun updateSession(session: TrackSessionEntity)

    @Insert
    suspend fun insertPoint(point: TrackPointEntity): Long

    @Query("SELECT * FROM track_sessions ORDER BY startedAtEpochMillis DESC")
    fun observeSessions(): Flow<List<TrackSessionEntity>>

    @Query("SELECT COUNT(*) FROM track_sessions")
    suspend fun countSessions(): Int

    @Query("SELECT * FROM track_points WHERE sessionId = :sessionId ORDER BY timestampEpochMillis")
    fun observePoints(sessionId: Long): Flow<List<TrackPointEntity>>

    @Delete
    suspend fun deleteSession(session: TrackSessionEntity)

    @Query("DELETE FROM track_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)
}
