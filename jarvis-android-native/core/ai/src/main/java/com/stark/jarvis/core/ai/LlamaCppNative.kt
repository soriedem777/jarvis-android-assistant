package com.stark.jarvis.core.ai

/**
 * JNI boundary for the pinned llama.cpp build.
 * All native handles are owned by LlamaCppAIEngine and must be closed exactly once.
 */
internal object LlamaCppNative {
    init {
        System.loadLibrary("jarvis_llama")
    }

    external fun nativeLoadModel(modelPath: String, contextSize: Int, threads: Int): Long
    external fun nativeGenerate(handle: Long, prompt: String, maxTokens: Int, temperature: Float): String
    external fun nativeFree(handle: Long)
}
