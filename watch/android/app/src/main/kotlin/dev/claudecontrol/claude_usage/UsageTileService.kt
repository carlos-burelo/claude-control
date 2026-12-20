package dev.claudecontrol.claude_usage

import android.content.ComponentName
import androidx.concurrent.futures.ResolvableFuture
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture

/** Tile de Wear OS («widget» del carrusel) con el consumo semanal. */
class UsageTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest,
    ): ListenableFuture<TileBuilders.Tile> {
        val payload = latestPayload(this)
        val png = TileArt.render(payload, System.currentTimeMillis())

        val inlineImage = ResourceBuilders.InlineImageResource.Builder()
            .setData(png)
            .setWidthPx(TileArt.SIZE)
            .setHeightPx(TileArt.SIZE)
            .setFormat(ResourceBuilders.IMAGE_FORMAT_UNDEFINED) // PNG autodetectado
            .build()
        val image = LayoutElementBuilders.Image.Builder(requestParams.scope)
            .setImageResource(ResourceBuilders.ImageResource.Builder().setInlineResource(inlineImage).build())
            .setWidth(expand())
            .setHeight(expand())
            .setContentScaleMode(LayoutElementBuilders.CONTENT_SCALE_MODE_FILL_BOUNDS)
            .build()
        val modifiers = ModifiersBuilders.Modifiers.Builder()
            .setClickable(
                ModifiersBuilders.Clickable.Builder()
                    .setId("open_app")
                    .setOnClick(ActionBuilders.launchAction(ComponentName(this, MainActivity::class.java)))
                    .build(),
            )
            .setSemantics(
                ModifiersBuilders.Semantics.Builder()
                    .setContentDescription(TileArt.descriptionFor(payload))
                    .build(),
            )
            .build()
        val layout = LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setModifiers(modifiers)
            .addContent(image)
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
        return ResolvableFuture.create<TileBuilders.Tile>().apply { set(tile) }
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> {
        val resources = ResourceBuilders.Resources.Builder()
            .setVersion(RESOURCES_VERSION)
            .build()
        return ResolvableFuture.create<ResourceBuilders.Resources>().apply { set(resources) }
    }

    companion object {
        private const val RESOURCES_VERSION = "1"
    }
}
