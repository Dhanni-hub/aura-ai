package com.auraai.app.tools.apps

import android.content.Context
import android.content.Intent
import com.auraai.app.tools.ToolResult

class AppLaunchTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun open(app: SupportedApp): ToolResult {
        val launchIntent = appContext.packageManager
            .getLaunchIntentForPackage(app.packageName)

        if (launchIntent == null) {
            return ToolResult.Failure(
                "${app.displayName} is not installed on this phone."
            )
        }

        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)

            ToolResult.Success(
                "Opening ${app.displayName}..."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open ${app.displayName}. Please try again."
            )
        }
    }
}