package com.stillecho.wearmap.data.location

import android.content.Context
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.stillecho.wearmap.BuildConfig
import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.LocationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** 高德融合定位输出 GCJ-02，与地图、地点和路线使用同一坐标系。 */
class AmapLocationProvider(private val context: Context, private val scope: CoroutineScope) : LocationProvider {
    private val mutable = MutableStateFlow(LocationState())
    override val state = mutable.asStateFlow()
    private var client: AMapLocationClient? = null
    private var watchdog: Job? = null
    private var started = false

    override fun start() {
        if (started) return
        try {
            if (client == null) {
                AMapLocationClient.updatePrivacyShow(context, true, true)
                AMapLocationClient.updatePrivacyAgree(context, true)
                AMapLocationClient.setApiKey(BuildConfig.AMAP_API_KEY)
                // 应用禁止明文网络，定位请求与地点搜索统一使用 HTTPS。
                AMapLocationClientOption.setLocationProtocol(AMapLocationClientOption.AMapLocationProtocol.HTTPS)
                client = AMapLocationClient(context).apply {
                    setLocationOption(AMapLocationClientOption().apply {
                        setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy)
                        setInterval(2_000)
                        setNeedAddress(true)
                        setLocationCacheEnable(false)
                        setHttpTimeOut(15_000)
                        setMockEnable(false)
                    })
                    setLocationListener { fix ->
                        if (fix == null) return@setLocationListener
                        if (fix.errorCode != 0) {
                            android.util.Log.w("WearMapLocation", "定位失败，错误码=${fix.errorCode}")
                            mutable.update { it.copy(gpsState = GpsState.Lost, errorMessage = "定位失败（${fix.errorCode}）",
                                areaName = if (it.hasFix) it.areaName else "定位失败（${fix.errorCode}），请检查定位与网络") }
                        } else if (!fix.isMock && fix.latitude.isFinite() && fix.longitude.isFinite()) {
                            android.util.Log.d("WearMapLocation", "收到真实定位，精度=${fix.accuracy}，来源=${fix.locationType}")
                            mutable.value = LocationState(
                                point = GeoPoint(fix.latitude, fix.longitude, if (fix.hasAltitude()) fix.altitude else Double.NaN),
                                areaName = fix.address?.takeIf { it.isNotBlank() } ?: "当前位置",
                                accuracyMeters = if (fix.hasAccuracy()) fix.accuracy else Float.NaN,
                                speedKmh = if (fix.hasSpeed()) fix.speed * 3.6 else 0.0,
                                bearingDegrees = if (fix.hasBearing()) fix.bearing else 0f,
                                gpsState = when { fix.accuracy <= 15f -> GpsState.Good; fix.accuracy <= 40f -> GpsState.Moderate; else -> GpsState.Weak },
                                lastUpdateEpochMillis = fix.time,
                            )
                        }
                    }
                }
            }
            mutable.update { it.copy(gpsState = GpsState.Searching, errorMessage = null) }
            client?.startLocation()
            started = true
            watchdog = scope.launch {
                while (isActive) {
                    delay(5_000)
                    if (state.value.hasFix && System.currentTimeMillis() - state.value.lastUpdateEpochMillis > 30_000) {
                        mutable.update { it.copy(gpsState = GpsState.Lost) }
                    }
                }
            }
        } catch (_: Exception) {
            mutable.update { it.copy(areaName = "定位服务不可用，请检查权限与地图配置", errorMessage = "定位服务不可用", gpsState = GpsState.Lost) }
        }
    }
    override fun stop() { client?.stopLocation(); watchdog?.cancel(); started = false }
    override fun simulateGpsCycle() = Unit
    fun destroy() { stop(); client?.onDestroy(); client = null }
}
