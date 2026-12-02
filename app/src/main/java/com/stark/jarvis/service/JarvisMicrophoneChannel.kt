package com.stark.jarvis.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Canal dedicado de captura de áudio do microfone (16 kHz, Mono, PCM 16-bit)
 * executado pelo JarvisForegroundService com cancelamento de eco acústico e supressão de ruído.
 */
class JarvisMicrophoneChannel(
    private val context: Context
) {
    companion object {
        private const val TAG = "JARVIS-MIC-CHANNEL"
        const val SAMPLE_RATE_HZ = 16_000
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var captureJob: Job? = null

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        onAudioFrame: ((pcmBytes: ByteArray, bytesRead: Int, rmsNormalized: Float) -> Unit)? = null
    ): Boolean {
        if (!hasAudioPermission()) {
            Log.w(TAG, "Permissão RECORD_AUDIO não concedida.")
            _isCapturing.value = false
            return false
        }
        if (_isCapturing.value && captureJob?.isActive == true) {
            return true
        }

        stop()

        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE_HZ, CHANNEL_CONFIG, AUDIO_FORMAT)
            .coerceAtLeast(SAMPLE_RATE_HZ / 5 * 2)
        val bufferSize = minBuf * 2

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE_HZ,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            ?: runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE_HZ,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    bufferSize
                )
            }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }

        if (recorder == null) {
            Log.e(TAG, "Falha ao inicializar AudioRecord (16 kHz mono PCM16).")
            _isCapturing.value = false
            return false
        }

        audioRecord = recorder
        attachAudioEffects(recorder.audioSessionId)

        return try {
            recorder.startRecording()
            _isCapturing.value = true
            Log.i(TAG, "Canal de microfone 16 kHz iniciado (buffer=$bufferSize).")
            captureJob = scope.launch(Dispatchers.IO) {
                val readBuf = ByteArray(2048)
                while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = recorder.read(readBuf, 0, readBuf.size)
                    if (read > 0) {
                        if (_isMuted.value) {
                            _rmsLevel.value = 0f
                        } else {
                            val rms = computeNormalizedRms(readBuf, read)
                            _rmsLevel.value = rms
                            onAudioFrame?.invoke(readBuf.copyOf(read), read, rms)
                        }
                    } else if (read < 0) {
                        Log.e(TAG, "Erro na leitura AudioRecord: code=$read")
                        break
                    }
                }
            }
            true
        } catch (err: Exception) {
            Log.e(TAG, "Exceção ao iniciar captura do microfone", err)
            stop()
            false
        }
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        if (muted) {
            _rmsLevel.value = 0f
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null

        runCatching { echoCanceler?.release() }
        echoCanceler = null

        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null

        audioRecord?.let { rec ->
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            }
            runCatching { rec.release() }
        }
        audioRecord = null

        _isCapturing.value = false
        _rmsLevel.value = 0f
    }

    private fun attachAudioEffects(audioSessionId: Int) {
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }
        if (NoiseSuppressor.isAvailable()) {
            noiseSuppressor = runCatching {
                NoiseSuppressor.create(audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }
    }

    private fun computeNormalizedRms(pcm16Le: ByteArray, length: Int): Float {
        val sampleCount = length / 2
        if (sampleCount == 0) return 0f
        var sumSq = 0.0
        var i = 0
        while (i + 1 < length) {
            val lo = pcm16Le[i].toInt() and 0xFF
            val hi = pcm16Le[i + 1].toInt()
            val sample = (hi shl 8) or lo
            val normalized = sample / 32768.0
            sumSq += normalized * normalized
            i += 2
        }
        val rms = sqrt(sumSq / sampleCount).toFloat()
        return (rms * 6f).coerceIn(0f, 1f)
    }
}
