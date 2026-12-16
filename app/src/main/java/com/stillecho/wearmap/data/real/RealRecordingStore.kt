package com.stillecho.wearmap.data.real

import android.content.Context
import com.stillecho.wearmap.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

class RealRecordingStore(context: Context) {
    private val prefs = context.getSharedPreferences("real_recording_v1", Context.MODE_PRIVATE)
    private val writeMutex = Mutex()
    suspend fun save(state: RecordingState) = writeMutex.withLock { withContext(Dispatchers.IO) {
        if (state.phase !in setOf(RecordingPhase.Recording, RecordingPhase.Paused)) {
            prefs.edit().remove("snapshot").commit()
        } else {
            val json = JSONObject().put("started", state.startedAtEpochMillis).put("activity", state.activityType.name).put("duration", state.durationSeconds)
                .put("distance", state.distanceMeters).put("maxSpeed", state.maxSpeedKmh)
                .put("altitude", state.altitudeMeters.takeIf { it.isFinite() })
                .put("minAltitude", state.minAltitudeMeters.takeIf { it.isFinite() })
                .put("maxAltitude", state.maxAltitudeMeters.takeIf { it.isFinite() })
                .put("gain", state.elevationGainMeters).put("loss", state.elevationLossMeters)
                .put("points", encodePoints(state.trackPoints)).put("markers", encodePoints(state.markerPoints))
            prefs.edit().putString("snapshot", json.toString()).commit()
        }
    } }
    suspend fun load(): RecordingState? = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject(prefs.getString("snapshot", null) ?: return@withContext null)
            val duration = json.getLong("duration")
            val distance = json.getDouble("distance")
            val markers = decodePoints(json.getJSONArray("markers"))
            RecordingState(startedAtEpochMillis = json.optLong("started", 0), phase = RecordingPhase.Paused, activityType = ActivityType.valueOf(json.getString("activity")),
                durationSeconds = duration, distanceMeters = distance, averageSpeedKmh = if (duration > 0) distance / duration * 3.6 else 0.0,
                maxSpeedKmh = json.getDouble("maxSpeed"), altitudeMeters = json.optDouble("altitude", Double.NaN),
                minAltitudeMeters = json.optDouble("minAltitude", Double.NaN), maxAltitudeMeters = json.optDouble("maxAltitude", Double.NaN),
                elevationGainMeters = json.getDouble("gain"), elevationLossMeters = json.getDouble("loss"),
                trackPoints = decodePoints(json.getJSONArray("points")), markerPoints = markers, markerCount = markers.size)
        }.getOrNull()
    }
}

fun encodePoints(points: List<GeoPoint>): JSONArray = JSONArray().apply {
    points.forEach { p -> put(JSONArray().put(p.latitude.takeIf { it.isFinite() }).put(p.longitude.takeIf { it.isFinite() }).put(p.altitudeMeters.takeIf { it.isFinite() })) }
}
fun decodePoints(array: JSONArray): List<GeoPoint> = (0 until array.length()).map { i ->
    val p = array.getJSONArray(i)
    GeoPoint(p.optDouble(0, Double.NaN), p.optDouble(1, Double.NaN), p.optDouble(2, Double.NaN))
}
