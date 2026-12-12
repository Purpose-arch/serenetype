#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <mutex>
#include <cmath>
#include <cstdint>
#include <string>
#include <vector>

#ifdef HAVE_WHISPER_CPP
#include "whisper.h"
#endif

#define LOG_TAG "SereneWhisperJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct WhisperHandle {
#ifdef HAVE_WHISPER_CPP
    whisper_context* ctx = nullptr;
#endif
    std::mutex mu;
    int threads = 2;
};

float computeVadProbability(const float* samples, jsize count) {
    if (!samples || count <= 0) return 0.0f;
    double sumSq = 0.0;
    int zeroCrossings = 0;
    float prev = samples[0];
    for (jsize i = 0; i < count; ++i) {
        const float s = samples[i];
        sumSq += static_cast<double>(s) * static_cast<double>(s);
        if ((s >= 0.0f && prev < 0.0f) || (s < 0.0f && prev >= 0.0f)) {
            ++zeroCrossings;
        }
        prev = s;
    }
    const float rms = static_cast<float>(std::sqrt(sumSq / static_cast<double>(count)));
    const float zcr = static_cast<float>(zeroCrossings) / static_cast<float>(count);
    // Speech band typically sits around 0.01..0.35 RMS with moderate ZCR (0.02..0.28)
    const float energyScore = std::clamp((rms - 0.008f) / 0.045f, 0.0f, 1.0f);
    const float zcrPenalty = (zcr > 0.38f) ? 0.45f : 1.0f;
    return std::clamp(energyScore * zcrPenalty, 0.0f, 1.0f);
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_serenetype_keyboard_voice_WhisperNativeBridge_nativeIsSupported(
        JNIEnv* /* env */,
        jobject /* thiz */) {
#ifdef HAVE_WHISPER_CPP
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

JNIEXPORT jlong JNICALL
Java_com_serenetype_keyboard_voice_WhisperNativeBridge_nativeLoadModel(
        JNIEnv* env,
        jobject /* thiz */,
        jstring modelPath,
        jint threads) {
    if (!modelPath) return 0L;
    const char* rawPath = env->GetStringUTFChars(modelPath, nullptr);
    if (!rawPath) return 0L;
    std::string path(rawPath);
    env->ReleaseStringUTFChars(modelPath, rawPath);

#ifdef HAVE_WHISPER_CPP
    whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    whisper_context* ctx = whisper_init_from_file_with_params(path.c_str(), cparams);
    if (!ctx) {
        LOGE("Failed to load whisper model: %s", path.c_str());
        return 0L;
    }
    auto* handle = new WhisperHandle();
    handle->ctx = ctx;
    handle->threads = std::max(1, std::min(4, static_cast<int>(threads)));
    LOGI("Loaded whisper model (%d threads): %s", handle->threads, path.c_str());
    return reinterpret_cast<jlong>(handle);
#else
    LOGE("whisper.cpp not compiled in this build: %s", path.c_str());
    return 0L;
#endif
}

JNIEXPORT jstring JNICALL
Java_com_serenetype_keyboard_voice_WhisperNativeBridge_nativeTranscribePcm(
        JNIEnv* env,
        jobject /* thiz */,
        jlong handlePtr,
        jfloatArray pcmSamples,
        jboolean autoPunctuation,
        jstring language) {
    if (handlePtr == 0L || !pcmSamples) {
        return env->NewStringUTF("");
    }
    auto* handle = reinterpret_cast<WhisperHandle*>(handlePtr);
    const jsize count = env->GetArrayLength(pcmSamples);
    if (count <= 0) {
        return env->NewStringUTF("");
    }

    std::string langCode = "auto";
    if (language != nullptr) {
        const char* rawLang = env->GetStringUTFChars(language, nullptr);
        if (rawLang != nullptr) {
            if (rawLang[0] != '\0') {
                langCode = rawLang;
            }
            env->ReleaseStringUTFChars(language, rawLang);
        }
    }

    std::vector<float> pcm(static_cast<size_t>(count));
    env->GetFloatArrayRegion(pcmSamples, 0, count, pcm.data());

#ifdef HAVE_WHISPER_CPP
    std::lock_guard<std::mutex> lock(handle->mu);
    if (!handle->ctx) {
        return env->NewStringUTF("");
    }
    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.n_threads = handle->threads;
    params.language = langCode.c_str();
    params.detect_language = false;
    params.translate = false;
    params.no_context = true;
    params.single_segment = false;
    params.print_special = false;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.suppress_blank = true;
    params.suppress_nst = true;
    params.temperature = 0.0f;
    params.no_speech_thold = 0.75f;

    if (!autoPunctuation) {
        params.suppress_regex = "[.,!?;:]";
    }

    if (whisper_full(handle->ctx, params, pcm.data(), static_cast<int>(pcm.size())) != 0) {
        LOGE("whisper_full failed");
        return env->NewStringUTF("");
    }

    std::string out;
    const int nSegments = whisper_full_n_segments(handle->ctx);
    for (int i = 0; i < nSegments; ++i) {
        const float noSpeechProb = whisper_full_get_segment_no_speech_prob(handle->ctx, i);
        if (noSpeechProb > 0.80f) continue;
        const char* segText = whisper_full_get_segment_text(handle->ctx, i);
        if (segText) {
            out += segText;
        }
    }
    return env->NewStringUTF(out.c_str());
#else
    (void)handle;
    (void)autoPunctuation;
    (void)langCode;
    return env->NewStringUTF("");
#endif
}

JNIEXPORT jfloat JNICALL
Java_com_serenetype_keyboard_voice_WhisperNativeBridge_nativeVadSpeechProbability(
        JNIEnv* env,
        jobject /* thiz */,
        jfloatArray pcmFrame) {
    if (!pcmFrame) return 0.0f;
    const jsize count = env->GetArrayLength(pcmFrame);
    if (count <= 0) return 0.0f;
    std::vector<float> frame(static_cast<size_t>(count));
    env->GetFloatArrayRegion(pcmFrame, 0, count, frame.data());
    return computeVadProbability(frame.data(), count);
}

JNIEXPORT void JNICALL
Java_com_serenetype_keyboard_voice_WhisperNativeBridge_nativeRelease(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jlong handlePtr) {
    if (handlePtr == 0L) return;
    auto* handle = reinterpret_cast<WhisperHandle*>(handlePtr);
#ifdef HAVE_WHISPER_CPP
    {
        std::lock_guard<std::mutex> lock(handle->mu);
        if (handle->ctx) {
            whisper_free(handle->ctx);
            handle->ctx = nullptr;
        }
    }
#endif
    delete handle;
}

} // extern "C"
