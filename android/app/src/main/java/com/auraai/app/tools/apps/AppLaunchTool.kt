package com.auraai.app.tools.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.auraai.app.tools.ToolResult
import java.util.Locale

class AppLaunchTool(
    context: Context
) {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager =
        appContext.packageManager

    fun open(supportedApp: SupportedApp): ToolResult {
        val launchIntent = packageManager.getLaunchIntentForPackage(
            supportedApp.packageName
        )

        if (launchIntent == null) {
            return ToolResult.Failure(
                "${supportedApp.displayName} is not installed on this device."
            )
        }

        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)

            ToolResult.Success(
                "Opening ${supportedApp.displayName}."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open ${supportedApp.displayName}."
            )
        }
    }

    fun findLaunchableApps(query: String): List<LaunchableApp> {
        val normalizedQuery = normalize(query)

        if (normalizedQuery.isBlank()) {
            return emptyList()
        }

        val launcherIntent = Intent(
            Intent.ACTION_MAIN
        ).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val matches = packageManager.queryIntentActivities(
            launcherIntent,
            PackageManager.MATCH_ALL
        )

        return matches
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo
                    ?: return@mapNotNull null

                val label = resolveInfo.loadLabel(packageManager)
                    ?.toString()
                    ?.trim()
                    .orEmpty()

                if (label.isBlank()) {
                    return@mapNotNull null
                }

                LaunchableApp(
                    label = label,
                    packageName = activityInfo.packageName,
                    activityName = activityInfo.name
                )
            }
            .filter { app ->
                app.packageName != appContext.packageName
            }
            .distinctBy { app ->
                "${app.packageName}:${app.activityName}"
            }
            .filter { app ->
                val normalizedLabel = normalize(app.label)
                val normalizedPackage = normalize(
                    app.packageName.substringAfterLast(".")
                )

                normalizedLabel.contains(normalizedQuery) ||
                    normalizedPackage.contains(normalizedQuery)
            }
            .sortedWith(
                compareBy<LaunchableApp> { app ->
                    val normalizedLabel = normalize(app.label)

                    when {
                        normalizedLabel == normalizedQuery -> 0
                        normalizedLabel.startsWith(normalizedQuery) -> 1
                        else -> 2
                    }
                }.thenBy { app ->
                    app.label.lowercase(Locale.US)
                }
            )
            .take(5)
    }

    fun openLaunchableApp(app: LaunchableApp): ToolResult {
        val intent = Intent(
            Intent.ACTION_MAIN
        ).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(
                app.packageName,
                app.activityName
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(intent)

            ToolResult.Success(
                "Opening ${app.label}."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open ${app.label}."
            )
        }
    }

    private fun normalize(value: String): String {
        return value
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}