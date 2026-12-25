#include <jni.h>
#include <string>
#include <android/log.h>

#define LOG_TAG "ANDROGENT_LLAMA"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

#ifdef NOVA_HAS_LLAMA_CPP
#include "llama.h"
#include <vector>

struct NovaContext {
    llama_model* model = nullptr;
    llama_context* ctx = nullptr;
    int n_ctx = 2048;
    int n_threads = 4;
};

static NovaContext g_state;
#endif

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_androgent_nova_inference_LlamaCppNative_nativeIsBackendCompiled(JNIEnv*, jobject) {
#ifdef NOVA_HAS_LLAMA_CPP
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

JNIEXPORT jboolean JNICALL
Java_com_androgent_nova_inference_LlamaCppNative_nativeLoadModel(
        JNIEnv* env, jobject, jstring modelPath, jint nCtx, jint nThreads) {
#ifdef NOVA_HAS_LLAMA_CPP
    const char* path = env->GetStringUTFChars(modelPath, nullptr);
    if (!path) return JNI_FALSE;

    if (g_state.ctx) { llama_free(g_state.ctx); g_state.ctx = nullptr; }
    if (g_state.model) { llama_model_free(g_state.model); g_state.model = nullptr; }

    llama_backend_init();
    llama_model_params mparams = llama_model_default_params();
    g_state.model = llama_model_load_from_file(path, mparams);
    env->ReleaseStringUTFChars(modelPath, path);

    if (!g_state.model) {
        LOGE("Failed to load GGUF model");
        return JNI_FALSE;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = static_cast<uint32_t>(nCtx);
    cparams.n_threads = nThreads;
    cparams.n_threads_batch = nThreads;
    g_state.ctx = llama_init_from_model(g_state.model, cparams);
    g_state.n_ctx = nCtx;
    g_state.n_threads = nThreads;

    if (!g_state.ctx) {
        LOGE("Failed to initialize llama context");
        llama_model_free(g_state.model);
        g_state.model = nullptr;
        return JNI_FALSE;
    }
    LOGI("Loaded GGUF model successfully (ctx=%d, threads=%d)", nCtx, nThreads);
    return JNI_TRUE;
#else
    (void)env; (void)modelPath; (void)nCtx; (void)nThreads;
    return JNI_FALSE;
#endif
}

JNIEXPORT void JNICALL
Java_com_androgent_nova_inference_LlamaCppNative_nativeUnloadModel(JNIEnv*, jobject) {
#ifdef NOVA_HAS_LLAMA_CPP
    if (g_state.ctx) { llama_free(g_state.ctx); g_state.ctx = nullptr; }
    if (g_state.model) { llama_model_free(g_state.model); g_state.model = nullptr; }
    llama_backend_free();
    LOGI("Unloaded GGUF model and released native memory");
#endif
}

JNIEXPORT jstring JNICALL
Java_com_androgent_nova_inference_LlamaCppNative_nativeGenerate(
        JNIEnv* env, jobject, jstring prompt, jint maxTokens, jfloat temperature) {
#ifdef NOVA_HAS_LLAMA_CPP
    if (!g_state.ctx || !g_state.model) {
        return env->NewStringUTF("ERROR:MODEL_NOT_LOADED");
    }
    const char* promptChars = env->GetStringUTFChars(prompt, nullptr);
    std::string promptStr(promptChars ? promptChars : "");
    if (promptChars) env->ReleaseStringUTFChars(prompt, promptChars);

    const llama_vocab* vocab = llama_model_get_vocab(g_state.model);
    std::vector<llama_token> tokens(promptStr.size() + 32);
    int n_tokens = llama_tokenize(vocab, promptStr.c_str(), static_cast<int32_t>(promptStr.size()),
                                  tokens.data(), static_cast<int32_t>(tokens.size()), true, true);
    if (n_tokens < 0) {
        return env->NewStringUTF("ERROR:TOKENIZATION_FAILED");
    }
    tokens.resize(n_tokens);

    llama_batch batch = llama_batch_get_one(tokens.data(), n_tokens);
    if (llama_decode(g_state.ctx, batch) != 0) {
        return env->NewStringUTF("ERROR:DECODE_FAILED");
    }

    auto sparams = llama_sampler_chain_default_params();
    llama_sampler* smpl = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(temperature));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    std::string result;
    char buf[256];
    for (int i = 0; i < maxTokens; ++i) {
        llama_token tok = llama_sampler_sample(smpl, g_state.ctx, -1);
        if (llama_vocab_is_eog(vocab, tok)) break;
        int n = llama_token_to_piece(vocab, tok, buf, sizeof(buf), 0, true);
        if (n > 0) result.append(buf, n);
        batch = llama_batch_get_one(&tok, 1);
        if (llama_decode(g_state.ctx, batch) != 0) break;
    }
    llama_sampler_free(smpl);
    return env->NewStringUTF(result.c_str());
#else
    (void)prompt; (void)maxTokens; (void)temperature;
    return env->NewStringUTF("ERROR:NATIVE_BACKEND_NOT_COMPILED");
#endif
}

} // extern "C"
