package com.auraai.app.tools.apps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.auraai.app.tools.ToolResult

class AppManagementTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun openAppInfo(app: LaunchableApp): ToolResult {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        ).apply {
            data = Uri.fromParts(
                "package",
                app.packageName,
                null
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(intent)

            ToolResult.Success(
                "Opened Android settings for ${app.label}."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open Android settings for ${app.label}."
            )
        }
    }
}