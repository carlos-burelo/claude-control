package dev.claudecontrol.claude_usage

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import java.util.concurrent.TimeUnit

/** Acceso a Wear Data Layer: recibe el DataItem del teléfono y le envía peticiones. */
internal class WearDataBridge(context: Context) {
    private val appContext = context.applicationContext
    private var dataClient: DataClient? = null
    private var listener: DataClient.OnDataChangedListener? = null

    fun start(onPayload: (String) -> Unit) {
        val callback = DataClient.OnDataChangedListener { events -> handleDataEvents(events, onPayload) }
        runCatching {
            val client = Wearable.getDataClient(appContext)
            client.addListener(callback)
            dataClient = client
            listener = callback
        }
    }

    fun stop() {
        val client = dataClient
        val activeListener = listener
        if (client != null && activeListener != null) {
            runCatching { client.removeListener(activeListener) }
        }
        dataClient = null
        listener = null
    }

    private fun handleDataEvents(events: DataEventBuffer, onPayload: (String) -> Unit) {
        try {
            for (event in events) {
                if (event.type != DataEvent.TYPE_CHANGED) continue
                val item = event.dataItem
                if (item.uri.path != PATH_USAGE) continue
                val payload = DataMapItem.fromDataItem(item).dataMap.getString("payload")
                if (!payload.isNullOrEmpty()) {
                    saveLatestPayload(appContext, payload)
                    UsageWearListenerService.requestTileUpdate(appContext)
                    onPayload(payload)
                }
            }
        } finally {
            events.release()
        }
    }

    /** Lee el DataItem más reciente de Play Services o, si no, la caché local. */
    fun readLatestPayload(): String? {
        runCatching {
            val items = Tasks.await(
                Wearable.getDataClient(appContext).getDataItems(Uri.parse("wear://*/$PATH_USAGE")),
                READ_TIMEOUT_SECONDS,
                TimeUnit.SECONDS,
            )
            var bestPayload: String? = null
            var bestTimestamp = -1L
            for (item in items) {
                if (item.uri.path != PATH_USAGE) continue
                val dataMap = DataMapItem.fromDataItem(item).dataMap
                val payload = dataMap.getString("payload")
                val timestamp = dataMap.getLong("pushedAt", 0L)
                if (!payload.isNullOrEmpty() && timestamp >= bestTimestamp) {
                    bestTimestamp = timestamp
                    bestPayload = payload
                }
            }
            items.release()
            if (bestPayload != null) {
                saveLatestPayload(appContext, bestPayload)
                UsageWearListenerService.requestTileUpdate(appContext)
                return bestPayload
            }
        }
        return latestPayload(appContext)
    }

    /** Envía `/request_usage` a los nodos conectados. Devuelve true si se envió a alguno. */
    fun requestPhoneSync(): Boolean = runCatching {
        val nodes = Tasks.await(
            Wearable.getNodeClient(appContext).connectedNodes,
            NODE_TIMEOUT_SECONDS,
            TimeUnit.SECONDS,
        )
        if (nodes.isEmpty()) return@runCatching false
        var sent = 0
        for (node in nodes) {
            runCatching {
                Tasks.await(
                    Wearable.getMessageClient(appContext).sendMessage(node.id, PATH_REQUEST, ByteArray(0)),
                    NODE_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS,
                )
                sent++
            }
        }
        sent > 0
    }.getOrDefault(false)

    companion object {
        private const val READ_TIMEOUT_SECONDS = 8L
        private const val NODE_TIMEOUT_SECONDS = 6L
    }
}
