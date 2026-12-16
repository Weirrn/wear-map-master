package com.stillecho.wearmap.data.real

import android.content.Context
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.core.ServiceSettings
import com.amap.api.services.poisearch.PoiSearch
import com.amap.api.services.route.RouteSearch
import com.stillecho.wearmap.BuildConfig
import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

class AmapPlaceProvider(private val context: Context, private val location: LocationProvider) : PlaceSearchProvider, DestinationRepository {
    private val cache = ConcurrentHashMap<String, PlaceSuggestion>()
    private val preferences = context.getSharedPreferences("real_destinations_v1", Context.MODE_PRIVATE)

    init {
        ServiceSettings.updatePrivacyShow(context, true, true)
        ServiceSettings.updatePrivacyAgree(context, true)
        ServiceSettings.getInstance().apply {
            setApiKey(BuildConfig.AMAP_API_KEY)
            setProtocol(ServiceSettings.HTTPS)
            setConnectionTimeOut(15_000)
            setSoTimeOut(15_000)
        }
    }

    override suspend fun search(query: String): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
        val fix = location.state.value
        check(fix.isFresh()) { "请先获取有效定位，再搜索附近地点" }
        val request = PoiSearch.Query(query.trim(), if (query.isBlank()) "050000|060000|070000|110000|150000" else "", "").apply {
            pageSize = 12
            pageNum = 0
        }
        val search = PoiSearch(context, request)
        search.bound = PoiSearch.SearchBound(LatLonPoint(fix.point.latitude, fix.point.longitude), 10_000)
        val result = search.searchPOI() ?: error("地点服务未返回结果")
        result.pois.orEmpty().mapNotNull { poi ->
            val p = poi.latLonPoint ?: return@mapNotNull null
            PlaceSuggestion(poi.poiId, poi.title.orEmpty(), poi.snippet.orEmpty(), GeoPoint(p.latitude, p.longitude), poi.typeDes.orEmpty())
        }.also { list -> list.forEach { cache[it.id] = it } }
    }

    override suspend fun recentPlaces(): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
        runCatching {
            val array = JSONArray(preferences.getString("recent", "[]"))
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                PlaceSuggestion(item.getString("id"), item.getString("name"), item.getString("address"),
                    GeoPoint(item.getDouble("lat"), item.getDouble("lon")), "最近目的地")
            }.also { list -> list.forEach { cache[it.id] = it } }
        }.getOrDefault(emptyList())
    }
    override suspend fun favoritePlaces() = recentPlaces()
    override suspend fun shortcuts() = recentPlaces()
    override suspend fun getDetails(id: String): Destination? {
        if (!cache.containsKey(id)) recentPlaces()
        return cache[id]?.let { Destination(it.id, it.name, it.address, it.point) }
    }
    override suspend fun remember(destination: Destination) = withContext(Dispatchers.IO) {
        val item = PlaceSuggestion(destination.id, destination.name, destination.address, destination.point, "最近目的地")
        val list = (listOf(item) + recentPlaces().filter { it.id != item.id }).take(12)
        cache[item.id] = item
        val array = JSONArray()
        list.forEach { p -> array.put(JSONObject().put("id", p.id).put("name", p.name).put("address", p.address)
            .put("lat", p.point.latitude).put("lon", p.point.longitude)) }
        check(preferences.edit().putString("recent", array.toString()).commit()) { "无法保存目的地" }
    }
}

class AmapRouteService(private val context: Context, private val location: LocationProvider) {
    private fun fromTo(destination: Destination): RouteSearch.FromAndTo {
        val fix = location.state.value
        check(fix.isFresh()) { "请先获取有效定位，再规划路线" }
        return RouteSearch.FromAndTo(
            LatLonPoint(fix.point.latitude, fix.point.longitude),
            LatLonPoint(destination.point.latitude, destination.point.longitude),
        )
    }

    suspend fun walking(destination: Destination): RoutePlan = routes(destination, RouteMode.Walking).first()

