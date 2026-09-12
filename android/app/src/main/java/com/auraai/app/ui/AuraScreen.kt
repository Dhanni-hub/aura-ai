package com.auraai.app.ui

import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.content.Context

class AuraScreen(
    context: Context,
    onTurnOnFlashlight: () -> Unit,
    onTurnOffFlashlight: () -> Unit
) {
    val statusText = TextView(context).apply {
        text = "Ready to help."
        textSize = 18f
        gravity = Gravity.CENTER
        setPadding(24, 24, 24, 24)
    }

    val rootView = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(32, 32, 32, 32)

        val titleText = TextView(context).apply {
            text = "Aura AI"
            textSize = 32f
            gravity = Gravity.CENTER
            setPadding(24, 48, 24, 16)
        }

        val orbText = TextView(context).apply {
            text = "A"
            textSize = 56f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(108, 77, 255))
            setPadding(64, 40, 64, 40)
        }

        val onButton = Button(context).apply {
            text = "Turn On Flashlight"
            setOnClickListener {
                onTurnOnFlashlight()
            }
        }

        val offButton = Button(context).apply {
            text = "Turn Off Flashlight"
            setOnClickListener {
                onTurnOffFlashlight()
            }
        }

        addView(
            titleText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            orbText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 32
            }
        )

        addView(
            statusText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 32
                bottomMargin = 24
            }
        )

        addView(
            onButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            offButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
        )
    }

    fun showStatus(message: String) {
        statusText.text = message
    }
}