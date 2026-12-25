package com.serenetype.keyboard.ime

import android.view.inputmethod.ExtractedTextRequest
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.translate.TranslationRegistry
import com.serenetype.keyboard.translate.TranslationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

sealed interface TranslateUiState {
    data object Idle : TranslateUiState
    data class Waiting(val sourceLang: String, val targetLang: String) : TranslateUiState
    data class Done(
        val targetLang: String,
        val original: String,
        val translated: String,
        val tick: Int,
        val reverted: Boolean = false,
    ) : TranslateUiState
    data class Error(val tick: Int) : TranslateUiState
}

internal object TranslateStateBus {
    const val WAITING_DELAY_MS: Long = 250L

    private val _state = MutableStateFlow<TranslateUiState>(TranslateUiState.Idle)
    val state: StateFlow<TranslateUiState> = _state.asStateFlow()

    private val tickCounter = AtomicInteger(0)

    fun nextTick(): Int = tickCounter.incrementAndGet()

    fun set(next: TranslateUiState) {
        _state.value = next
    }

    fun dismissDone() {
        val current = _state.value
        if (current is TranslateUiState.Done || current is TranslateUiState.Error) {
            _state.value = TranslateUiState.Idle
        }
    }

    fun markReverted(from: TranslateUiState.Done) {
        _state.value = from.copy(reverted = true, tick = nextTick())
    }
}

internal object ClipFeedbackBus {
    private val _copyTick = MutableStateFlow(0)
    val copyTick: StateFlow<Int> = _copyTick.asStateFlow()

    private val _pasteTick = MutableStateFlow(0)
    val pasteTick: StateFlow<Int> = _pasteTick.asStateFlow()

    fun emitCopy() {
        _copyTick.value = _copyTick.value + 1
    }

    fun emitPaste() {
        _pasteTick.value = _pasteTick.value + 1
    }
}

private val translateInFlight = AtomicBoolean(false)
@Volatile
private var waitingJob: Job? = null
@Volatile
private var doneResetJob: Job? = null

internal fun TextInputProcessor.handleTranslateOrUndo(
    scope: CoroutineScope,
    config: KeyboardConfig,
) {
    val cur = TranslateStateBus.state.value
    if (cur is TranslateUiState.Done && !cur.reverted &&
        config.translateDoneAnim == com.serenetype.keyboard.data.TranslateDoneAnim.CAPSULE_UNDO
    ) {
        doneResetJob?.cancel()
        handleTopAction("UNDO")
        TranslateStateBus.markReverted(cur)
        doneResetJob = scope.launch {
            delay(520L)
            if (TranslateStateBus.state.value is TranslateUiState.Done) {
                TranslateStateBus.set(TranslateUiState.Idle)
            }
        }
        return
    }
    translateTextAsync(scope, config)
}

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
                TranslateStateBus.set(TranslateUiState.Error(TranslateStateBus.nextTick()))
                scheduleErrorClear(scope)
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
    val holdMs = config.translateDoneHoldMs.toLong().coerceIn(400L, 3000L)

    doneResetJob?.cancel()
    waitingJob?.cancel()
    val completed = AtomicBoolean(false)
    waitingJob = scope.launch {
        delay(TranslateStateBus.WAITING_DELAY_MS)
        if (!completed.get() && translateInFlight.get()) {
            TranslateStateBus.set(TranslateUiState.Waiting(sourceLang, targetLang))
        }
    }

    scope.launch(Dispatchers.IO) {
        try {
            val result = TranslationRegistry.translate(
                text = original,
                providerId = providerId,
                sourceLang = sourceLang,
                targetLang = targetLang,
            )
            completed.set(true)
            waitingJob?.cancel()
            if (result is TranslationResult.Success && result.translatedText.isNotEmpty()) {
                val translated = result.translatedText
                withContext(Dispatchers.Main) {
                    if (isPasswordProvider() || isIncognitoProvider()) {
                        TranslateStateBus.set(TranslateUiState.Idle)
                        return@withContext
                    }
                    val liveIc = icProvider() ?: run {
                        TranslateStateBus.set(TranslateUiState.Idle)
                        return@withContext
                    }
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
                    if (!stillMatches) {
                        TranslateStateBus.set(TranslateUiState.Error(TranslateStateBus.nextTick()))
                        scheduleErrorClear(scope)
                        return@withContext
                    }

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

                    val doneTick = TranslateStateBus.nextTick()
                    TranslateStateBus.set(
                        TranslateUiState.Done(
                            targetLang = targetLang,
                            original = original,
                            translated = translated,
                            tick = doneTick,
                        )
                    )
                    doneResetJob?.cancel()
                    doneResetJob = scope.launch {
                        delay(holdMs)
                        val cur = TranslateStateBus.state.value
                        if (cur is TranslateUiState.Done && cur.tick == doneTick) {
                            TranslateStateBus.set(TranslateUiState.Idle)
                        }
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    TranslateStateBus.set(TranslateUiState.Error(TranslateStateBus.nextTick()))
                    scheduleErrorClear(scope)
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            completed.set(true)
            waitingJob?.cancel()
            withContext(Dispatchers.Main) {
                TranslateStateBus.set(TranslateUiState.Error(TranslateStateBus.nextTick()))
                scheduleErrorClear(scope)
            }
        } finally {
            completed.set(true)
            waitingJob?.cancel()
            translateInFlight.set(false)
        }
    }
}

private fun scheduleErrorClear(scope: CoroutineScope) {
    val errState = TranslateStateBus.state.value
    val tick = (errState as? TranslateUiState.Error)?.tick ?: return
    doneResetJob?.cancel()
    doneResetJob = scope.launch {
        delay(550L)
        val cur = TranslateStateBus.state.value
        if (cur is TranslateUiState.Error && cur.tick == tick) {
            TranslateStateBus.set(TranslateUiState.Idle)
        }
    }
}
