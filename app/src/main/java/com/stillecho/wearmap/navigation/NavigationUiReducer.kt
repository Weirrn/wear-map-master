package com.stillecho.wearmap.navigation

data class NavigationUiModel(
    val active: Boolean = false,
    val rerouting: Boolean = false,
    val arrived: Boolean = false,
    val nextRoadName: String = "",
    val nextActionDistanceMeters: Int = 0,
    val remainingDistanceMeters: Int = 0,
    val remainingTimeSeconds: Int = 0,
)

sealed interface NavigationUiEvent {
    data object Started : NavigationUiEvent
    data class GuidanceUpdated(
        val nextRoadName: String,
        val nextActionDistanceMeters: Int,
        val remainingDistanceMeters: Int,
        val remainingTimeSeconds: Int,
    ) : NavigationUiEvent

    data object RerouteStarted : NavigationUiEvent
    data object RerouteFinished : NavigationUiEvent
    data object Arrived : NavigationUiEvent
    data object Stopped : NavigationUiEvent
}

object NavigationUiReducer {
    fun reduce(state: NavigationUiModel, event: NavigationUiEvent): NavigationUiModel = when (event) {
        NavigationUiEvent.Started -> NavigationUiModel(active = true)
        is NavigationUiEvent.GuidanceUpdated -> state.copy(
            active = true,
            nextRoadName = event.nextRoadName,
            nextActionDistanceMeters = event.nextActionDistanceMeters.coerceAtLeast(0),
            remainingDistanceMeters = event.remainingDistanceMeters.coerceAtLeast(0),
            remainingTimeSeconds = event.remainingTimeSeconds.coerceAtLeast(0),
        )

        NavigationUiEvent.RerouteStarted -> state.copy(rerouting = true)
        NavigationUiEvent.RerouteFinished -> state.copy(rerouting = false)
        NavigationUiEvent.Arrived -> state.copy(active = false, rerouting = false, arrived = true)
        NavigationUiEvent.Stopped -> NavigationUiModel()
    }
}
