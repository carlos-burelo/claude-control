package dev.claudecontrol.claude_usage

import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.util.concurrent.Executors

/** Actividad Flutter: conecta el bisel giratorio y Wear Data Layer con Dart. */
class MainActivity : FlutterActivity() {
    private var channel: MethodChannel? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var wearBridge: WearDataBridge? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val bridge = WearDataBridge(applicationContext)
        wearBridge = bridge
        channel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).also { methodChannel ->
            methodChannel.setMethodCallHandler { call, result ->
                when (call.method) {
                    "getLatestWearPayload" -> ioExecutor.execute {
                        val payload = bridge.readLatestPayload()
                        mainHandler.post { result.success(payload) }
                    }
                    "requestPhoneSync" -> ioExecutor.execute {
                        val sent = bridge.requestPhoneSync()
                        mainHandler.post { result.success(sent) }
                    }
                    else -> result.notImplemented()
                }
            }
        }
        bridge.start { payload ->
            mainHandler.post { channel?.invokeMethod("onWearData", payload) }
        }
    }

    override fun onDestroy() {
        wearBridge?.stop()
        ioExecutor.shutdown()
        super.onDestroy()
    }

    /** Anillo giratorio del Galaxy Watch (rotary encoder de Wear OS). */
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_SCROLL &&
            event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
        ) {
            val delta = event.getAxisValue(MotionEvent.AXIS_SCROLL)
            if (delta != 0f) {
                channel?.invokeMethod("onRotary", delta.toDouble())
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    companion object {
        private const val CHANNEL = "claude_control/platform"
    }
}
