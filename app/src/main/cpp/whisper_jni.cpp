#include <jni.h>
#include <string>
#include <android/log.h>
#include "whisper.h"

#define TAG   "WhisperJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static whisper_context* g_ctx = nullptr;

extern "C" {

// ── Load model ────────────────────────────────────────────────────────────────
JNIEXPORT jboolean JNICALL
Java_com_malayalamasr_app_WhisperEngine_loadModelNative(
        JNIEnv* env, jobject, jstring jPath) {

    const char* path = env->GetStringUTFChars(jPath, nullptr);
    LOGI("Loading model: %s", path);

    if (g_ctx) { whisper_free(g_ctx); g_ctx = nullptr; }

    whisper_context_params p = whisper_context_default_params();
    p.use_gpu = false;

    g_ctx = whisper_init_from_file_with_params(path, p);
    env->ReleaseStringUTFChars(jPath, path);

    if (!g_ctx) { LOGE("Load failed!"); return JNI_FALSE; }
    LOGI("Model loaded. %s", whisper_print_system_info());
    return JNI_TRUE;
}

// ── Transcribe audio ──────────────────────────────────────────────────────────
JNIEXPORT jstring JNICALL
Java_com_malayalamasr_app_WhisperEngine_transcribeNative(
        JNIEnv* env, jobject, jfloatArray jAudio) {

    if (!g_ctx) return env->NewStringUTF("[Error: Model not loaded]");

    jsize  n  = env->GetArrayLength(jAudio);
    jfloat* s = env->GetFloatArrayElements(jAudio, nullptr);

    LOGI("Transcribing %d samples (%.1fs)", n, (float)n / 16000.f);

    whisper_full_params wp = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wp.language         = "ml";
    wp.translate        = false;
    wp.no_context       = true;
    wp.single_segment   = false;
    wp.print_progress   = false;
    wp.print_realtime   = false;
    wp.print_timestamps = false;
    wp.n_threads        = 4;

    int rc = whisper_full(g_ctx, wp, s, (int)n);
    env->ReleaseFloatArrayElements(jAudio, s, JNI_ABORT);

    if (rc != 0) {
        LOGE("whisper_full error: %d", rc);
        return env->NewStringUTF("[Error: Transcription failed]");
    }

    std::string out;
    int segs = whisper_full_n_segments(g_ctx);
    for (int i = 0; i < segs; i++) {
        const char* t = whisper_full_get_segment_text(g_ctx, i);
        if (t) out += t;
    }

    if (out.empty()) out = "[No speech detected]";
    LOGI("Result: %s", out.c_str());
    return env->NewStringUTF(out.c_str());
}

// ── Status / cleanup ──────────────────────────────────────────────────────────
JNIEXPORT jboolean JNICALL
Java_com_malayalamasr_app_WhisperEngine_isModelLoadedNative(JNIEnv*, jobject) {
    return g_ctx ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_malayalamasr_app_WhisperEngine_freeModelNative(JNIEnv*, jobject) {
if (g_ctx) { whisper_free(g_ctx); g_ctx = nullptr; LOGI("Freed."); }
}

} // extern "C"