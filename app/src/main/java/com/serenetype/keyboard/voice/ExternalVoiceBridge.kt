package com.serenetype.keyboard.voice

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.inputmethod.InputMethodManager
import com.serenetype.keyboard.data.VoiceInputSource
import com.serenetype.keyboard.ui.VoicePermissionActivity

enum class ExternalVoiceStatus {
    INSTALLED_ENABLED,
    INSTALLED_NEEDS_ENABLE,
    NOT_INSTALLED
}

object ExternalVoiceBridge {

    private const val FUTO_VOICE_PACKAGE = "org.futo.voiceinput"
    private const val WHISPER_IME_PACKAGE = "org.woheller69.whisper"

    fun packageForSource(source: VoiceInputSource): String? = when (source) {
        VoiceInputSource.FUTO_VOICE -> FUTO_VOICE_PACKAGE
        VoiceInputSource.WHISPER_IME -> WHISPER_IME_PACKAGE
        VoiceInputSource.SYSTEM, VoiceInputSource.WHISPER_LOCAL -> null
    }

    fun checkProviderStatus(context: Context, source: VoiceInputSource): ExternalVoiceStatus {
        val targetPkg = packageForSource(source) ?: return ExternalVoiceStatus.INSTALLED_ENABLED
        val pm = context.packageManager
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(targetPkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(targetPkg, 0)
            }
            true
        }.getOrDefault(false)
        if (!installed) return ExternalVoiceStatus.NOT_INSTALLED

        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return ExternalVoiceStatus.INSTALLED_NEEDS_ENABLE
        val enabled = imm.enabledInputMethodList.any { it.packageName == targetPkg }
        return if (enabled) ExternalVoiceStatus.INSTALLED_ENABLED else ExternalVoiceStatus.INSTALLED_NEEDS_ENABLE
    }

    fun launchExternalVoice(
        context: Context,
        imm: InputMethodManager?,
        windowToken: IBinder?,
        source: VoiceInputSource
    ): Boolean {
        val targetPkg = packageForSource(source)
        if (imm != null && windowToken != null) {
            val matchingIme = imm.enabledInputMethodList.find { info ->
                val pkgMatch = if (targetPkg != null) {
                    info.packageName == targetPkg
                } else {
                    (0 until info.subtypeCount).any { idx ->
                        info.getSubtypeAt(idx).mode.equals("voice", ignoreCase = true)
                    }
                }
                pkgMatch
            }
            if (matchingIme != null) {
                @Suppress("DEPRECATION")
                imm.setInputMethod(windowToken, matchingIme.id)
                return true
            }
        }

        val intent = Intent(context, VoicePermissionActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(VoicePermissionActivity.EXTRA_MODE, VoicePermissionActivity.MODE_RECOGNIZE_SPEECH)
            if (targetPkg != null) {
                putExtra(VoicePermissionActivity.EXTRA_TARGET_PACKAGE, targetPkg)
            }
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun buildSpeechRecognizerIntent(targetPackage: String?): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
    }

    fun openInputMethodSettings(context: Context) {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
