package ua.corvus.dock.feature.actions

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import ua.corvus.dock.core.LocalLog

class TorchController(context: Context) {
    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private var cameraId: String? = null
    private var torchOn = false
    private var registered = false

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == cameraId) torchOn = enabled
        }

        override fun onTorchModeUnavailable(id: String) {
            if (id == cameraId) torchOn = false
        }
    }

    fun register() {
        if (registered) return
        val manager = cameraManager ?: return
        cameraId = findCameraWithFlash(manager)
        try {
            manager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
            registered = true
        } catch (throwable: Throwable) {
            LocalLog.error(OWNER, "torch.register", throwable)
        }
    }

    fun toggle(): Boolean {
        val manager = cameraManager ?: return false
        val id = cameraId ?: findCameraWithFlash(manager)?.also { cameraId = it } ?: return false
        return try {
            manager.setTorchMode(id, !torchOn)
            true
        } catch (throwable: Throwable) {
            LocalLog.error(OWNER, "torch.setTorchMode", throwable)
            false
        }
    }

    fun unregister() {
        torchOn = false
        cameraId = null
        if (!registered) return
        registered = false
        val manager = cameraManager ?: return
        try {
            manager.unregisterTorchCallback(callback)
        } catch (throwable: Throwable) {
            LocalLog.error(OWNER, "torch.unregister", throwable)
        }
    }

    private fun findCameraWithFlash(manager: CameraManager): String? {
        return try {
            manager.cameraIdList.firstOrNull { id ->
                val characteristics = manager.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (throwable: Throwable) {
            LocalLog.error(OWNER, "torch.findCamera", throwable)
            null
        }
    }

    private companion object {
        const val OWNER = "m02-actions"
    }
}
