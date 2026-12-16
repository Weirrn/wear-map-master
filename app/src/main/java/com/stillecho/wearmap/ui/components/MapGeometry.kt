package com.stillecho.wearmap.ui.components

import com.stillecho.wearmap.domain.model.GeoPoint
import kotlin.math.floor

internal data class PreparedTrack<Position>(
    val source: List<GeoPoint>,
    val segments: List<List<Position>>,
)

internal fun <Position> prepareTrack(
    points: List<GeoPoint>,
    previous: PreparedTrack<Position>?,
    convert: (GeoPoint) -> Position,
): PreparedTrack<Position> {
    if (previous != null && previous.source == points) return previous
    val appending = previous != null && points.size >= previous.source.size &&
        previous.source.indices.all { previous.source[it] == points[it] }
    val segments = if (appending) previous!!.segments.toMutableList() else mutableListOf()
    var continues = appending && previous!!.source.lastOrNull()?.hasMapCoordinates() == true
    var tail: MutableList<Position>? = null
    val startIndex = if (appending) previous!!.source.size else 0
    for (index in startIndex until points.size) {
        val point = points[index]
        if (point.hasMapCoordinates()) {
            if (tail == null) {
                tail = if (continues) segments.removeAt(segments.lastIndex).toMutableList() else mutableListOf()
            }
            tail.add(convert(point))
            continues = true
        } else {
            tail?.let { segments.add(it) }
            tail = null
            continues = false
        }
    }
    tail?.let { segments.add(it) }
    return PreparedTrack(points, segments)
}

internal data class PreparedRoute<Position>(
    val source: List<GeoPoint>,
    val positions: List<Position>,
)

internal data class RouteSegments<Position>(
    val completed: List<Position>,
    val remaining: List<Position>,
)

internal fun <Position> prepareRoute(
    points: List<GeoPoint>,
    previous: PreparedRoute<Position>?,
    convert: (GeoPoint) -> Position,
): PreparedRoute<Position> =
    if (previous != null && previous.source == points) previous else PreparedRoute(points, points.map(convert))

internal fun <Position> splitRoute(
    route: PreparedRoute<Position>,
    progress: Float,
    convert: (GeoPoint) -> Position,
): RouteSegments<Position> {
    if (route.source.size < 2) return RouteSegments(emptyList(), route.positions)
    val normalized = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    if (normalized <= 0f) return RouteSegments(emptyList(), route.positions)
    if (normalized >= 1f) return RouteSegments(route.positions, emptyList())
    val scaled = normalized * route.source.lastIndex
    val startIndex = floor(scaled).toInt().coerceAtMost(route.source.lastIndex - 1)
    val fraction = scaled - startIndex
    val start = route.source[startIndex]
    val end = route.source[startIndex + 1]
    val split = convert(GeoPoint(
        latitude = start.latitude + (end.latitude - start.latitude) * fraction,
        longitude = start.longitude + (end.longitude - start.longitude) * fraction,
        altitudeMeters = start.altitudeMeters + (end.altitudeMeters - start.altitudeMeters) * fraction,
    ))
    return RouteSegments(
        route.positions.subList(0, startIndex + 1) + split,
        listOf(split) + route.positions.subList(startIndex + 1, route.positions.size),
    )
}

private fun GeoPoint.hasMapCoordinates(): Boolean = latitude.isFinite() && longitude.isFinite()
