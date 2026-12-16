package com.stillecho.wearmap.ui.components

import com.stillecho.wearmap.domain.model.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class MapGeometryTest {
    private val first = GeoPoint(30.0, 120.0)
    private val second = GeoPoint(31.0, 121.0)
    private val third = GeoPoint(32.0, 122.0)
    private val gap = GeoPoint(Double.NaN, Double.NaN)

    @Test fun preservesGapsAndSinglePointSegments() {
        val result = prepareTrack(listOf(gap, first, second, gap, gap, third, gap), null) { it }
        assertEquals(listOf(listOf(first, second), listOf(third)), result.segments)
    }

    @Test fun appendingConvertsOnlyNewPointsAndReusesClosedSegments() {
        val original = listOf(first, second, gap, third)
        val previous = prepareTrack(original, null) { it }
        var conversions = 0
        val result = prepareTrack(original + first, previous) { conversions++; it }
        assertEquals(1, conversions)
        assertSame(previous.segments.first(), result.segments.first())
        assertEquals(listOf(third, first), result.segments.last())
        assertEquals(listOf(third), previous.segments.last())
    }

    @Test fun appendingGapDoesNotRebuildCompletedSegment() {
        val previous = prepareTrack(listOf(first, second), null) { it }
        val result = prepareTrack(previous.source + gap, previous) { it }
        assertSame(previous.segments.first(), result.segments.first())
        val resumed = prepareTrack(result.source + third, result) { it }
        assertEquals(listOf(listOf(first, second), listOf(third)), resumed.segments)
    }

    @Test fun editedPrefixOrShorterTrackRebuildsGeometry() {
        val previous = prepareTrack(listOf(first, second), null) { it }
        assertEquals(listOf(listOf(third, second, first)),
            prepareTrack(listOf(third, second, first), previous) { it }.segments)
        assertEquals(listOf(listOf(first)), prepareTrack(listOf(first), previous) { it }.segments)
        assertTrue(prepareTrack(emptyList(), previous) { it }.segments.isEmpty())
    }

    @Test fun unchangedTrackReusesGeometry() {
        val previous = prepareTrack(listOf(first, second), null) { it }
        assertSame(previous, prepareTrack(previous.source.toList(), previous) { error("Unexpected conversion") })
    }

    @Test fun longTrackAppendDoesNotReconvertExistingPoints() {
        val points = List(10_000) { index -> GeoPoint(30.0 + index * 0.00001, 120.0) }
        val previous = prepareTrack(points, null) { it }
        var conversions = 0
        val result = prepareTrack(points + third, previous) { conversions++; it }
        assertEquals(1, conversions)
        assertEquals(10_001, result.segments.single().size)
    }

    @Test fun routeProgressConvertsOnlySplitPoint() {
        var conversions = 0
        val route = prepareRoute(listOf(first, second, third), null) { it }
        val segments = splitRoute(route, 0.25f) { conversions++; it }
        assertEquals(1, conversions)
        assertEquals(GeoPoint(30.5, 120.5), segments.completed.last())
        assertEquals(segments.completed.last(), segments.remaining.first())
        assertSame(route, prepareRoute(route.source, route) { error("Unexpected conversion") })
    }

    @Test fun routeEndpointsAndInvalidProgressRemainSafe() {
        val route = prepareRoute(listOf(first, second), null) { it }
        assertSame(route.positions, splitRoute(route, -1f) { it }.remaining)
        assertSame(route.positions, splitRoute(route, 2f) { it }.completed)
        assertSame(route.positions, splitRoute(route, Float.NaN) { it }.remaining)
        assertTrue(splitRoute(prepareRoute(emptyList<GeoPoint>(), null) { it }, 0.5f) { it }.remaining.isEmpty())
    }
}
