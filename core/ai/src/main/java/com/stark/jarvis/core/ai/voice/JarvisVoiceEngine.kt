package com.stark.jarvis.core.ai.voice

import kotlinx.coroutines.flow.StateFlow

interface JarvisVoiceEngine {
    val currentConfig: StateFlow<VoiceConfig>
    val isSpeaking: StateFlow<Boolean>
    fun updateConfig(config: VoiceConfig)
    fun speak(text: String, onComplete: (() -> Unit)? = null)
    fun stop()
    fun shutdown()
}
