package com.stillecho.wearmap.data.repository

import com.stillecho.wearmap.data.local.TrackDao
import com.stillecho.wearmap.data.local.TrackSessionEntity
import com.stillecho.wearmap.data.real.encodePoints
import com.stillecho.wearmap.data.real.decodePoints
import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.TrackHistoryRepository
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject

/** 版本化保存真实统计和折线；旧版演示记录保留在数据库，但不进入真实历史列表。 */
class RoomTrackHistoryRepository(private val trackDao: TrackDao, scope: CoroutineScope) : TrackHistoryRepository {
    private val mutable = MutableStateFlow<List<TrackSummary>>(emptyList())
    override val tracks = mutable.asStateFlow()
    init {
        scope.launch {
            trackDao.observeSessions().collect { sessions ->
                mutable.value = withContext(Dispatchers.Default) {
                    sessions.mapNotNull { entity -> runCatching { entity.toSummary() }.getOrNull() }
                }
            }
        }
    }
    override suspend fun save(recording: RecordingState): Long = withContext(Dispatchers.IO) {
        check(recording.trackPoints.any { it.latitude.isFinite() && it.longitude.isFinite() }) { "尚未取得有效定位点，无法保存轨迹" }
        val metadata = JSONObject().put("source", "real-v1").put("activity", recording.activityType.name)
            .put("maxSpeed", recording.maxSpeedKmh).put("gain", recording.elevationGainMeters)
            .put("minAltitude", recording.minAltitudeMeters.takeIf { it.isFinite() })
            .put("maxAltitude", recording.maxAltitudeMeters.takeIf { it.isFinite() })
            .put("points", encodePoints(recording.trackPoints)).put("markers", encodePoints(recording.markerPoints))
        trackDao.insertSession(TrackSessionEntity(startedAtEpochMillis = recording.startedAtEpochMillis,
            endedAtEpochMillis = System.currentTimeMillis(), totalDistanceMeters = recording.distanceMeters,
            durationMillis = recording.durationSeconds * 1_000, pointCount = recording.trackPoints.count { it.latitude.isFinite() },
            status = metadata.toString()))
    }
    override suspend fun delete(id: Long) { trackDao.deleteSessionById(id) }
    private fun TrackSessionEntity.toSummary(): TrackSummary {
        val json = JSONObject(status)
        check(json.getString("source") == "real-v1")
        val duration = durationMillis / 1_000
        return TrackSummary(id, ActivityType.valueOf(json.getString("activity")),
            LocalDateTime.ofInstant(Instant.ofEpochMilli(startedAtEpochMillis), ZoneId.systemDefault()),
            duration, duration, totalDistanceMeters, if (duration > 0) totalDistanceMeters / duration * 3.6 else 0.0,
            json.getDouble("maxSpeed"), json.optDouble("minAltitude", Double.NaN), json.optDouble("maxAltitude", Double.NaN),
            json.getDouble("gain"), decodePoints(json.getJSONArray("points")),
            json.optJSONArray("markers")?.let(::decodePoints).orEmpty())
    }
}
