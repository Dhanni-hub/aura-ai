package com.auraai.app.activation

import android.content.Context
import android.content.Intent
import android.util.Log
import com.aura.ui.host.AuraOverlayPermission
import com.aura.ui.host.AuraRuntime
import com.aura.ui.state.AuraNotice
import com.aura.ui.state.AuraUiState
import com.auraai.app.MainActivity
import com.auraai.app.service.AuraOverlayService

/** Routes activation through the permission gate and the production overlay service. */
object AuraActivationPipeline {
    fun activate(context: Context, source: ActivationSource): ActivationPipelineResult {
        val appContext = context.applicationContext
        if (!AuraOverlayPermission.has(appContext)) {
            val message = "Aura needs Display over other apps permission before it can appear over other apps."
            AuraRuntime.store.update {
                it.copy(state = AuraUiState.ERROR, statusOverride = message, notice = AuraNotice(message))
            }
            try {
                appContext.startActivity(
                    Intent(appContext, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .setAction(AuraOverlayService.ACTION_INTERNAL_ACTIVATION)
                        .putExtra(AuraOverlayService.EXTRA_ACTIVATION_SOURCE, source.name)
                )
            } catch (exception: RuntimeException) {
                Log.e("AuraActivation", "OVERLAY_PERMISSION_ACTIVITY_FAILED source=$source", exception)
                AuraRuntime.store.update {
                    it.copy(
                        state = AuraUiState.ERROR,
                        statusOverride = "Open Aura and grant Display over other apps permission to activate Aura."
                    )
                }
                return ActivationPipelineResult.FAILED
            }
            return ActivationPipelineResult.PERMISSION_REQUIRED
        }
        AuraOverlayService.activate(appContext, source)
        return ActivationPipelineResult.ACTIVATED
    }
}

enum class ActivationPipelineResult {
    ACTIVATED,
    PERMISSION_REQUIRED,
    FAILED
}
