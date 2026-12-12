package com.serenetype.keyboard.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import com.serenetype.keyboard.voice.ExternalVoiceBridge
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface VoiceBridgeEvent {
    data class PermissionResult(val granted: Boolean) : VoiceBridgeEvent
    data class SpeechResult(val text: String) : VoiceBridgeEvent
}

object VoiceBridgeEvents {
    private val _events = MutableSharedFlow<VoiceBridgeEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<VoiceBridgeEvent> = _events.asSharedFlow()

    fun emit(event: VoiceBridgeEvent) {
        _events.tryEmit(event)
    }
}

class VoicePermissionActivity : Activity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val EXTRA_TARGET_PACKAGE = "target_package"
        const val MODE_PERMISSION = "permission"
        const val MODE_RECOGNIZE_SPEECH = "recognize_speech"
        private const val REQ_AUDIO = 4101
        private const val REQ_SPEECH = 4102
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.getStringExtra(EXTRA_MODE) ?: MODE_PERMISSION) {
            MODE_RECOGNIZE_SPEECH -> launchSpeechIntent()
            else -> requestMicPermission()
        }
    }

    private fun requestMicPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            VoiceBridgeEvents.emit(VoiceBridgeEvent.PermissionResult(true))
            finish()
            return
        }
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_AUDIO)
    }

    private fun launchSpeechIntent() {
        val targetPkg = intent?.getStringExtra(EXTRA_TARGET_PACKAGE)
        val speechIntent = ExternalVoiceBridge.buildSpeechRecognizerIntent(targetPkg)
        val fallbackIntent = ExternalVoiceBridge.buildSpeechRecognizerIntent(null)
        val ok = runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(speechIntent, REQ_SPEECH)
            true
        }.getOrElse {
            runCatching {
                @Suppress("DEPRECATION")
                startActivityForResult(fallbackIntent, REQ_SPEECH)
                true
            }.getOrDefault(false)
        }
        if (!ok) {
            finish()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_AUDIO) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            VoiceBridgeEvents.emit(VoiceBridgeEvent.PermissionResult(granted))
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK) {
            val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                VoiceBridgeEvents.emit(VoiceBridgeEvent.SpeechResult(text))
            }
        }
        finish()
    }
}
