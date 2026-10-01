package com.auraai.app.service

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.auraai.app.MainActivity
import com.auraai.app.R
import com.auraai.app.settings.AuraPreferences
import com.auraai.app.settings.VoiceActivationMode
import com.auraai.app.ui.AuraOrbView
import com.auraai.app.ui.AuraVisualState

class AuraOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var orbView: AuraOrbView? = null
    private var transcriptView: TextView? = null

    companion object {
        private const val CHANNEL_ID = "aura_overlay_channel"
        private const val NOTIFICATION_ID = 1001
        const val EXTRA_START_LISTENING = "start_listening"
        @Volatile private var activeService: AuraOverlayService? = null
        @Volatile private var latestState = AuraVisualState.IDLE
        @Volatile private var latestTranscript = ""

        fun updateFloatingUi(state: AuraVisualState, transcript: String? = null) {
            latestState = state
            if (transcript != null) latestTranscript = transcript
            activeService?.renderFloatingUi(state, latestTranscript)
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeService = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        showOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aura Overlay Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Aura Floating Control")
            .setContentText("Aura is ready to help from the overlay.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now) // Placeholder
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun showOverlay() {
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 100
        }

        val context = this
        val dp = { value: Int -> (value * resources.displayMetrics.density).toInt() }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }

        val orb = AuraOrbView(context).apply {
            contentDescription = "Aura floating control"
            setOnClickListener {
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
        }
        orbView = orb

        val transcript = TextView(context).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            maxLines = 3
            setTextColor(if (AuraPreferences.getTheme(context).name == "DARK") Color.WHITE else Color.BLACK)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            visibility = View.GONE
        }
        transcriptView = transcript

        val micButton = TextView(context).apply {
            text = "Tap to talk"
            textSize = 13f
            setTextColor(if (AuraPreferences.getTheme(context).name == "DARK") Color.WHITE else Color.BLACK)
            gravity = Gravity.CENTER
            contentDescription = "Start Aura listening"
            setPadding(dp(12), dp(4), dp(12), dp(4))
            setOnClickListener {
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(EXTRA_START_LISTENING, true)
                }
                startActivity(intent)
            }
        }

        container.addView(orb, LinearLayout.LayoutParams(dp(220), dp(220)))
        container.addView(transcript, LinearLayout.LayoutParams(dp(240), LinearLayout.LayoutParams.WRAP_CONTENT))
        if (AuraPreferences.getVoiceActivationMode(context) == VoiceActivationMode.TAP_TO_TALK) {
            container.addView(micButton, LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        container.setOnClickListener {
            // Optional container click handling
        }

        container.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = layoutParams.x
                        initialY = layoutParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        layoutParams.x = initialX + (event.rawX - initialTouchX).toInt()
                        layoutParams.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(container, layoutParams)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        val diffX = Math.abs(event.rawX - initialTouchX)
                        val diffY = Math.abs(event.rawY - initialTouchY)
                        if (diffX < 10 && diffY < 10) {
                            v.performClick()
                        }
                        return true
                    }
                }
                return false
            }
        })

        overlayView = container
        windowManager.addView(container, layoutParams)
        renderFloatingUi(latestState, latestTranscript)
    }

    private fun renderFloatingUi(state: AuraVisualState, transcript: String) {
        Handler(Looper.getMainLooper()).post {
            orbView?.setVisualState(state)
            transcriptView?.apply {
                text = transcript
                visibility = if (state == AuraVisualState.LISTENING && transcript.isNotBlank()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeService === this) activeService = null
        overlayView?.let { windowManager.removeView(it) }
    }
}
