package com.stillecho.wearmap.data.real

import com.stillecho.wearmap.domain.model.GeoPoint
import kotlin.math.*

fun geoDistance(a: GeoPoint, b: GeoPoint): Double {
    val lat = Math.toRadians(b.latitude - a.latitude)
    val lon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(lat / 2).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(lon / 2).pow(2)
    return 12_742_000 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

data class RouteProjection(val distanceFromRoute: Double, val remainingMeters: Double)

/** 投影到实际折线，静止时不会按时间扣减距离。 */
fun projectToRoute(point: GeoPoint, route: List<GeoPoint>): RouteProjection {
    return RouteGeometry(route).project(point)
}

/** 路线不变时复用长度和后缀距离，避免每次定位重新计算球面距离和分配点对。 */
class RouteGeometry(route: List<GeoPoint>) {
    private val points = route.toList()
    private val lengths = DoubleArray((points.size - 1).coerceAtLeast(0)) { geoDistance(points[it], points[it + 1]) }
    private val tails = DoubleArray(lengths.size)
    val totalMeters: Double = lengths.sum()
    init {
        var tail = 0.0
        for (index in lengths.indices.reversed()) {
            tail += lengths[index]
            tails[index] = tail
        }
    }
    fun project(point: GeoPoint): RouteProjection {
        if (points.size < 2 || !point.latitude.isFinite() || !point.longitude.isFinite())
            return RouteProjection(Double.POSITIVE_INFINITY, 0.0)
        var best = Double.POSITIVE_INFINITY
        var remaining = 0.0
        val xScale = 111_195.0 * cos(Math.toRadians(point.latitude))
        for (index in lengths.indices) {
            val a = points[index]
            val b = points[index + 1]
            val ax = (a.longitude - point.longitude) * xScale
            val ay = (a.latitude - point.latitude) * 111_195.0
            val dx = (b.longitude - a.longitude) * xScale
            val dy = (b.latitude - a.latitude) * 111_195.0
            val norm = dx * dx + dy * dy
            val t = if (norm == 0.0) 0.0 else (-(ax * dx + ay * dy) / norm).coerceIn(0.0, 1.0)
            val distance = hypot(ax + t * dx, ay + t * dy)
            if (distance < best) { best = distance; remaining = tails[index] - t * lengths[index] }
        }
        return RouteProjection(best, remaining.coerceAtLeast(0.0))
    }
}
