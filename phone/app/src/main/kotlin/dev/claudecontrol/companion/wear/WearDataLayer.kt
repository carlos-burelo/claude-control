package dev.claudecontrol.companion.wear

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Publica el resumen de consumo como DataItem para que lo reciba el reloj. */
object WearDataLayer {
    private const val TIMEOUT_SECONDS = 15L

    suspend fun push(context: Context, payload: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val request = PutDataMapRequest.create(PATH_USAGE)
            request.dataMap.putString("payload", payload)
            request.dataMap.putLong("pushedAt", System.currentTimeMillis())
            Tasks.await(
                Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent()),
                TIMEOUT_SECONDS,
                TimeUnit.SECONDS,
            )
            true
        }.getOrDefault(false)
    }
}
