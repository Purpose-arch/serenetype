package com.serenetype.keyboard.voice

import androidx.compose.runtime.Immutable
import com.serenetype.keyboard.data.KeyboardConfig
import kotlinx.coroutines.flow.StateFlow

@Immutable
sealed interface VoiceEngineState {
    data object Idle : VoiceEngineState
    data object LoadingModel : VoiceEngineState
    data class Listening(val rms: Float = 0f) : VoiceEngineState
    data class Processing(val partialText: String = "") : VoiceEngineState
    data class Error(val message: String) : VoiceEngineState
}

interface VoiceRecognizerEngine {
    val state: StateFlow<VoiceEngineState>
    fun start(config: KeyboardConfig)
    fun stop()
    fun cancel()
    fun release()
}
