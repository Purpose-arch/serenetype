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
    val ic = icProvider() ?: return
    if (!translateInFlight.compareAndSet(false, true)) return

    var original = runCatching { ic.getSelectedText(0)?.toString() }.getOrNull().orEmpty()
    val hadSelection = original.isNotEmpty()
    if (!hadSelection) {
        runCatching { ic.performContextMenuAction(android.R.id.selectAll) }
        val extracted = runCatching { ic.getExtractedText(ExtractedTextRequest(), 0) }.getOrNull()
        original = extracted?.text?.toString().orEmpty()
        if (original.isEmpty()) {
            val before = runCatching { ic.getTextBeforeCursor(4000, 0)?.toString() }.getOrNull().orEmpty()
            val after = runCatching { ic.getTextAfterCursor(4000, 0)?.toString() }.getOrNull().orEmpty()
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
                    val liveIc = icProvider() ?: return@withContext
                    markSelfEdit()
                    liveIc.withBatchEdit {
                        if (!hadSelection && !liveIc.getSelectedText(0).isNullOrEmpty()) {
                            // Selection from selectAll is still active; commitText replaces it.
                            liveIc.commitText(translated, 1)
                        } else if (hadSelection) {
                            liveIc.commitText(translated, 1)
                        } else {
                            // Fallback if editor cleared selection during request.
                            runCatching { liveIc.performContextMenuAction(android.R.id.selectAll) }
                            liveIc.commitText(translated, 1)
                        }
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
