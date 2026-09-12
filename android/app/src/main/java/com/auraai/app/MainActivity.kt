package com.auraai.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var cameraManager: CameraManager

    private var flashlightCameraId: String? = null
    private var pendingTorchState: Boolean? = null
    private var isTorchOn = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private val torchCallback = object : CameraManager.TorchCallback() {

        override fun onTorchModeChanged(
            cameraId: String,
            enabled: Boolean
        ) {
            if (cameraId == flashlightCameraId) {
                isTorchOn = enabled

                updateStatus(
                    if (enabled) {
                        "Flashlight is on."
                    } else {
                        "Flashlight is off."
                    }
                )
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == flashlightCameraId) {
                updateStatus(
                    "The flashlight is unavailable. Close other camera apps and try again."
                )
            }
        }
    }

    private val cameraPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            val requestedState = pendingTorchState
            pendingTorchState = null

            if (granted && requestedState != null) {
                requestTorchChange(requestedState)
            } else {
                updateStatus(
                    "Camera permission was denied. Aura needs it to control the flashlight."
                )
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraManager = getSystemService(
            Context.CAMERA_SERVICE
        ) as CameraManager

        flashlightCameraId = findFlashlightCameraId()

        cameraManager.registerTorchCallback(
            torchCallback,
            mainHandler
        )

        statusText = TextView(this).apply {
            text = "Ready to help."
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
        }

        val titleText = TextView(this).apply {
            text = "Aura AI"
            textSize = 32f
            gravity = Gravity.CENTER
            setPadding(24, 48, 24, 16)
        }

        val orbText = TextView(this).apply {
            text = "A"
            textSize = 56f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF6C4DFF.toInt())
            setPadding(64, 40, 64, 40)
        }

        val onButton = Button(this).apply {
            text = "Turn On Flashlight"
            setOnClickListener {
                requestTorchChange(true)
            }
        }

        val offButton = Button(this).apply {
            text = "Turn Off Flashlight"
            setOnClickListener {
                requestTorchChange(false)
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(32, 32, 32, 32)

            addView(
                titleText,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            addView(
                orbText,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = 32
                }
            )

            addView(
                statusText,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = 32
                    bottomMargin = 24
                }
            )

            addView(
                onButton,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            addView(
                offButton,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = 16
                }
            )
        }

        setContentView(layout)

        if (flashlightCameraId == null) {
            updateStatus("This phone does not have an available flashlight.")
        }
    }

    override fun onDestroy() {
        cameraManager.unregisterTorchCallback(torchCallback)
        super.onDestroy()
    }

    private fun requestTorchChange(enabled: Boolean) {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            updateStatus("This phone does not have a flashlight.")
            return
        }

        if (flashlightCameraId == null) {
            updateStatus("I could not find an available flashlight camera.")
            return
        }

        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            setFlashlight(enabled)
        } else {
            pendingTorchState = enabled
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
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

    private fun setFlashlight(enabled: Boolean) {
        val cameraId = flashlightCameraId

        if (cameraId == null) {
            updateStatus("I could not find a flashlight camera.")
            return
        }

        try {
            updateStatus(
                if (enabled) {
                    "Turning on flashlight..."
                } else {
                    "Turning off flashlight..."
                }
            )

            cameraManager.setTorchMode(cameraId, enabled)
        } catch (exception: Exception) {
            updateStatus(
                "The flashlight could not be changed. Close other camera apps and try again."
            )
        }
    }

    private fun updateStatus(message: String) {
        runOnUiThread {
            statusText.text = message
        }
    }
}