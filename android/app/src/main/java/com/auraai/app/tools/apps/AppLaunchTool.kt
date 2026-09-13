package com.auraai.app.tools.apps

import android.content.Context
import android.content.Intent
import com.auraai.app.tools.ToolResult

class AppLaunchTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun openYouTube(): ToolResult {
        return openApplication(
            packageName = "com.google.android.youtube",
            appName = "YouTube"
        )
    }

    private fun openApplication(
        packageName: String,
        appName: String
    ): ToolResult {
        val launchIntent = appContext.packageManager
            .getLaunchIntentForPackage(packageName)

        if (launchIntent == null) {
            return ToolResult.Failure(
                "$appName is not installed on this phone."
            )
        }

        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)

            ToolResult.Success(
                "Opening $appName..."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open $appName. Please try again."
            )
        }
    }
}
