package com.stillecho.wearmap.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class HomePanelStateTest {
    @Test
    fun `折叠状态展开后显示主要操作`() {
        assertEquals(
            HomePanelState.ActionsVisible,
            HomePanelState.Collapsed.expandOneLevel(),
        )
    }

    @Test
    fun `主要操作继续展开后显示常用地点`() {
        assertEquals(
            HomePanelState.PlacesVisible,
            HomePanelState.ActionsVisible.expandOneLevel(),
        )
    }

    @Test
    fun `地点状态继续展开时保持当前层级`() {
        assertEquals(
            HomePanelState.PlacesVisible,
            HomePanelState.PlacesVisible.expandOneLevel(),
        )
    }
}
