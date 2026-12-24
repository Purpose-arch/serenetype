package com.serenetype.keyboard.voice

import com.serenetype.keyboard.data.SHARED_WHITESPACE_REGEX

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Looper
import android.os.Process
import com.serenetype.keyboard.data.KeyboardConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

class VoiceAudioRecorder(
    private val context: Context,
    private val onPartialText: (String) -> Unit,
    private val onFinalSegment: (String) -> Unit,
    private val onNoModelFound: () -> Unit,
    private val onPermissionRequired: () -> Unit,
    private val onFinishComposing: () -> Unit = {},
) : VoiceRecognizerEngine {

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val FRAME_SAMPLES = 480 // 30 ms at 16 kHz
        const val PRE_BUFFER_FRAMES = 14 // ~420 ms pre-speech ring buffer
        const val MAX_UTTERANCE_FRAMES = 833 // ~25 seconds
        private const val PARTIAL_PREVIEW_WINDOW_FRAMES = 267 // ~8 seconds trailing window for live preview
        private const val SILENCE_PAD_SAMPLES = 2560 // 160 ms leading/trailing pad for Whisper
        private const val LONG_SILENCE_AUTO_STOP_MS = 6_500L

        private val HALLUCINATION_PATTERNS = listOf(
            Regex("^\\[.*\\]$"),
            Regex("^\\(.*\\)$"),
            Regex("^(продолжение следует|субтитры|редактор субтитров|подписывайтесь).*", RegexOption.IGNORE_CASE),
            Regex("^(thank you for watching|thanks for watching|subtitles by|music).*", RegexOption.IGNORE_CASE),
            Regex("^[\\s.,!?…-]+$")
        )

        private val INLINE_ARTIFACT_REGEX = Regex("\\[[^\\]]*\\]|\\([^)]*\\)")

        internal fun sanitizeTranscript(raw: String): String {
            val cleaned = raw
                .replace(INLINE_ARTIFACT_REGEX, " ")
                .trim()
                .replace(SHARED_WHITESPACE_REGEX, " ")
            if (cleaned.isEmpty()) return ""
            if (HALLUCINATION_PATTERNS.any { it.matches(cleaned) }) return ""
            return cleaned
        }

        internal fun computeRms(frame: FloatArray, length: Int = frame.size): Float {
            val count = length.coerceIn(0, frame.size)
            if (count == 0) return 0f
            var sumSq = 0.0
            for (i in 0 until count) {
                val s = frame[i]
                sumSq += s * s
            }
            val rms = sqrt(sumSq / count).toFloat()
            return (rms / 0.16f).coerceIn(0f, 1f)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow<VoiceEngineState>(VoiceEngineState.Idle)
    override val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    @Volatile
    private var activeHandle: Long = 0L

    @Volatile
    private var activeModelPath: String = ""

    private val runningFlag = AtomicBoolean(false)
    private var running: Boolean
        get() = runningFlag.get()
        set(value) { runningFlag.set(value) }

    @Volatile
    private var isFinalizing: Boolean = false

    private val whisperMutex = Mutex()
    @Volatile
    private var recordThread: Thread? = null
    @Volatile
    private var partialJob: Job? = null
    @Volatile
    private var transcribeJob: Job? = null

    @SuppressLint("MissingPermission")
    override fun start(config: KeyboardConfig) {
        if (recordThread?.isAlive == true) return
        if (!runningFlag.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        val modelFile = VoiceModelManager.resolveActiveModelFile(appCtx, config.activeVoiceModelId)
        if (modelFile == null) {
            running = false
            _state.value = VoiceEngineState.Idle
            onNoModelFound()
            return
        }

        val granted = appCtx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            running = false
            _state.value = VoiceEngineState.Idle
            onPermissionRequired()
            return
        }

        _state.value = VoiceEngineState.LoadingModel

        scope.launch(Dispatchers.IO) {
            if (!WhisperNativeBridge.isSupported()) {
                running = false
                _state.value = VoiceEngineState.Error("whisper_native_unavailable")
                return@launch
            }
            val loadOk = whisperMutex.withLock {
                if (!running) return@withLock false
                if (activeHandle == 0L || activeModelPath != modelFile.absolutePath) {
                    if (activeHandle != 0L) {
                        WhisperNativeBridge.release(activeHandle)
                        activeHandle = 0L
                    }
                    val loaded = WhisperNativeBridge.loadModel(modelFile.absolutePath)
                    if (loaded == 0L) {
                        running = false
                        _state.value = VoiceEngineState.Error("whisper_load_failed")
                        return@withLock false
                    }
                    activeHandle = loaded
                    activeModelPath = modelFile.absolutePath
                }
                true
            }
            if (!loadOk) return@launch

            if (!running) return@launch
            startAudioLoop(config)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioLoop(config: KeyboardConfig) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAME_SAMPLES * 4)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            running = false
            _state.value = VoiceEngineState.Error("audio_init_failed")
            return
        }

        _state.value = VoiceEngineState.Listening(0f)

        val thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val shortBuf = ShortArray(FRAME_SAMPLES)
            val floatBuf = FloatArray(FRAME_SAMPLES)
            val preBuffer = Array(PRE_BUFFER_FRAMES) { FloatArray(FRAME_SAMPLES) }
            val preBufferLengths = IntArray(PRE_BUFFER_FRAMES)
            var preHead = 0
            var preCount = 0
            val speechBuffer = VoicePcmBuffer(MAX_UTTERANCE_FRAMES * FRAME_SAMPLES)
            val partialPreviewSamples = PARTIAL_PREVIEW_WINDOW_FRAMES * FRAME_SAMPLES
            val maxUtteranceSamples = MAX_UTTERANCE_FRAMES * FRAME_SAMPLES
            var speechFrameCount = 0

            var inSpeech = false
            var silenceMs = 0L
            var totalIdleSilenceMs = 0L
            var lastPartialFrameCount = 0
            var lastEmittedRms = -1f
            var lastRmsEmitMs = 0L
            val noiseTracker = AdaptiveVadNoiseTracker()
            val vadSilenceThresholdMs = config.voiceVadSilenceMs.coerceIn(500, 1200).toLong()
            val whisperLang = config.activeLanguage.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_').ifBlank { "auto" }

            try {
                runCatching { recorder.startRecording() }.onFailure {
                    running = false
                    _state.value = VoiceEngineState.Error("audio_start_failed")
                    return@Thread
                }

                while (running) {
                    val read = recorder.read(shortBuf, 0, FRAME_SAMPLES)
                    if (read <= 0) continue

                    for (i in 0 until read) {
                        floatBuf[i] = shortBuf[i] / 32768.0f
                    }
                    val rms = computeRms(floatBuf, read)
                    val nowMs = android.os.SystemClock.uptimeMillis()
                    if (kotlin.math.abs(rms - lastEmittedRms) > 0.015f || (nowMs - lastRmsEmitMs) >= 60L) {
                        lastEmittedRms = rms
                        lastRmsEmitMs = nowMs
                        _state.value = VoiceEngineState.Listening(rms)
                    }

                    val vadFrame = if (read == floatBuf.size) floatBuf else floatBuf.copyOf(read)
                    val speechProb = WhisperNativeBridge.vadSpeechProbability(vadFrame)
                    val isSpeechFrame = noiseTracker.evaluateAndTrack(speechProb, rms, inSpeech)

                    if (isSpeechFrame) {
                        totalIdleSilenceMs = 0L
                        silenceMs = 0L
                        if (!inSpeech) {
                            inSpeech = true
                            val startIdx = (preHead - preCount + PRE_BUFFER_FRAMES) % PRE_BUFFER_FRAMES
                            for (p in 0 until preCount) {
                                val idx = (startIdx + p) % PRE_BUFFER_FRAMES
                                speechBuffer.append(preBuffer[idx], preBufferLengths[idx])
                                speechFrameCount++
                            }
                            preCount = 0
                        }
                        speechBuffer.append(floatBuf, read)
                        speechFrameCount++

                        val partialIntervalFrames = when {
                            speechFrameCount >= 500 -> 67 // ~2.0 s for long utterances (>15 s)
                            speechFrameCount >= 200 -> 50 // ~1.5 s for medium utterances (>6 s)
                            else -> 34 // ~1.0 s for short utterances
                        }
                        if (config.voiceStreamingPreview &&
                            !isFinalizing &&
                            partialJob?.isActive != true &&
                            speechFrameCount - lastPartialFrameCount >= partialIntervalFrames
                        ) {
                            lastPartialFrameCount = speechFrameCount
                            val snapshot = prepareAudioForWhisper(speechBuffer.copyTail(partialPreviewSamples))
                            val handle = activeHandle
                            partialJob = scope.launch(Dispatchers.IO) {
                                if (!whisperMutex.tryLock()) return@launch
                                val partial = try {
                                    if (!running || isFinalizing || activeHandle != handle || handle == 0L) ""
                                    else sanitizeTranscript(
                                        WhisperNativeBridge.transcribePcm(handle, snapshot, config.voiceAutoPunctuation, whisperLang)
                                    )
                                } finally {
                                    whisperMutex.unlock()
                                }
                                if (running && !isFinalizing && partial.isNotEmpty()) {
                                    scope.launch(Dispatchers.Main.immediate) { onPartialText(partial) }
                                }
                            }
                        }

                        if (speechBuffer.sampleCount >= maxUtteranceSamples) {
                            val segment = speechBuffer.copyAll()
                            speechBuffer.clear()
                            speechFrameCount = 0
                            lastPartialFrameCount = 0
                            inSpeech = false
                            dispatchFinalSegment(segment, config.voiceAutoPunctuation, whisperLang)
                        }
                    } else {
                        val frameDurationMs = ((read * 1000L) / SAMPLE_RATE_HZ).coerceAtLeast(1L)
                        if (inSpeech) {
                            speechBuffer.append(floatBuf, read)
                            speechFrameCount++
                            silenceMs += frameDurationMs
                            if (silenceMs >= vadSilenceThresholdMs) {
                                val segment = speechBuffer.copyAll()
                                speechBuffer.clear()
                                speechFrameCount = 0
                                lastPartialFrameCount = 0
                                inSpeech = false
                                silenceMs = 0L
                                dispatchFinalSegment(segment, config.voiceAutoPunctuation, whisperLang)
                            }
                        } else {
                            System.arraycopy(floatBuf, 0, preBuffer[preHead], 0, read)
                            preBufferLengths[preHead] = read
                            preHead = (preHead + 1) % PRE_BUFFER_FRAMES
                            if (preCount < PRE_BUFFER_FRAMES) preCount++
                            totalIdleSilenceMs += frameDurationMs
                            if (config.voiceAutoStopOnSilence && totalIdleSilenceMs >= LONG_SILENCE_AUTO_STOP_MS) {
                                running = false
                            }
                        }
                    }
                }

                var dispatchedFinal = false
                if (speechFrameCount >= 5) {
                    val segment = speechBuffer.copyAll()
                    dispatchedFinal = dispatchFinalSegment(segment, config.voiceAutoPunctuation, whisperLang, transitionIdleOnDone = true)
                }
                if (!dispatchedFinal) {
                    scope.launch(Dispatchers.Main.immediate) { onFinishComposing() }
                    _state.value = VoiceEngineState.Idle
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (recordThread === Thread.currentThread()) {
                    recordThread = null
                }
            }
        }, "SereneVoiceAudio")
        recordThread = thread
        thread.start()
    }

    private fun dispatchFinalSegment(
        samples: FloatArray,
        autoPunctuation: Boolean,
        language: String = "auto",
        transitionIdleOnDone: Boolean = false
    ): Boolean {
        val handle = activeHandle
        if (handle == 0L || samples.isEmpty()) return false
        val prepared = prepareAudioForWhisper(samples)
        isFinalizing = true
        partialJob?.cancel()
        val prevJob = transcribeJob
        if (transitionIdleOnDone) {
            _state.value = VoiceEngineState.Processing("")
        }
        transcribeJob = scope.launch(Dispatchers.IO) {
            prevJob?.join()
            try {
                val text = whisperMutex.withLock {
                    if (activeHandle != handle || handle == 0L) ""
                    else sanitizeTranscript(
                        WhisperNativeBridge.transcribePcm(handle, prepared, autoPunctuation, language)
                    )
                }
                if (text.isNotEmpty()) {
                    scope.launch(Dispatchers.Main.immediate) { onFinalSegment(text) }
                } else {
                    scope.launch(Dispatchers.Main.immediate) { onFinishComposing() }
                }
            } finally {
                isFinalizing = false
                if (transitionIdleOnDone && !running) {
                    _state.value = VoiceEngineState.Idle
                }
            }
        }
        return true
    }

    private fun prepareAudioForWhisper(samples: FloatArray): FloatArray {
        if (samples.isEmpty()) return samples
        var peak = 0f
        for (s in samples) {
            val a = kotlin.math.abs(s)
            if (a > peak) peak = a
        }
        val gain = if (peak in 0.002f..0.35f) (0.45f / peak).coerceAtMost(8.0f) else 1.0f
        val padded = FloatArray(SILENCE_PAD_SAMPLES + samples.size + SILENCE_PAD_SAMPLES)
        for (i in samples.indices) {
            padded[SILENCE_PAD_SAMPLES + i] = (samples[i] * gain).coerceIn(-0.98f, 0.98f)
        }
        return padded
    }

    override fun stop() {
        val wasRunning = running
        running = false
        if (!wasRunning || recordThread?.isAlive != true) {
            recordThread = null
            _state.value = VoiceEngineState.Idle
        }
    }

    override fun cancel() {
        running = false
        partialJob?.cancel()
        transcribeJob?.cancel()
        recordThread?.takeIf { it.isAlive }?.interrupt()
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onFinishComposing()
        } else {
            scope.launch(Dispatchers.Main.immediate) { onFinishComposing() }
        }
        _state.value = VoiceEngineState.Idle
    }

    override fun release() {
        val pendingPartial = partialJob
        val pendingTranscribe = transcribeJob
        val pendingThread = recordThread
        cancel()
        scope.launch(Dispatchers.IO) {
            try {
                runCatching { pendingThread?.join(500L) }
                pendingPartial?.join()
                pendingTranscribe?.join()
                whisperMutex.withLock {
                    val h = activeHandle
                    activeHandle = 0L
                    activeModelPath = ""
                    if (h != 0L) {
                        WhisperNativeBridge.release(h)
                    }
                }
            } finally {
                scope.coroutineContext[Job]?.cancel()
            }
        }
    }
}
