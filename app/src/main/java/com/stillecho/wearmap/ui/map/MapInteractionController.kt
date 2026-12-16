package com.stillecho.wearmap.ui.map

import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.MapController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 镜头状态不依赖地图 SDK；触摸、表冠和定位更新共享同一状态。 */
class MapInteractionController : MapController {
    private val mutable = MutableStateFlow(MapRenderState())
    override val state = mutable.asStateFlow()
    override fun setMode(mode: MapMode) { mutable.update { it.copy(mode = mode) } }
    override fun setVisibility(isVisible: Boolean, isRenderingEnabled: Boolean) {
        mutable.update { it.copy(isVisible = isVisible, isRenderingEnabled = isVisible && isRenderingEnabled) }
    }
    override fun onUserInteraction() { mutable.update { it.copy(cameraMode = MapCameraState.FreeExplore) } }
    override fun beginReturnToNavigation(seconds: Int) {
        mutable.update { it.copy(cameraMode = MapCameraState.ReturningToNavigation(seconds.coerceAtLeast(1))) }
    }
    override fun returnToNavigation() {
        mutable.update { it.copy(cameraMode = MapCameraState.FollowNavigation, cameraRequestId = it.cameraRequestId + 1) }
    }
    override fun zoomBy(delta: Float) {
        if (!delta.isFinite()) return
        // 表冠缩放保留跟随，拖动或双指操作才切换为自由查看。
        mutable.update { it.copy(zoomLevel = (it.zoomLevel + delta).coerceIn(3f, 20f)) }
    }
    fun onCameraZoomChanged(zoom: Float) {
        if (!zoom.isFinite()) return
        mutable.update { it.copy(zoomLevel = zoom.coerceIn(3f, 20f)) }
    }
    override fun requestCameraFit() {
        mutable.update { it.copy(cameraMode = MapCameraState.FreeExplore, cameraRequestId = it.cameraRequestId + 1) }
    }
    override fun toggleOrientation() {
        mutable.update { it.copy(orientation = if (it.orientation == MapOrientation.HeadingUp) MapOrientation.NorthUp else MapOrientation.HeadingUp) }
    }
    override fun updateAutoReturn(enabled: Boolean) { mutable.update { it.copy(autoReturnEnabled = enabled) } }
    override fun updateDefaultOrientation(orientation: MapOrientation) { mutable.update { it.copy(orientation = orientation) } }
}
