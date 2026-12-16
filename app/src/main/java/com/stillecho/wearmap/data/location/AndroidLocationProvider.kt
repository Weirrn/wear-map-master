package com.stillecho.wearmap.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.stillecho.wearmap.BuildConfig
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.GpsState
import com.stillecho.wearmap.domain.model.LocationState
import com.stillecho.wearmap.domain.repository.LocationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 真机定位实现。只依赖 Android 系统定位，不把 UI 与高德定位 SDK 绑定，后续可单独替换。
 */
class AndroidLocationProvider(
    context: Context,
    private val scope: CoroutineScope,
) : LocationProvider {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(LocationManager::class.java)
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val mutableState = MutableStateFlow(
        LocationState(
            areaName = "正在获取当前位置",
            accuracyMeters = 50f,
            gpsState = GpsState.Searching,
        ),
    )
    override val state: StateFlow<LocationState> = mutableState.asStateFlow()

    private var started = false
    private var watchdogJob: Job? = null
    private var gnssRegistered = false

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!location.latitude.isFinite() || !location.longitude.isFinite()) return
            updateFromLocation(location)
        }

        override fun onProviderEnabled(provider: String) {
            updateGpsStateIfChanged(GpsState.Searching)
        }

        override fun onProviderDisabled(provider: String) {
            if (enabledProviders().isEmpty()) updateGpsStateIfChanged(GpsState.Lost)
        }

        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onStarted() {
            if (isLastFixStale(LOCATION_WEAK_AFTER_MILLIS)) {
                updateGpsStateIfChanged(GpsState.Searching)
            }
        }

        override fun onStopped() {
            if (isLastFixStale(LOCATION_LOST_AFTER_MILLIS)) {
                updateGpsStateIfChanged(GpsState.Lost)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun start() {
        if (started || !hasLocationPermission() || locationManager == null) return
        val providers = enabledProviders()
        if (providers.isEmpty()) {
            updateGpsStateIfChanged(GpsState.Lost)
            return
        }

        seedLastKnownLocation(providers)
        val request = LocationRequest.Builder(LOCATION_INTERVAL_MILLIS)
            .setMinUpdateIntervalMillis(LOCATION_MIN_INTERVAL_MILLIS)
            .setMinUpdateDistanceMeters(LOCATION_MIN_DISTANCE_METERS)
            .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
            .build()
        providers.forEach { provider ->
            runCatching {
                locationManager.requestLocationUpdates(
                    provider,
                    request,
                    mainExecutor,
                    locationListener,
                )
            }
        }
        if (hasFineLocationPermission()) {
            gnssRegistered = runCatching {
                locationManager.registerGnssStatusCallback(mainExecutor, gnssCallback)
                true
            }.getOrDefault(false)
        }
        started = true
        watchdogJob = scope.launch {
            while (isActive) {
                delay(LOCATION_WATCHDOG_INTERVAL_MILLIS)
                val age = System.currentTimeMillis() - mutableState.value.lastUpdateEpochMillis
                when {
                    age >= LOCATION_LOST_AFTER_MILLIS -> updateGpsStateIfChanged(GpsState.Lost)
                    age >= LOCATION_WEAK_AFTER_MILLIS -> updateGpsStateIfChanged(GpsState.Weak)
                }
            }
        }
    }

    override fun stop() {
        if (!started || locationManager == null) return
        runCatching { locationManager.removeUpdates(locationListener) }
        if (gnssRegistered) runCatching { locationManager.unregisterGnssStatusCallback(gnssCallback) }
        watchdogJob?.cancel()
        watchdogJob = null
        gnssRegistered = false
        started = false
    }

    override fun simulateGpsCycle() {
        val next = when (mutableState.value.gpsState) {
            GpsState.Searching -> GpsState.Good
            GpsState.Good -> GpsState.Moderate
            GpsState.Moderate -> GpsState.Weak
            GpsState.Weak -> GpsState.Lost
            GpsState.Lost -> GpsState.Searching
        }
        updateGpsStateIfChanged(next)
    }

    @SuppressLint("MissingPermission")
    private fun seedLastKnownLocation(providers: List<String>) {
        val location = providers
            .mapNotNull { provider -> runCatching { locationManager?.getLastKnownLocation(provider) }.getOrNull() }
            .filter { it.latitude.isFinite() && it.longitude.isFinite() }
            .maxByOrNull(Location::getTime)
            ?: return
        updateFromLocation(location, isLastKnown = true)
    }

    private fun updateFromLocation(location: Location, isLastKnown: Boolean = false) {
        val accuracy = location.accuracy.takeIf { location.hasAccuracy() && it.isFinite() && it >= 0f } ?: 50f
        val gpsState = if (isLastKnown && System.currentTimeMillis() - location.time > LAST_KNOWN_FRESH_MILLIS) {
            GpsState.Searching
        } else {
            when {
                accuracy <= GPS_GOOD_ACCURACY_METERS -> GpsState.Good
                accuracy <= GPS_MODERATE_ACCURACY_METERS -> GpsState.Moderate
                else -> GpsState.Weak
            }
        }
        mutableState.value = LocationState(
            point = GeoPoint(
                latitude = location.latitude,
                longitude = location.longitude,
                altitudeMeters = location.altitude.takeIf { location.hasAltitude() && it.isFinite() }
                    ?: mutableState.value.point.altitudeMeters,
            ),
            areaName = "当前位置",
            speedKmh = location.speed.takeIf { location.hasSpeed() && it.isFinite() && it >= 0f }
                ?.times(3.6)
                ?: 0.0,
            bearingDegrees = location.bearing.takeIf { location.hasBearing() && it.isFinite() } ?: 0f,
            accuracyMeters = accuracy,
            gpsState = gpsState,
            lastUpdateEpochMillis = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )
    }

    private fun enabledProviders(): List<String> {
        val manager = locationManager ?: return emptyList()
        return buildList {
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (BuildConfig.EMULATOR_UI_MODE) add(EMULATOR_TEST_PROVIDER)
        }
            .filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }
    }

    private fun hasLocationPermission(): Boolean =
        hasFineLocationPermission() || ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private fun hasFineLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        appContext,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    private fun isLastFixStale(thresholdMillis: Long): Boolean =
        System.currentTimeMillis() - mutableState.value.lastUpdateEpochMillis >= thresholdMillis

    private fun updateGpsStateIfChanged(gpsState: GpsState) {
        if (mutableState.value.gpsState == gpsState) return
        mutableState.value = mutableState.value.copy(
            gpsState = gpsState,
            accuracyMeters = when (gpsState) {
                GpsState.Good -> mutableState.value.accuracyMeters.coerceAtMost(GPS_GOOD_ACCURACY_METERS)
                GpsState.Moderate -> mutableState.value.accuracyMeters.coerceAtLeast(GPS_GOOD_ACCURACY_METERS)
                GpsState.Weak -> mutableState.value.accuracyMeters.coerceAtLeast(GPS_MODERATE_ACCURACY_METERS)
                GpsState.Lost -> 99f
                GpsState.Searching -> 50f
            },
        )
    }

    private companion object {
        const val LOCATION_INTERVAL_MILLIS = 2_000L
        const val LOCATION_MIN_INTERVAL_MILLIS = 1_000L
        const val LOCATION_MIN_DISTANCE_METERS = 1.5f
        const val LOCATION_WATCHDOG_INTERVAL_MILLIS = 5_000L
        const val LOCATION_WEAK_AFTER_MILLIS = 15_000L
        const val LOCATION_LOST_AFTER_MILLIS = 30_000L
        const val LAST_KNOWN_FRESH_MILLIS = 120_000L
        const val GPS_GOOD_ACCURACY_METERS = 10f
        const val GPS_MODERATE_ACCURACY_METERS = 25f
        const val EMULATOR_TEST_PROVIDER = "wearmap_test"
    }
}
