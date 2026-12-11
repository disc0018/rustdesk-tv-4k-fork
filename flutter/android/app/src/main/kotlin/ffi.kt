// ffi.kt

package ffi

import android.content.Context
import java.nio.ByteBuffer

import com.carriez.flutter_hbb.RdClipboardManager

object FFI {
    init {
        System.loadLibrary("rustdesk")
    }

    external fun init(ctx: Context)
    external fun onAppStart(ctx: Context)
    external fun setClipboardManager(clipboardManager: RdClipboardManager)
    external fun startServer(app_dir: String, home_dir: String, custom_client_config: String)
    external fun startService()
    external fun onVideoFrameUpdate(buf: ByteBuffer)
    external fun onAudioFrameUpdate(buf: ByteBuffer)
    external fun translateLocale(localeName: String, input: String): String
    external fun refreshScreen()
    external fun closeAllSessions()
    external fun setFrameRawEnable(name: String, value: Boolean)
    external fun setCodecInfo(info: String)
    external fun getLocalOption(key: String): String
    external fun getBuildinOption(key: String): String
    external fun onClipboardUpdate(clips: ByteBuffer)
    external fun isServiceClipboardEnabled(): Boolean
    external fun setDocumentLogsEnabled(enabled: Boolean)
    external fun setInputServiceOpen(open: Boolean)
    // Experimental TV video surface. The sink is passed as an object so JNI
    // never depends on the application's package name.
    external fun tvSurfaceRegister(sink: Any, session: String, display: Int, peer: String, av1HardwareTest: Boolean, fastTest: Boolean): Boolean
    external fun tvSurfaceUnregister(sink: Any)
    external fun tvSurfaceSetPresented(sink: Any, presented: Boolean)
    external fun tvSurfaceReportHealthy(sink: Any, healthy: Boolean)
    external fun tvSurfaceCountRendered(sink: Any)
    external fun tvSurfaceInjectTestFrame(codec: Int, bytes: ByteArray, key: Boolean, ptsMs: Long)
    external fun tvSurfaceProbeState(): Int
    external fun tvSurfaceProbeOverflow(session: String)
}
