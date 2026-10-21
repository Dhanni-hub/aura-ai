package com.auraai.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.aura.ui.host.AuraOverlayPermission
import com.aura.ui.host.AuraRuntime
import com.aura.ui.redesign.host.AuraRedesignOverlayWindow
import com.aura.ui.state.AuraNotice
import com.aura.ui.state.AuraUiState
import com.aura.ui.theme.AuraSettings
import com.aura.ui.theme.AuraThemeMode
import com.auraai.app.MainActivity
import com.auraai.app.activation.ActivationSource
import com.auraai.app.settings.AuraPreferences
import com.auraai.app.settings.AuraTextSize
import com.auraai.app.settings.AuraTheme

class AuraOverlayService : Service() {
    private var window: AuraRedesignOverlayWindow? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val themeMode = when (AuraPreferences.getTheme(this)) {
            AuraTheme.DARK -> AuraThemeMode.DARK
            AuraTheme.LIGHT -> AuraThemeMode.LIGHT
            AuraTheme.SYSTEM -> AuraThemeMode.SYSTEM
        }
        val textSize = when (AuraPreferences.getTextSize(this)) {
            AuraTextSize.SMALL -> com.aura.ui.theme.AuraTextSize.SMALL
            AuraTextSize.LARGE -> com.aura.ui.theme.AuraTextSize.LARGE
            else -> com.aura.ui.theme.AuraTextSize.DEFAULT
        }
        AuraRuntime.settings = AuraSettings(themeMode = themeMode, textSize = textSize)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_HIDE) {
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForeground(intent?.getBooleanExtra(EXTRA_AUDIO_FOREGROUND, false) == true)

        if (action != ACTION_KEEP_ALIVE) {
            if (!AuraOverlayPermission.has(this)) {
                val message = "Aura needs Display over other apps permission before it can appear over other apps."
                Log.e(TAG, "OVERLAY_SHOW_BLOCKED reason=permission-denied")
                AuraRuntime.store.update {
                    it.copy(state = AuraUiState.ERROR, statusOverride = message, notice = AuraNotice(message))
                }
                stopForeground(true)
                stopSelf()
                return START_NOT_STICKY
            }
            val runtimeWindow = window ?: AuraRedesignOverlayWindow(this).also { window = it }
            if (!runtimeWindow.show()) {
                val message = "Aura cannot display over other apps. Grant Display over other apps permission and try again."
                Log.e(TAG, "OVERLAY_SHOW_FAILED permission=${android.provider.Settings.canDrawOverlays(this)}")
                AuraRuntime.store.update {
                    it.copy(
                        state = AuraUiState.ERROR,
                        statusOverride = message,
                        notice = AuraNotice(message)
                    )
                }
                stopSelf()
                return START_NOT_STICKY
            }
        }

        if (action == ACTION_ACTIVATE) {
            val source = intent?.getStringExtra(EXTRA_ACTIVATION_SOURCE)
            if (source == null || runCatching { ActivationSource.valueOf(source) }.isFailure) {
                Log.e(TAG, "ACTIVATION_REJECTED reason=invalid-source source=$source")
                AuraRuntime.store.setState(AuraUiState.ERROR)
                return START_NOT_STICKY
            }
            val handler = AuraRuntime.activationHandler
            if (handler == null) {
                Log.w(TAG, "ACTIVATION_RUNTIME_BOOTSTRAP source=$source")
                val launch = Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .setAction(ACTION_INTERNAL_ACTIVATION)
                    .putExtra(EXTRA_ACTIVATION_SOURCE, source)
                    .putExtra(EXTRA_BACKGROUND_RUNTIME, true)
                startActivity(launch)
                return START_NOT_STICKY
            }
            try {
                handler(source)
            } catch (exception: RuntimeException) {
                Log.e(TAG, "ACTIVATION_HANDLER_FAILED source=$source", exception)
                AuraRuntime.store.update {
                    it.copy(
                        state = AuraUiState.ERROR,
                        statusOverride = "Aura could not start listening.",
                        notice = AuraNotice("Aura could not start listening.")
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        window?.hide()
        window = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun promoteToForeground(audioRequired: Boolean) {
        val notification = buildNotification()
        val hasRecordPermission = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var serviceTypes = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            if (audioRequired && hasRecordPermission) {
                serviceTypes = serviceTypes or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIFICATION_ID, notification, serviceTypes)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && audioRequired && hasRecordPermission) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Aura is ready")
            .setContentText("Voice activation and the Aura overlay are available.")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aura assistant",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val EXTRA_ACTIVATION_SOURCE = "activation_source"
        const val EXTRA_BACKGROUND_RUNTIME = "background_runtime"
        const val EXTRA_AUDIO_FOREGROUND = "audio_foreground"
        const val ACTION_INTERNAL_ACTIVATION = "com.auraai.app.action.INTERNAL_ACTIVATION"
        private const val ACTION_ACTIVATE = "com.auraai.app.action.ACTIVATE"
        private const val ACTION_KEEP_ALIVE = "com.auraai.app.action.KEEP_ALIVE"
        private const val ACTION_HIDE = "com.auraai.app.action.HIDE"
        private const val CHANNEL_ID = "aura_assistant"
        private const val NOTIFICATION_ID = 4102
        private const val TAG = "AuraOverlayService"

        fun updateOverlayState(state: AuraUiState, message: String? = null) {
            AuraRuntime.store.update { model ->
                model.copy(
                    state = state,
                    statusOverride = message,
                    notice = message?.let(::AuraNotice),
                    transcriptPartial = if (state == AuraUiState.LISTENING) model.transcriptPartial else ""
                )
            }
        }

        fun updateLiveTranscript(stable: String, partial: String) {
            AuraRuntime.store.setLiveTranscript(stable, partial)
        }

        fun updateAudioLevel(levelDb: Float) {
            AuraRuntime.store.audio.mic.submitRecognizerRmsDb(levelDb)
        }

        fun updateAudioActivity(active: Boolean) {
            if (!active) AuraRuntime.store.audio.mic.reset()
        }

        fun show(context: Context) = start(context, Intent(context, AuraOverlayService::class.java))

        fun keepAlive(context: Context, audioRequired: Boolean) {
            start(
                context,
                Intent(context, AuraOverlayService::class.java)
                    .setAction(ACTION_KEEP_ALIVE)
                    .putExtra(EXTRA_AUDIO_FOREGROUND, audioRequired)
            )
        }

        fun activate(context: Context, source: ActivationSource) {
            start(
                context,
                Intent(context, AuraOverlayService::class.java)
                    .setAction(ACTION_ACTIVATE)
                    .putExtra(EXTRA_ACTIVATION_SOURCE, source.name)
                    .putExtra(EXTRA_AUDIO_FOREGROUND, true)
            )
        }

        fun hide(context: Context) {
            context.stopService(Intent(context, AuraOverlayService::class.java))
        }

        private fun start(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
