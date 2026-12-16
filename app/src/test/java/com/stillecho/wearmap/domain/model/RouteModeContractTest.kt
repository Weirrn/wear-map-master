package com.stillecho.wearmap.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class RouteModeContractTest {
    @Test fun onlyRequestedModesAreOffered() {
        assertEquals(listOf(RouteMode.Walking, RouteMode.Cycling, RouteMode.Transit), RouteMode.entries)
        assertFalse(RouteMode.entries.any { it.name.contains("Driving", ignoreCase = true) })
    }

    @Test fun transitPlanRetainsRealRouteMetadata() {
        val target = Destination("poi-1", "测试站", "测试地址", GeoPoint(23.0, 113.0))
        val points = listOf(GeoPoint(23.01, 113.01), GeoPoint(23.02, 113.02))
        val plan = RoutePlan(
            destination = target, distanceMeters = 4500, durationMinutes = 24,
            estimatedArrival = "15:00",
            steps = listOf(
                NavigationStep("bus", Maneuver.Straight, 3000, "地铁一号线", "从A站到B站", points),
                NavigationStep("arrival", Maneuver.Arrive, 0, "测试站", "到达"),
            ), routePoints = points, mode = RouteMode.Transit,
            summary = "地铁一号线", fareYuan = 3.0f, transfers = 0, walkingMeters = 300,
        )
        assertEquals(RouteMode.Transit, plan.mode)
        assertEquals(0, plan.transfers)
        assertEquals(300, plan.walkingMeters)
        assertEquals(3.0f, plan.fareYuan)
        assertNotNull(plan.steps.first().routePoints)
    }

    @Test fun legacyWalkingRoutesRemainWalkingByDefault() {
        val target = Destination("poi-2", "目的地", "", GeoPoint(23.0, 113.0))
        val route = RoutePlan(target, 700, 10, "12:20", emptyList(), emptyList())
        assertEquals(RouteMode.Walking, route.mode)
    }
}
