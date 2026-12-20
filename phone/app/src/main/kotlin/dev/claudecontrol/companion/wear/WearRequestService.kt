package dev.claudecontrol.companion.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import dev.claudecontrol.companion.data.UsageRepository
import kotlinx.coroutines.runBlocking

/**
 * Atiende las peticiones de actualización que envía el reloj (`/request_usage`)
 * aunque la app del teléfono esté cerrada.
 */
class WearRequestService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != PATH_REQUEST) return
        val repository = UsageRepository.get(applicationContext)
        if (!repository.hasSession()) return

        val worker = Thread {
            runBlocking { repository.sync(force = false) }
        }
        worker.start()
        worker.join(MAX_WAIT_MS)
    }

    companion object {
        private const val MAX_WAIT_MS = 15_000L
    }
}
