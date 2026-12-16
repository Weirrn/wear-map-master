package com.stillecho.wearmap.feature.tile

import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class WearMapTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val content = LayoutElementBuilders.Column.Builder()
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("WearMap")
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("回家 · 公司")
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("开始步行记录")
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("继续当前任务")
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("最近 3.84 km · 32:15")
                    .build(),
            )
            .build()
        val layout = LayoutElementBuilders.Layout.Builder().setRoot(content).build()
        val timeline = TimelineBuilders.Timeline.Builder()
            .addTimelineEntry(TimelineBuilders.TimelineEntry.Builder().setLayout(layout).build())
            .build()
        return Futures.immediateFuture(
            TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setTileTimeline(timeline)
                .build(),
        )
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> = Futures.immediateFuture(
        ResourceBuilders.Resources.Builder()
            .setVersion(RESOURCES_VERSION)
            .build(),
    )

    private companion object {
        const val RESOURCES_VERSION = "1"
    }
}
