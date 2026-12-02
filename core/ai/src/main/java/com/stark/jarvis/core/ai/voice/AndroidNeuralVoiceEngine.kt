package com.stark.jarvis.core.ai.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class AndroidNeuralVoiceEngine(
    private val context: Context,
    initialConfig: VoiceConfig = VoiceConfig()
) : JarvisVoiceEngine, TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context, this)
    private var isTtsReady = false
    private val completionCallbacks = java.util.concurrent.ConcurrentHashMap<String, () -> Unit>()

    private val voicePrefs = context.getSharedPreferences("jarvis_voice_preferences", Context.MODE_PRIVATE)
    private val _currentConfig = MutableStateFlow(
        initialConfig.copy(
            bargeInEnabled = voicePrefs.getBoolean("barge_in_enabled", initialConfig.bargeInEnabled)
        )
    )
    override val currentConfig: StateFlow<VoiceConfig> = _currentConfig.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("pt", "BR"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.getDefault())
            }
            applyConfigToTts(_currentConfig.value)
            isTtsReady = true

            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }
                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    utteranceId?.let { id ->
                        runCatching { completionCallbacks.remove(id)?.invoke() }
                    }
                }
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    utteranceId?.let { id ->
                        runCatching { completionCallbacks.remove(id)?.invoke() }
                    }
                }
            })
        }
    }

    override fun updateConfig(config: VoiceConfig) {
        _currentConfig.value = config
        voicePrefs.edit().putBoolean("barge_in_enabled", config.bargeInEnabled).apply()
        applyConfigToTts(config)
    }

    private fun applyConfigToTts(config: VoiceConfig) {
        tts?.setPitch(config.pitch)
        tts?.setSpeechRate(config.rate)
    }

    override fun speak(text: String, onComplete: (() -> Unit)?) {
        if (!isTtsReady || text.isBlank()) {
            runCatching { onComplete?.invoke() }
            return
        }

        val utteranceId = "jarvis_voice_${System.currentTimeMillis()}"
        if (onComplete != null) completionCallbacks[utteranceId] = onComplete

        val params = android.os.Bundle().apply {
            putFloat(
                TextToSpeech.Engine.KEY_PARAM_VOLUME,
                _currentConfig.value.volume.coerceIn(0f, 1f)
            )
        }

        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (result == TextToSpeech.ERROR || result == null) {
            runCatching { completionCallbacks.remove(utteranceId)?.invoke() }
        }
    }

    override fun stop() {
        tts?.stop()
        completionCallbacks.clear()
        _isSpeaking.value = false
    }

    override fun shutdown() {
        stop()
        completionCallbacks.clear()
        tts?.shutdown()
    }
}
