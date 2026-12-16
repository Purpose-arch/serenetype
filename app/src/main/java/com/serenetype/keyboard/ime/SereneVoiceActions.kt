package com.serenetype.keyboard.ime

import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.view.inputmethod.InputMethodManager
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.VoiceInputSource
import com.serenetype.keyboard.ui.MainActivity
import com.serenetype.keyboard.voice.ExternalVoiceBridge
import com.serenetype.keyboard.voice.VoiceAudioRecorder
import com.serenetype.keyboard.voice.VoiceEngineState
import com.serenetype.keyboard.voice.VoiceModelManager

internal data class ServiceVoiceAndNavActions(
    val onTriggerVoiceInput: () -> Unit,
    val onStopVoiceDictation: () -> Unit,
    val onDismissVoiceNoModel: () -> Unit,
    val onOpenVoiceModelSettings: () -> Unit,
    val onUseExternalVoice: () -> Unit,
    val onOpenSettings: () -> Unit,
)

internal fun createServiceVoiceAndNavActions(
    context: Context,
    voiceRecorder: VoiceAudioRecorder,
    latestConfigProvider: () -> KeyboardConfig,
    immProvider: () -> InputMethodManager?,
    windowTokenProvider: () -> IBinder?,
    onShowNoModelPromptChange: (Boolean) -> Unit,
): ServiceVoiceAndNavActions {
    fun launchSettings() {
        context.startActivity(
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    return ServiceVoiceAndNavActions(
        onTriggerVoiceInput = {
            if (voiceRecorder.state.value !is VoiceEngineState.Idle) {
                voiceRecorder.stop()
            } else {
                val cfg = latestConfigProvider()
                when (cfg.voiceInputSource) {
                    VoiceInputSource.WHISPER_LOCAL -> {
                        val model = VoiceModelManager.resolveActiveModelFile(context, cfg.activeVoiceModelId)
                        if (model == null) {
                            onShowNoModelPromptChange(true)
                        } else {
                            onShowNoModelPromptChange(false)
                            voiceRecorder.start(cfg)
                        }
                    }
                    VoiceInputSource.SYSTEM,
                    VoiceInputSource.FUTO_VOICE,
                    VoiceInputSource.WHISPER_IME -> {
                        onShowNoModelPromptChange(false)
                        ExternalVoiceBridge.launchExternalVoice(
                            context,
                            immProvider(),
                            windowTokenProvider(),
                            cfg.voiceInputSource,
                        )
                    }
                }
            }
        },
        onStopVoiceDictation = { voiceRecorder.stop() },
        onDismissVoiceNoModel = { onShowNoModelPromptChange(false) },
        onOpenVoiceModelSettings = {
            onShowNoModelPromptChange(false)
            launchSettings()
        },
        onUseExternalVoice = {
            onShowNoModelPromptChange(false)
            ExternalVoiceBridge.launchExternalVoice(
                context,
                immProvider(),
                windowTokenProvider(),
                VoiceInputSource.SYSTEM,
            )
        },
        onOpenSettings = { launchSettings() },
    )
}

internal fun computeNextShiftState(
    currentShiftState: Int,
    nowUptimeMs: Long,
    lastShiftTapMs: Long,
): Int = when {
    currentShiftState == 1 && nowUptimeMs - lastShiftTapMs < 350L -> 2
    currentShiftState == 2 -> 0
    currentShiftState == 1 -> 0
    else -> 1
}

