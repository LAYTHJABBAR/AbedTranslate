// JNI wrapper around whisper.cpp for AbedTranslate offline speech recognition.
#include <jni.h>
#include <android/log.h>
#include <string>
#include "whisper.h"

#define LOG_TAG "AbedWhisper"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_layth_abedtranslate_WhisperStt_nativeLoad(JNIEnv *env, jclass, jstring path) {
    const char *p = env->GetStringUTFChars(path, nullptr);
    struct whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    cparams.flash_attn = true;
    struct whisper_context *ctx = whisper_init_from_file_with_params(p, cparams);
    env->ReleaseStringUTFChars(path, p);
    LOGI("whisper load: %p", (void *) ctx);
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT jstring JNICALL
Java_com_layth_abedtranslate_WhisperStt_nativeTranscribe(
        JNIEnv *env, jclass, jlong handle, jfloatArray samples, jstring lang, jstring prompt) {
    auto *ctx = reinterpret_cast<struct whisper_context *>(handle);
    if (ctx == nullptr) return env->NewStringUTF("");
    jsize n = env->GetArrayLength(samples);
    jfloat *data = env->GetFloatArrayElements(samples, nullptr);
    const char *language = env->GetStringUTFChars(lang, nullptr);
    const char *initial = prompt ? env->GetStringUTFChars(prompt, nullptr) : nullptr;

    struct whisper_full_params params =
            whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.n_threads = 6;
    params.translate = false;
    params.no_context = true;
    params.no_timestamps = true;
    params.single_segment = false;
    params.print_special = false;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.language = language;
    params.detect_language = false;
    params.suppress_blank = true;
    params.suppress_nst = true;
    params.temperature = 0.0f;
    params.initial_prompt = initial;
    params.audio_ctx = 0;

    int rc = whisper_full(ctx, params, data, n);
    std::string out;
    if (rc == 0) {
        int segs = whisper_full_n_segments(ctx);
        for (int i = 0; i < segs; i++) {
            const char *t = whisper_full_get_segment_text(ctx, i);
            if (t) out += t;
        }
    } else {
        LOGI("whisper_full failed rc=%d", rc);
    }
    env->ReleaseFloatArrayElements(samples, data, JNI_ABORT);
    env->ReleaseStringUTFChars(lang, language);
    if (initial) env->ReleaseStringUTFChars(prompt, initial);
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT void JNICALL
Java_com_layth_abedtranslate_WhisperStt_nativeFree(JNIEnv *, jclass, jlong handle) {
    auto *ctx = reinterpret_cast<struct whisper_context *>(handle);
    if (ctx) whisper_free(ctx);
}

} // extern "C"
