package com.auraai.app.tools.apps

object SupportedApps {

    val YouTube = SupportedApp(
        id = "youtube",
        displayName = "YouTube",
        packageName = "com.google.android.youtube",
        aliases = setOf(
            "youtube"
        )
    )

    val Chrome = SupportedApp(
        id = "chrome",
        displayName = "Chrome",
        packageName = "com.android.chrome",
        aliases = setOf(
            "chrome",
            "google chrome"
        )
    )

    val GoogleMaps = SupportedApp(
        id = "google_maps",
        displayName = "Google Maps",
        packageName = "com.google.android.apps.maps",
        aliases = setOf(
            "maps",
            "google maps"
        )
    )

    val Gmail = SupportedApp(
        id = "gmail",
        displayName = "Gmail",
        packageName = "com.google.android.gm",
        aliases = setOf(
            "gmail",
            "google mail"
        )
    )

    val all: List<SupportedApp> = listOf(
        YouTube,
        Chrome,
        GoogleMaps,
        Gmail
    )

    fun findByAlias(alias: String): SupportedApp? {
        return all.firstOrNull { app ->
            alias in app.aliases
        }
    }
}
