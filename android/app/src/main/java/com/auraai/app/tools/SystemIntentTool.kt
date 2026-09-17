package com.auraai.app.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

class SystemIntentTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun openUrl(url: String): ToolResult {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            ToolResult.Success("Opening ${Uri.parse(url).host ?: "the website"}.")
        } catch (exception: Exception) {
            ToolResult.Failure("I could not find a browser to open $url.")
        }
    }

    fun openSettings(screen: String): ToolResult {
        val intent = when {
            screen == "wifi" -> Intent(Settings.ACTION_WIFI_SETTINGS)
            screen == "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            screen == "location" -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            screen == "battery" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            screen == "language" -> Intent(Settings.ACTION_LOCALE_SETTINGS)
            screen == "mobile_data" -> Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
            screen == "airplane" -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            screen == "network" -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            screen.startsWith("app_info:") -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", resolvePackage(screen.removePrefix("app_info:")), null)
            }
            else -> Intent(Settings.ACTION_SETTINGS)
        }
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            ToolResult.Success("Opening ${screenDescription(screen)}.")
        } catch (exception: Exception) {
            if (screen == "general") return ToolResult.Failure("I could not open Android Settings.")
            try {
                appContext.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                ToolResult.Success("That settings screen is unavailable, so I opened general Settings instead.")
            } catch (fallbackException: Exception) {
                ToolResult.Failure("I could not open Android Settings.")
            }
        }
    }

    fun openPowerMenu(): ToolResult {
        val candidates = listOf(
            Intent("android.intent.action.ACTION_REQUEST_SHUTDOWN").apply {
                putExtra("android.intent.extra.KEY_CONFIRM", true)
            },
            Intent("com.android.internal.intent.action.REQUEST_SHUTDOWN").apply {
                putExtra("android.intent.extra.KEY_CONFIRM", true)
            }
        )

        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
                return ToolResult.Success("Opening power menu.")
            } catch (_: Exception) {
                // Most devices restrict shutdown/restart surfaces to system apps.
            }
        }

        return ToolResult.Failure("Your device doesn’t allow apps to turn off or restart directly. Please use the power button.")
    }

    private fun resolvePackage(value: String): String {
        val normalized = value.trim().lowercase()
        if (normalized == "aura" || normalized == "aura ai") return appContext.packageName
        return try {
            appContext.packageManager.getApplicationInfo(value, 0).packageName
        } catch (exception: Exception) {
            value
        }
    }

    private fun screenDescription(screen: String): String = when (screen) {
        "wifi" -> "Wi-Fi settings"
        "bluetooth" -> "Bluetooth settings"
        "location" -> "Location settings"
        "battery" -> "Battery settings"
        "language" -> "Language settings"
        "mobile_data" -> "mobile network settings"
        "airplane" -> "Airplane mode settings"
        else -> "Settings"
    }
}