    /** All alternatives come from AMap. Each request is cancellable and off the UI thread. */
    suspend fun routes(destination: Destination, mode: RouteMode): List<RoutePlan> = withContext(Dispatchers.IO) {
        val endpoints = fromTo(destination)
        val search = RouteSearch(context)
        val result = when (mode) {
            RouteMode.Walking -> search.calculateWalkRoute(
                RouteSearch.WalkRouteQuery(endpoints, RouteSearch.WalkMultipath),
            )?.paths.orEmpty().mapIndexedNotNull { i, path ->
                val steps = path.steps.orEmpty().mapIndexed { j, step ->
                    routeStep("walk-$i-$j", step.distance.toInt(), step.road.orEmpty(),
                        step.instruction.orEmpty(), step.action.orEmpty(),
                        step.polyline.orEmpty().toGeo())
                }
                makePlan(destination, RouteMode.Walking, "步行路线 ${i + 1}",
                    path.distance.toInt(), path.duration.toInt(), steps)
            }
            RouteMode.Cycling -> search.calculateRideRoute(
                RouteSearch.RideRouteQuery(endpoints, RouteSearch.RidingRecommend),
            )?.paths.orEmpty().mapIndexedNotNull { i, path ->
                val steps = path.steps.orEmpty().mapIndexed { j, step ->
                    routeStep("bike-$i-$j", step.distance.toInt(), step.road.orEmpty(),
                        step.instruction.orEmpty(), step.action.orEmpty(),
                        step.polyline.orEmpty().toGeo())
                }
                makePlan(destination, RouteMode.Cycling, "骑行路线 ${i + 1}",
                    path.distance.toInt(), path.duration.toInt(), steps)
            }
            RouteMode.Transit -> {
                // BusRouteQuery requires a real city code; never hard-code Guangzhou or another city.
                val geocoder = com.amap.api.services.geocoder.GeocodeSearch(context)
                val fix = location.state.value.point
                fun cityCode(point: GeoPoint): String {
                    val answer = geocoder.getFromLocation(
                        com.amap.api.services.geocoder.RegeocodeQuery(
                            LatLonPoint(point.latitude, point.longitude), 100f,
                            com.amap.api.services.geocoder.GeocodeSearch.AMAP),
                    ) ?: error("无法获取公交规划所需城市信息")
                    return answer.cityCode?.takeIf { it.isNotBlank() }
                        ?: answer.adCode?.takeIf { it.isNotBlank() }
                        ?: error("无法识别公交规划城市")
                }
                val originCity = cityCode(fix)
                val destinationCity = cityCode(destination.point)
                val query = RouteSearch.BusRouteQuery(endpoints, RouteSearch.BusDefault, originCity, 0)
                if (destinationCity != originCity) query.setCityd(destinationCity)
                search.calculateBusRoute(query)?.paths.orEmpty().mapIndexedNotNull { i, path ->
                    val steps = mutableListOf<NavigationStep>()
                    val lineNames = mutableListOf<String>()
                    path.steps.orEmpty().forEachIndexed { j, leg ->
                        leg.walk?.steps.orEmpty().forEachIndexed { k, walk ->
                            val polyline = walk.polyline.orEmpty().toGeo()
                            val instruction = walk.instruction.orEmpty().ifBlank { "步行前往换乘站" }
                            steps += routeStep("transit-walk-$i-$j-$k",
                                walk.distance.toInt(), walk.road.orEmpty(), instruction,
                                walk.action.orEmpty(), polyline)
                        }
                        val line = leg.busLines.orEmpty().firstOrNull() ?: leg.busLine
                        if (line != null) {
                            val name = line.busLineName.orEmpty().substringBefore("(").ifBlank { "公交线路" }
                            lineNames += name
                            val from = line.departureBusStation?.busStationName.orEmpty()
                            val to = line.arrivalBusStation?.busStationName.orEmpty()
                            val rideText = buildString {
                                append("乘 ").append(name)
                                if (from.isNotBlank()) append(" · ").append(from).append("上车")
                                if (to.isNotBlank()) append(" · ").append(to).append("下车")
                                if (line.passStationNum > 0) append(" · ").append(line.passStationNum).append("站")
                            }
                            steps += NavigationStep("transit-bus-$i-$j", Maneuver.Straight,
                                line.distance.toInt(), name, rideText, line.polyline.orEmpty().toGeo())
                        }
                    }
                    val summary = lineNames.joinToString(" → ").ifBlank { "公交换乘方案 ${i + 1}" }
                    makePlan(destination, RouteMode.Transit, summary,
                        path.distance.toInt(), path.duration.toInt(), steps,
                        path.cost.takeIf { it > 0 }, (lineNames.size - 1).coerceAtLeast(0),
                        path.walkDistance.toInt().coerceAtLeast(0))
                }
            }
        }
        result.take(5).ifEmpty { error("高德未提供可用的${mode.label}方案，请尝试其他方式") }
    }

    private fun makePlan(
        destination: Destination, mode: RouteMode, summary: String,
        meters: Int, seconds: Int, steps: List<NavigationStep>,
        fare: Float? = null, transfers: Int? = null, walkingMeters: Int? = null,
    ): RoutePlan? {
        val geometry = steps.flatMap { it.routePoints }.distinctConsecutive()
        // Never show an invented straight-line route as an actual SDK itinerary.
        if (steps.isEmpty() || geometry.size < 2) return null
        val duration = seconds.coerceAtLeast(1)
        return RoutePlan(destination, meters.coerceAtLeast(0), ceil(duration / 60.0).toInt(),
            LocalTime.now().plusSeconds(duration.toLong()).format(DateTimeFormatter.ofPattern("HH:mm")),
            steps + NavigationStep("arrival", Maneuver.Arrive, 0, destination.name, "到达${destination.name}"),
            geometry, duration, mode, summary, fare, transfers, walkingMeters)
    }

    private fun routeStep(
        id: String, meters: Int, road: String, instruction: String, action: String, points: List<GeoPoint>,
    ): NavigationStep = NavigationStep(
        id, when {
            action.contains("左") || instruction.contains("左转") -> Maneuver.TurnLeft
            action.contains("右") || instruction.contains("右转") -> Maneuver.TurnRight
            else -> Maneuver.Straight
        }, meters.coerceAtLeast(0), road, instruction, points,
    )
}

private fun List<LatLonPoint>.toGeo(): List<GeoPoint> = map { GeoPoint(it.latitude, it.longitude) }

private fun List<GeoPoint>.distinctConsecutive(): List<GeoPoint> = fold(mutableListOf()) { result, point ->
    if (result.lastOrNull() != point) result.add(point)
    result
}
