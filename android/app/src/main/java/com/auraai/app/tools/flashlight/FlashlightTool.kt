package com.auraai.app.tools.flashlight

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import com.auraai.app.tools.ToolResult

class FlashlightTool(
    context: Context,
    private val onTorchStateChanged: (Boolean) -> Unit,
    private val onTorchUnavailable: () -> Unit
) {
    private val appContext = context.applicationContext

    private val cameraManager = appContext.getSystemService(
        Context.CAMERA_SERVICE
    ) as CameraManager

    private val mainHandler = Handler(Looper.getMainLooper())

    private var flashlightCameraId: String? = findFlashlightCameraId()

    private val torchCallback = object : CameraManager.TorchCallback() {

        override fun onTorchModeChanged(
            cameraId: String,
            enabled: Boolean
        ) {
            if (cameraId == flashlightCameraId) {
                onTorchStateChanged(enabled)
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == flashlightCameraId) {
                onTorchUnavailable()
            }
        }
    }

    init {
        cameraManager.registerTorchCallback(
            torchCallback,
            mainHandler
        )
    }

    fun turnOn(): ToolResult {
        return setTorch(enabled = true)
    }

    fun turnOff(): ToolResult {
        return setTorch(enabled = false)
    }

    fun release() {
        cameraManager.unregisterTorchCallback(torchCallback)
    }

    private fun setTorch(enabled: Boolean): ToolResult {
        if (!appContext.packageManager.hasSystemFeature(
                PackageManager.FEATURE_CAMERA_FLASH
            )
        ) {
            return ToolResult.Failure(
                "This phone does not have a flashlight."
            )
        }

        val cameraId = flashlightCameraId

        if (cameraId == null) {
            return ToolResult.Failure(
                "I could not find an available flashlight camera."
            )
        }

        return try {
            cameraManager.setTorchMode(cameraId, enabled)

            ToolResult.Success(
                if (enabled) {
                    "Turning on flashlight..."
                } else {
                    "Turning off flashlight..."
                }
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "The flashlight could not be changed. Close other camera apps and try again."
            )
        }
    }

    private fun findFlashlightCameraId(): String? {
        return try {
            cameraManager.cameraIdList.firstOrNull { cameraId ->
                val characteristics = cameraManager.getCameraCharacteristics(
                    cameraId
                )

                characteristics.get(
                    CameraCharacteristics.FLASH_INFO_AVAILABLE
                ) == true
            }
        } catch (exception: Exception) {
            null
        }
    }
}
