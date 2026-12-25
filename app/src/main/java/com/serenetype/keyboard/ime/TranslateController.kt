package com.serenetype.keyboard.ime

import android.view.inputmethod.ExtractedTextRequest
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.translate.TranslationRegistry
import com.serenetype.keyboard.translate.TranslationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private val translateInFlight = AtomicBoolean(false)

internal fun TextInputProcessor.translateTextAsync(
    scope: CoroutineScope,
    config: KeyboardConfig,
) {
    if (BuildConfig.IS_OFFLINE_BUILD) return
    if (isPasswordProvider() || isIncognitoProvider()) return
    val ic = icProvider() ?: return
    if (!translateInFlight.compareAndSet(false, true)) return

    var original = runCatching { ic.getSelectedText(0)?.toString() }.getOrNull().orEmpty()
    val hadSelection = original.isNotEmpty()
    if (!hadSelection) {
        val extracted = runCatching { ic.getExtractedText(ExtractedTextRequest(), 0) }.getOrNull()
        val extractedText = extracted?.text?.toString().orEmpty()
        if (extractedText.isNotEmpty()) {
            original = extractedText
        } else {
            val before = runCatching { ic.getTextBeforeCursor(4000, 0)?.toString() }.getOrNull().orEmpty()
            val after = runCatching { ic.getTextAfterCursor(4000, 0)?.toString() }.getOrNull().orEmpty()
            if (before.length >= 4000 || after.length >= 4000) {
                translateInFlight.set(false)
                return
            }
            original = before + after
        }
    }

    if (original.isBlank()) {
        translateInFlight.set(false)
        return
    }

    val providerId = config.translateProviderId
    val sourceLang = config.translateSourceLang
    val targetLang = config.translateTargetLang

    scope.launch(Dispatchers.IO) {
        try {
            val result = TranslationRegistry.translate(
                text = original,
                providerId = providerId,
                sourceLang = sourceLang,
                targetLang = targetLang,
            )
            if (result is TranslationResult.Success && result.translatedText.isNotEmpty()) {
                val translated = result.translatedText
                withContext(Dispatchers.Main) {
                    if (isPasswordProvider() || isIncognitoProvider()) return@withContext
                    val liveIc = icProvider() ?: return@withContext
                    val liveSelected = runCatching { liveIc.getSelectedText(0)?.toString() }.getOrNull().orEmpty()
                    val stillMatches = if (hadSelection) {
                        liveSelected == original
                    } else if (liveSelected.isNotEmpty()) {
                        false
                    } else {
                        val liveExtracted = runCatching { liveIc.getExtractedText(ExtractedTextRequest(), 0)?.text?.toString() }.getOrNull()
                        if (liveExtracted != null) {
                            liveExtracted == original
                        } else {
                            val b = runCatching { liveIc.getTextBeforeCursor(4000, 0)?.toString() }.getOrNull().orEmpty()
                            val a = runCatching { liveIc.getTextAfterCursor(4000, 0)?.toString() }.getOrNull().orEmpty()
                            (b + a) == original
                        }
                    }
                    if (!stillMatches) return@withContext

                    markSelfEdit()
                    liveIc.withBatchEdit {
                        if (!hadSelection) {
                            runCatching { liveIc.performContextMenuAction(android.R.id.selectAll) }
                        }
                        liveIc.commitText(translated, 1)
                    }
                    editorCache.invalidate()
                    session.resetAll()
                    clearCandidates()
                    pushUndo(original, translated)
                }
            }
        } finally {
            translateInFlight.set(false)
        }
    }
}
