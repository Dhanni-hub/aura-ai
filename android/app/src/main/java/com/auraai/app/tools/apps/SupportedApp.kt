package com.auraai.app.tools.apps

data class SupportedApp(
    val id: String,
    val displayName: String,
    val packageName: String,
    val aliases: Set<String>
)
