package com.stillecho.wearmap.data.repository

import com.stillecho.wearmap.data.local.TrackDao
import com.stillecho.wearmap.data.local.TrackPointEntity
import com.stillecho.wearmap.data.local.TrackSessionEntity
import kotlinx.coroutines.flow.Flow

class TrackRepository(private val trackDao: TrackDao) {
    fun observeSessions(): Flow<List<TrackSessionEntity>> = trackDao.observeSessions()

    fun observePoints(sessionId: Long): Flow<List<TrackPointEntity>> =
        trackDao.observePoints(sessionId)

    suspend fun createSession(session: TrackSessionEntity): Long = trackDao.insertSession(session)

    suspend fun updateSession(session: TrackSessionEntity) = trackDao.updateSession(session)

    suspend fun appendPoint(point: TrackPointEntity): Long = trackDao.insertPoint(point)

    suspend fun deleteSession(session: TrackSessionEntity) = trackDao.deleteSession(session)
}
