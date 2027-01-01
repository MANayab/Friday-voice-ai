package io.github.manayab.friday

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import io.github.manayab.friday.core.tools.FlashlightController

class AndroidFlashlightController(context: Context) : FlashlightController {
    private val cameraManager = context.getSystemService(CameraManager::class.java)

    override fun setEnabled(enabled: Boolean) {
        val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: throw IllegalStateException("This device does not have an available camera flash.")

        cameraManager.setTorchMode(cameraId, enabled)
    }
}
