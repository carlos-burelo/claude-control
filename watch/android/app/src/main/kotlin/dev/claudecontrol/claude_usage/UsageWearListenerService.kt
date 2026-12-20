package dev.claudecontrol.claude_usage

import android.content.Context
import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

/** Recibe DataItems del teléfono aunque la app esté cerrada; actualiza la caché y el Tile. */
class UsageWearListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        var changed = false
        try {
            for (event in dataEvents) {
                if (event.type != DataEvent.TYPE_CHANGED) continue
                val item = event.dataItem
                if (item.uri.path != PATH_USAGE) continue
                val payload = DataMapItem.fromDataItem(item).dataMap.getString("payload")
                if (!payload.isNullOrEmpty()) {
                    saveLatestPayload(applicationContext, payload)
                    changed = true
                }
            }
        } finally {
            dataEvents.release()
        }
        if (changed) requestTileUpdate(applicationContext)
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            runCatching {
                TileService.getUpdater(context).requestUpdate(UsageTileService::class.java)
            }
        }
    }
}
