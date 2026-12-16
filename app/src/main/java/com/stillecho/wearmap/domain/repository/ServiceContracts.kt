package com.stillecho.wearmap.domain.repository

import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.LocationState
import com.stillecho.wearmap.domain.model.MapMode
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.MapRenderState
import com.stillecho.wearmap.domain.model.NavigationState
import com.stillecho.wearmap.domain.model.PlaceSuggestion
import com.stillecho.wearmap.domain.model.RecordingState
import com.stillecho.wearmap.domain.model.RoutePlan
import com.stillecho.wearmap.domain.model.SessionSnapshot
import com.stillecho.wearmap.domain.model.SettingsState
import com.stillecho.wearmap.domain.model.TrackSummary
import kotlinx.coroutines.flow.StateFlow

interface LocationProvider {
    val state: StateFlow<LocationState>
    fun start()
    fun stop()
    fun simulateGpsCycle()
}

interface PlaceSearchProvider {
    suspend fun search(query: String): List<PlaceSuggestion>
    suspend fun recentPlaces(): List<PlaceSuggestion>
    suspend fun favoritePlaces(): List<PlaceSuggestion>
    suspend fun getDetails(id: String): Destination?
}

interface DestinationRepository {
    suspend fun shortcuts(): List<PlaceSuggestion>
    suspend fun remember(destination: Destination)
}

interface NavigationEngine {
    val state: StateFlow<NavigationState>
    suspend fun calculateWalkingRoute(destination: Destination): RoutePlan
    fun previewRoute(route: RoutePlan)
    fun start(route: RoutePlan)
    fun restore(
        route: RoutePlan,
        currentStepIndex: Int,
        remainingDistanceMeters: Int,
        remainingSeconds: Int,
        isOffRoute: Boolean,
    )
    fun pause()
    fun resume()
    fun advanceStep()
    fun tick(seconds: Int = 1)
    fun simulateOffRoute()
    fun reroute()
    fun setVoiceEnabled(enabled: Boolean)
    fun setVibrationEnabled(enabled: Boolean)
    fun complete()
    fun stop()
}

interface TrackRecorder {
    val state: StateFlow<RecordingState>
    fun start(activityType: ActivityType)
    fun restore(
        activityType: ActivityType,
        durationSeconds: Long,
        distanceMeters: Double,
        paused: Boolean,
    )
    fun pause()
    fun resume()
    fun tick(seconds: Int = 1)
    fun addMarker()
    fun finish()
    fun discard()
}

interface MapController {
    val state: StateFlow<MapRenderState>
    fun setMode(mode: MapMode)
    fun setVisibility(isVisible: Boolean, isRenderingEnabled: Boolean)
    fun onUserInteraction()
    fun beginReturnToNavigation(seconds: Int)
    fun returnToNavigation()
    fun zoomBy(delta: Float)
    fun requestCameraFit()
    fun toggleOrientation()
    fun updateAutoReturn(enabled: Boolean)
    fun updateDefaultOrientation(orientation: MapOrientation)
}

interface HapticFeedbackManager {
    fun earlyTurn()
    fun imminentTurn()
    fun offRoute()
    fun arrival()
    fun gpsWarning()
    fun uiTick()
    fun recordingToggle()
}

interface TrackHistoryRepository {
    val tracks: StateFlow<List<TrackSummary>>
    suspend fun save(recording: RecordingState): Long
    suspend fun delete(id: Long)
}

interface SettingsRepository {
    val settings: StateFlow<SettingsState>
    suspend fun update(transform: (SettingsState) -> SettingsState)
}

interface SessionStore {
    suspend fun load(): SessionSnapshot
    suspend fun save(snapshot: SessionSnapshot)
    suspend fun clear()
}
