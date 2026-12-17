package com.serenetype.keyboard.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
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
        private val WHITESPACE_REGEX = Regex("\\s+")

        internal fun sanitizeTranscript(raw: String): String {
            val cleaned = raw
                .replace(INLINE_ARTIFACT_REGEX, " ")
                .trim()
                .replace(WHITESPACE_REGEX, " ")
            if (cleaned.isEmpty()) return ""
            if (HALLUCINATION_PATTERNS.any { it.matches(cleaned) }) return ""
            return cleaned
        }

        internal fun computeRms(frame: FloatArray): Float {
            if (frame.isEmpty()) return 0f
            var sumSq = 0.0
            for (s in frame) sumSq += s * s
            val rms = sqrt(sumSq / frame.size).toFloat()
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

    @Volatile
    private var running: Boolean = false

    @Volatile
    private var isFinalizing: Boolean = false

    private val whisperMutex = Mutex()
    @Volatile
    private var recordThread: Thread? = null
    private var partialJob: Job? = null
    private var transcribeJob: Job? = null

    @SuppressLint("MissingPermission")
    override fun start(config: KeyboardConfig) {
        if (running || recordThread != null) return
        val appCtx = context.applicationContext
        val modelFile = VoiceModelManager.resolveActiveModelFile(appCtx, config.activeVoiceModelId)
        if (modelFile == null) {
            _state.value = VoiceEngineState.Idle
            onNoModelFound()
            return
        }

        val granted = appCtx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _state.value = VoiceEngineState.Idle
            onPermissionRequired()
            return
        }

        running = true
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
            val preBuffer = ArrayDeque<FloatArray>(PRE_BUFFER_FRAMES)
            val speechFrames = ArrayList<FloatArray>(256)

            var inSpeech = false
            var silenceMs = 0L
            var totalIdleSilenceMs = 0L
            var lastPartialFrameCount = 0
            var lastEmittedRms = -1f
            var lastRmsEmitMs = 0L
            val noiseTracker = AdaptiveVadNoiseTracker()
            val vadSilenceThresholdMs = config.voiceVadSilenceMs.coerceIn(500, 1200).toLong()
            val whisperLang = config.activeLanguage.lowercase().substringBefore('-').substringBefore('_').ifBlank { "auto" }

            runCatching { recorder.startRecording() }.onFailure {
                running = false
                recorder.release()
                _state.value = VoiceEngineState.Error("audio_start_failed")
                return@Thread
            }

            try {
                while (running) {
                    val read = recorder.read(shortBuf, 0, FRAME_SAMPLES)
                    if (read <= 0) continue

                    for (i in 0 until read) {
                        floatBuf[i] = shortBuf[i] / 32768.0f
                    }
                    val frameCopy = floatBuf.copyOf(read)
                    val rms = computeRms(frameCopy)
                    val nowMs = android.os.SystemClock.uptimeMillis()
                    if (kotlin.math.abs(rms - lastEmittedRms) > 0.015f || (nowMs - lastRmsEmitMs) >= 60L) {
                        lastEmittedRms = rms
                        lastRmsEmitMs = nowMs
                        _state.value = VoiceEngineState.Listening(rms)
                    }

                    val speechProb = WhisperNativeBridge.vadSpeechProbability(frameCopy)
                    val isSpeechFrame = noiseTracker.evaluateAndTrack(speechProb, rms, inSpeech)

                    if (isSpeechFrame) {
                        totalIdleSilenceMs = 0L
                        silenceMs = 0L
                        if (!inSpeech) {
                            inSpeech = true
                            while (preBuffer.isNotEmpty()) {
                                speechFrames.add(preBuffer.removeFirst())
                            }
                        }
                        speechFrames.add(frameCopy)

                        val partialIntervalFrames = when {
                            speechFrames.size >= 500 -> 67 // ~2.0 s for long utterances (>15 s)
                            speechFrames.size >= 200 -> 50 // ~1.5 s for medium utterances (>6 s)
                            else -> 34 // ~1.0 s for short utterances
                        }
                        if (config.voiceStreamingPreview &&
                            !isFinalizing &&
                            partialJob?.isActive != true &&
                            !whisperMutex.isLocked &&
                            speechFrames.size - lastPartialFrameCount >= partialIntervalFrames
                        ) {
                            lastPartialFrameCount = speechFrames.size
                            val snapshot = prepareAudioForWhisper(flattenTailFrames(speechFrames, PARTIAL_PREVIEW_WINDOW_FRAMES))
                            val handle = activeHandle
                            partialJob = scope.launch(Dispatchers.IO) {
                                val partial = whisperMutex.withLock {
                                    if (!running || isFinalizing || activeHandle != handle || handle == 0L) ""
                                    else sanitizeTranscript(
                                        WhisperNativeBridge.transcribePcm(handle, snapshot, config.voiceAutoPunctuation, whisperLang)
                                    )
                                }
                                if (running && !isFinalizing && partial.isNotEmpty()) {
                                    onPartialText(partial)
                                }
                            }
                        }

                        if (speechFrames.size >= MAX_UTTERANCE_FRAMES) {
                            val segment = flattenFrames(speechFrames)
                            speechFrames.clear()
                            lastPartialFrameCount = 0
                            inSpeech = false
                            dispatchFinalSegment(segment, config.voiceAutoPunctuation, whisperLang)
                        }
                    } else {
                        if (inSpeech) {
                            speechFrames.add(frameCopy)
                            silenceMs += 30L
                            if (silenceMs >= vadSilenceThresholdMs) {
                                val segment = flattenFrames(speechFrames)
                                speechFrames.clear()
                                lastPartialFrameCount = 0
                                inSpeech = false
                                silenceMs = 0L
                                dispatchFinalSegment(segment, config.voiceAutoPunctuation, whisperLang)
                            }
                        } else {
                            if (preBuffer.size >= PRE_BUFFER_FRAMES) {
                                preBuffer.removeFirst()
                            }
                            preBuffer.addLast(frameCopy)
                            totalIdleSilenceMs += 30L
                            if (config.voiceAutoStopOnSilence && totalIdleSilenceMs >= LONG_SILENCE_AUTO_STOP_MS) {
                                running = false
                            }
                        }
                    }
                }

                var dispatchedFinal = false
                if (speechFrames.size >= 5) {
                    val segment = flattenFrames(speechFrames)
                    dispatchedFinal = dispatchFinalSegment(segment, config.voiceAutoPunctuation, whisperLang, transitionIdleOnDone = true)
                }
                if (!dispatchedFinal) {
                    onFinishComposing()
                    _state.value = VoiceEngineState.Idle
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                recordThread = null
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
                    onFinalSegment(text)
                } else {
                    onFinishComposing()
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

    private fun flattenFrames(frames: List<FloatArray>): FloatArray =
        flattenTailFrames(frames, frames.size)

    private fun flattenTailFrames(frames: List<FloatArray>, maxFrames: Int): FloatArray {
        if (frames.isEmpty() || maxFrames <= 0) return FloatArray(0)
        val startIdx = (frames.size - maxFrames).coerceAtLeast(0)
        var total = 0
        for (i in startIdx until frames.size) total += frames[i].size
        val out = FloatArray(total)
        var offset = 0
        for (i in startIdx until frames.size) {
            val f = frames[i]
            f.copyInto(out, offset)
            offset += f.size
        }
        return out
    }

    override fun stop() {
        val wasRunning = running
        running = false
        if (!wasRunning || recordThread == null) {
            recordThread = null
            _state.value = VoiceEngineState.Idle
        }
    }

    override fun cancel() {
        running = false
        partialJob?.cancel()
        transcribeJob?.cancel()
        recordThread = null
        onFinishComposing()
        _state.value = VoiceEngineState.Idle
    }

    override fun release() {
        cancel()
        val h = activeHandle
        activeHandle = 0L
        activeModelPath = ""
        if (h != 0L) {
            scope.launch(Dispatchers.IO) {
                whisperMutex.withLock {
                    WhisperNativeBridge.release(h)
                }
            }
        }
    }
}
