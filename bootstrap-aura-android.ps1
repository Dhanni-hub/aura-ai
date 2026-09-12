# Aura AI — VS Code PowerShell bootstrap script
# Run this from the Aura repository root, for example: C:\Projects\aura-ai
# It creates a minimal native Android Kotlin project. It does NOT install Gradle or download dependencies.

$ErrorActionPreference = 'Stop'

$androidRoot = Join-Path (Get-Location) 'android'
$javaRoot = Join-Path $androidRoot 'app\src\main\java\com\auraai\app'
$resValues = Join-Path $androidRoot 'app\src\main\res\values'

New-Item -ItemType Directory -Force -Path $javaRoot, $resValues | Out-Null

@'
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "AuraAI"
include(":app")
'@ | Set-Content -Encoding utf8 (Join-Path $androidRoot 'settings.gradle.kts')

@'
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.1.10" apply false
}
'@ | Set-Content -Encoding utf8 (Join-Path $androidRoot 'build.gradle.kts')

@'
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
'@ | Set-Content -Encoding utf8 (Join-Path $androidRoot 'gradle.properties')

@'
sdk.dir=C\:\\Android\\Sdk
'@ | Set-Content -Encoding ascii (Join-Path $androidRoot 'local.properties')

@'
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.auraai.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.auraai.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}
'@ | Set-Content -Encoding utf8 (Join-Path $androidRoot 'app\build.gradle.kts')

@'
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.AuraAI">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
'@ | Set-Content -Encoding utf8 (Join-Path $androidRoot 'app\src\main\AndroidManifest.xml')

@'
<resources>
    <string name="app_name">Aura AI</string>
</resources>
'@ | Set-Content -Encoding utf8 (Join-Path $resValues 'strings.xml')

@'
<resources>
    <style name="Theme.AuraAI" parent="Theme.Material3.DayNight.NoActionBar">
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/black</item>
    </style>
</resources>
'@ | Set-Content -Encoding utf8 (Join-Path $resValues 'themes.xml')

@'
package com.auraai.app

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(
            TextView(this).apply {
                text = "Aura AI\n\nAndroid development environment is ready."
                textSize = 24f
                setPadding(48, 96, 48, 48)
            }
        )
    }
}
'@ | Set-Content -Encoding utf8 (Join-Path $javaRoot 'MainActivity.kt')

@'
# Android / Gradle
.gradle/
build/
**/build/
local.properties
*.iml
.idea/

# Signing / secrets
*.jks
*.keystore
key.properties
.env
.env.*
!.env.example

# Node
node_modules/
dist/

# Editor / OS
.vscode/
.DS_Store
Thumbs.db
*.log
'@ | Set-Content -Encoding utf8 (Join-Path (Get-Location) '.gitignore')

Write-Host "Created Android project at: $androidRoot" -ForegroundColor Green
Get-ChildItem -Recurse -File $androidRoot | Select-Object FullName
