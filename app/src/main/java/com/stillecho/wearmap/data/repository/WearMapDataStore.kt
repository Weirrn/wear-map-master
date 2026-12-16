package com.stillecho.wearmap.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.domain.model.SessionSnapshot
import com.stillecho.wearmap.domain.model.SettingsState
import com.stillecho.wearmap.domain.repository.SessionStore
import com.stillecho.wearmap.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.wearMapDataStore: DataStore<Preferences> by preferencesDataStore(name = "wearmap_state")

class DataStoreSettingsRepository(
    context: Context,
    scope: CoroutineScope,
) : SettingsRepository {
    private val dataStore = context.applicationContext.wearMapDataStore
    private val mutableSettings = MutableStateFlow(SettingsState())
    override val settings: StateFlow<SettingsState> = mutableSettings.asStateFlow()

    init {
        scope.launch {
            dataStore.data.collect { preferences ->
                mutableSettings.value = preferences.toSettingsState()
            }
        }
    }

    override suspend fun update(transform: (SettingsState) -> SettingsState) {
        val updated = transform(mutableSettings.value)
        dataStore.edit { preferences -> preferences.writeSettings(updated) }
    }

    private fun Preferences.toSettingsState() = SettingsState(
        autoRecordDuringNavigation = this[Keys.AutoRecord] ?: true,
        askToSaveOnArrival = this[Keys.AskToSave] ?: true,
        voicePromptEnabled = this[Keys.Voice] ?: true,
        turnHapticsEnabled = this[Keys.TurnHaptics] ?: true,
        offRouteHapticsEnabled = this[Keys.OffRouteHaptics] ?: true,
        autoReturnMap = this[Keys.AutoReturn] ?: true,
        defaultMapOrientation = enumValueOrDefault(this[Keys.Orientation], MapOrientation.HeadingUp),
        useMetricUnits = this[Keys.Metric] ?: true,
        showPaceInsteadOfSpeed = this[Keys.Pace] ?: false,
        defaultActivityType = enumValueOrDefault(this[Keys.Activity], ActivityType.Walking),
        aodEnabled = this[Keys.Aod] ?: true,
    )

    private fun MutablePreferences.writeSettings(settings: SettingsState) {
        this[Keys.AutoRecord] = settings.autoRecordDuringNavigation
        this[Keys.AskToSave] = settings.askToSaveOnArrival
        this[Keys.Voice] = settings.voicePromptEnabled
        this[Keys.TurnHaptics] = settings.turnHapticsEnabled
        this[Keys.OffRouteHaptics] = settings.offRouteHapticsEnabled
        this[Keys.AutoReturn] = settings.autoReturnMap
        this[Keys.Orientation] = settings.defaultMapOrientation.name
        this[Keys.Metric] = settings.useMetricUnits
        this[Keys.Pace] = settings.showPaceInsteadOfSpeed
        this[Keys.Activity] = settings.defaultActivityType.name
        this[Keys.Aod] = settings.aodEnabled
    }
}

class DataStoreSessionStore(context: Context) : SessionStore {
    private val dataStore = context.applicationContext.wearMapDataStore

    override suspend fun load(): SessionSnapshot {
        val preferences = dataStore.data.first()
        return SessionSnapshot(
            sourceVersion = preferences[Keys.SourceVersion] ?: 0,
            appStateName = preferences[Keys.SessionState] ?: "Idle",
            destinationId = preferences[Keys.DestinationId],
            destinationName = preferences[Keys.DestinationName],
            destinationAddress = preferences[Keys.DestinationAddress],
            currentStepIndex = preferences[Keys.StepIndex] ?: 0,
            remainingDistanceMeters = preferences[Keys.RemainingDistance] ?: 0,
            remainingSeconds = preferences[Keys.RemainingSeconds] ?: 0,
            recordingPhaseName = preferences[Keys.RecordingPhase] ?: RecordingPhase.Idle.name,
            recordingActivityName = preferences[Keys.RecordingActivity] ?: ActivityType.Walking.name,
            recordingDurationSeconds = preferences[Keys.RecordingDuration] ?: 0,
            recordingDistanceMeters = preferences[Keys.RecordingDistance] ?: 0.0,
            routeModeName = preferences[Keys.RouteMode] ?: "Walking",
        )
    }

    override suspend fun save(snapshot: SessionSnapshot) {
        dataStore.edit { preferences ->
            preferences[Keys.SourceVersion] = snapshot.sourceVersion
            preferences[Keys.SessionState] = snapshot.appStateName
            snapshot.destinationId?.let { preferences[Keys.DestinationId] = it }
                ?: preferences.remove(Keys.DestinationId)
            snapshot.destinationName?.let { preferences[Keys.DestinationName] = it }
                ?: preferences.remove(Keys.DestinationName)
            snapshot.destinationAddress?.let { preferences[Keys.DestinationAddress] = it }
                ?: preferences.remove(Keys.DestinationAddress)
            preferences[Keys.StepIndex] = snapshot.currentStepIndex
            preferences[Keys.RemainingDistance] = snapshot.remainingDistanceMeters
            preferences[Keys.RemainingSeconds] = snapshot.remainingSeconds
            preferences[Keys.RecordingPhase] = snapshot.recordingPhaseName
            preferences[Keys.RecordingActivity] = snapshot.recordingActivityName
            preferences[Keys.RecordingDuration] = snapshot.recordingDurationSeconds
            preferences[Keys.RecordingDistance] = snapshot.recordingDistanceMeters
            preferences[Keys.RouteMode] = snapshot.routeModeName
        }
    }

    override suspend fun clear() {
        save(SessionSnapshot(appStateName = "Idle"))
    }
}

private object Keys {
    val SourceVersion = intPreferencesKey("session_source_version")
    val AutoRecord = booleanPreferencesKey("auto_record_navigation")
    val AskToSave = booleanPreferencesKey("ask_save_arrival")
    val Voice = booleanPreferencesKey("voice_prompt")
    val TurnHaptics = booleanPreferencesKey("turn_haptics")
    val OffRouteHaptics = booleanPreferencesKey("off_route_haptics")
    val AutoReturn = booleanPreferencesKey("map_auto_return")
    val Orientation = stringPreferencesKey("map_orientation")
    val Metric = booleanPreferencesKey("metric_units")
    val Pace = booleanPreferencesKey("show_pace")
    val Activity = stringPreferencesKey("default_activity")
    val Aod = booleanPreferencesKey("aod_enabled")
    val SessionState = stringPreferencesKey("session_state")
    val DestinationId = stringPreferencesKey("destination_id")
    val DestinationName = stringPreferencesKey("destination_name")
    val DestinationAddress = stringPreferencesKey("destination_address")
    val StepIndex = intPreferencesKey("navigation_step")
    val RemainingDistance = intPreferencesKey("remaining_distance")
    val RemainingSeconds = intPreferencesKey("remaining_seconds")
    val RecordingPhase = stringPreferencesKey("recording_phase")
    val RecordingActivity = stringPreferencesKey("recording_activity")
    val RecordingDuration = longPreferencesKey("recording_duration")
    val RecordingDistance = doublePreferencesKey("recording_distance")
    val RouteMode = stringPreferencesKey("navigation_route_mode")
}

private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: default
