package ir.nava.player.playback

import android.content.Context
import android.hardware.camera2.CameraManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Watches whether any camera is currently in use by another app.
 *
 * While a camera app is recording, Android hands the recorder a transient
 * audio focus request. Most players obey it and stop the music, which is why
 * filming with music in the background usually fails. Nava listens here and
 * deliberately keeps playing while the camera is busy.
 */
object CameraMonitor {

    private val _inUse = MutableStateFlow(false)
    val inUse: StateFlow<Boolean> = _inUse.asStateFlow()

    private val busyCameras = mutableSetOf<String>()
    private var registered = false

    fun ensureStarted(context: Context) {
        if (registered) return
        val manager = runCatching {
            context.applicationContext.getSystemService(CameraManager::class.java)
        }.getOrNull() ?: return

        val callback = object : CameraManager.AvailabilityCallback() {
            override fun onCameraUnavailable(cameraId: String) {
                synchronized(busyCameras) {
                    busyCameras.add(cameraId)
                    _inUse.value = busyCameras.isNotEmpty()
                }
            }

            override fun onCameraAvailable(cameraId: String) {
                synchronized(busyCameras) {
                    busyCameras.remove(cameraId)
                    _inUse.value = busyCameras.isNotEmpty()
                }
            }
        }

        registered = runCatching {
            manager.registerAvailabilityCallback(context.mainExecutor, callback)
            true
        }.getOrDefault(false)
    }
}
