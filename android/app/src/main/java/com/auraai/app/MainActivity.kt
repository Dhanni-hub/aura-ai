package com.auraai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.auraai.app.assistant.AssistantUiState
import com.auraai.app.tools.ToolResult
import com.auraai.app.tools.flashlight.FlashlightTool
import com.auraai.app.ui.AuraScreen
import com.auraai.app.commands.AuraCommand
import com.auraai.app.commands.CommandRouter
import com.auraai.app.tools.apps.AppLaunchTool
import com.auraai.app.tools.apps.SupportedApps

class MainActivity : AppCompatActivity() {
    private val commandRouter = CommandRouter()

    private lateinit var auraScreen: AuraScreen
    private lateinit var flashlightTool: FlashlightTool
    private lateinit var appLaunchTool: AppLaunchTool

    private var pendingTorchState: Boolean? = null

    private val cameraPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            val requestedState = pendingTorchState
            pendingTorchState = null

            if (granted && requestedState != null) {
                runFlashlightCommand(requestedState)
            } else {
                renderState(
                    AssistantUiState.Error(
                        "Camera permission was denied. Aura needs it to control the flashlight."
                    )
                )
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auraScreen = AuraScreen(
            context = this,
            onTurnOnFlashlight = {
                requestFlashlightChange(enabled = true)
            },
            onTurnOffFlashlight = {
                requestFlashlightChange(enabled = false)
            },
            onRunTypedCommand = { input ->
                handleTypedCommand(input)
            }
        )

        flashlightTool = FlashlightTool(
            context = this,
            onTorchStateChanged = { enabled ->
                renderState(
                    AssistantUiState.Success(
                        if (enabled) {
                            "Flashlight is on."
                        } else {
                            "Flashlight is off."
                        }
                    )
                )
            },
            onTorchUnavailable = {
                renderState(
                    AssistantUiState.Error(
                        "The flashlight is unavailable. Close other camera apps and try again."
                    )
                )
            }
        )

        appLaunchTool = AppLaunchTool(this)

        setContentView(auraScreen.rootView)

        renderState(AssistantUiState.Idle)
    }

    override fun onDestroy() {
        flashlightTool.release()
        super.onDestroy()
    }

    private fun runOpenAppCommand(appAlias: String) {
    val supportedApp = SupportedApps.findByAlias(appAlias)

    if (supportedApp == null) {
        renderState(
            AssistantUiState.Error(
                "I can currently open YouTube, Chrome, Google Maps, or Gmail."
            )
        )
        return
    }

    renderState(
        AssistantUiState.Processing(
            "Opening ${supportedApp.displayName}..."
        )
    )

    when (val result = appLaunchTool.open(supportedApp)) {
            is ToolResult.Success -> {
                renderState(
                    AssistantUiState.Success(result.message)
                )
            }

            is ToolResult.Failure -> {
                renderState(
                    AssistantUiState.Error(result.message)
                )
            }
        }
    }

    private fun requestFlashlightChange(enabled: Boolean) {
        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            runFlashlightCommand(enabled)
        } else {
            pendingTorchState = enabled
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun handleTypedCommand(input: String) {
        when (val command = commandRouter.route(input)) {
            AuraCommand.TurnFlashlightOn -> {
                auraScreen.clearCommandInput()
                requestFlashlightChange(enabled = true)
            }

            AuraCommand.TurnFlashlightOff -> {
                auraScreen.clearCommandInput()
                requestFlashlightChange(enabled = false)
            }

            is AuraCommand.OpenApp -> {
                auraScreen.clearCommandInput()
                runOpenAppCommand(command.appAlias)
            }

            AuraCommand.Empty -> {
                renderState(
                    AssistantUiState.Error(
                        "Type a command first."
                    )
                )
            }

            is AuraCommand.Unsupported -> {
                renderState(
                    AssistantUiState.Error(
                        "I do not support that command yet. Try “turn on flashlight” or “turn off flashlight.”"
                    )
                )
            }
        }
    }

    private fun runFlashlightCommand(enabled: Boolean) {
        renderState(
            AssistantUiState.Processing(
                if (enabled) {
                    "Turning on flashlight..."
                } else {
                    "Turning off flashlight..."
                }
            )
        )

        val result = if (enabled) {
            flashlightTool.turnOn()
        } else {
            flashlightTool.turnOff()
        }

        when (result) {
            is ToolResult.Success -> {
                auraScreen.showStatus(result.message)
            }

            is ToolResult.Failure -> {
                renderState(
                    AssistantUiState.Error(result.message)
                )
            }
        }
    }

    private fun renderState(state: AssistantUiState) {
        when (state) {
            AssistantUiState.Idle -> {
                auraScreen.showStatus("Ready to help.")
            }

            is AssistantUiState.Processing -> {
                auraScreen.showStatus(state.message)
            }

            is AssistantUiState.Success -> {
                auraScreen.showStatus(state.message)
            }

            is AssistantUiState.Error -> {
                auraScreen.showStatus(state.message)
            }
        }
    }
}