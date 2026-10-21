package com.auraai.app.assistant

import android.content.Intent
import android.content.Context
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.util.Log
import com.auraai.app.MainActivity
import com.auraai.app.activation.ActivationSource
import com.auraai.app.service.AuraOverlayService

class AuraVoiceInteractionService : VoiceInteractionService()

class AuraVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession =
        AuraVoiceInteractionSession(this)
}

private class AuraVoiceInteractionSession(
    private val sessionContext: Context,
) : VoiceInteractionSession(sessionContext) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val launchIntent = Intent(sessionContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setAction(AuraOverlayService.ACTION_INTERNAL_ACTIVATION)
            .putExtra(AuraOverlayService.EXTRA_ACTIVATION_SOURCE, ActivationSource.VOICE_INTERACTION_SERVICE.name)
        try {
            startAssistantActivity(launchIntent)
            finish()
        } catch (exception: SecurityException) {
            Log.e(TAG, "ASSISTANT_ACTIVITY_START_DENIED")
            finish()
        } catch (exception: IllegalArgumentException) {
            Log.e(TAG, "ASSISTANT_ACTIVITY_START_INVALID")
            finish()
        }
    }

    private companion object {
        const val TAG = "AuraVoiceAssistant"
    }
}
