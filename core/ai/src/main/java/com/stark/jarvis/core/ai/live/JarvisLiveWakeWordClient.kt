package com.stark.jarvis.core.ai.live

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.TimeZone
import java.util.concurrent.TimeUnit

enum class LiveVoiceState {
    OFF,
    AWAITING_WAKE,
    CONNECTING,
    LISTENING,
    PROCESSING,
    SPEAKING,
    RECONNECTING,
    ERROR
}

/**
 * Cliente Android nativo para vigília local pela palavra-chave "Jarvis"
 * e conversação bidirecional em tempo real via Gemini Live (PCM 16kHz in / 24kHz out)
 * autenticada exclusivamente por token temporário emitido pelo servidor.
 */
class JarvisLiveWakeWordClient(
    private val context: Context,
    initialServerBaseUrl: String = DEFAULT_SERVER_BASE_URL
) {
    companion object {
        private const val TAG = "JARVIS-LIVE-ANDROID"
        private const val PREFS_NAME = "jarvis_live_prefs"
        private const val KEY_SERVER_URL = "server_base_url"
        const val DEFAULT_SERVER_BASE_URL = "https://ais-dev-diorou73l4pzbodbq2ntes-92904669681.us-west2.run.app"
        const val INPUT_SAMPLE_RATE_HZ = 16_000
        const val OUTPUT_SAMPLE_RATE_HZ = 24_000
        private const val MAX_RECONNECT_ATTEMPTS = 3
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _serverBaseUrl = MutableStateFlow(
        prefs.getString(KEY_SERVER_URL, initialServerBaseUrl)?.trim()?.takeIf { it.isNotEmpty() }
            ?: initialServerBaseUrl
    )
    val serverBaseUrlFlow: StateFlow<String> = _serverBaseUrl.asStateFlow()

    private val _state = MutableStateFlow(LiveVoiceState.OFF)
    val state: StateFlow<LiveVoiceState> = _state.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _lastTranscript = MutableStateFlow("")
    val lastTranscript: StateFlow<String> = _lastTranscript.asStateFlow()

    private val _lastAssistantTranscript = MutableStateFlow("")
    val lastAssistantTranscript: StateFlow<String> = _lastAssistantTranscript.asStateFlow()

    private val _wakeStandbyEnabled = MutableStateFlow(false)
    val wakeStandbyEnabled: StateFlow<Boolean> = _wakeStandbyEnabled.asStateFlow()

    private val _calendarRefreshTick = MutableStateFlow(0L)
    val calendarRefreshTick: StateFlow<Long> = _calendarRefreshTick.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var wakeRecognizer: SpeechRecognizer? = null
    private var wakeCallback: ((trailingText: String) -> Unit)? = null
    private var calendarSessionProvider: (() -> String?)? = null
    private var onCalendarAuthErrorCallback: ((code: String, message: String) -> Unit)? = null
    private var liveSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var audioPlaybackChannel: Channel<ByteArray>? = null
    private var audioTrack: AudioTrack? = null
    private var usingExternalMicFeed = false

    @Volatile
    private var manualCloseRequested = false
    @Volatile
    private var activePersona: String = "masculino"
    private var connectJob: Job? = null
    private var reconnectAttemptCount = 0

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    var onServerBaseUrlChanged: (() -> Unit)? = null

    fun setCalendarSessionProvider(
        provider: () -> String?,
        onAuthError: ((code: String, message: String) -> Unit)? = null
    ) {
        calendarSessionProvider = provider
        onCalendarAuthErrorCallback = onAuthError
    }

    private fun isSecureServerTransport(baseUrl: String): Boolean = runCatching {
        val uri = java.net.URI(baseUrl.trim())
        uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() &&
            uri.userInfo == null &&
            uri.query == null &&
            uri.fragment == null &&
            (uri.port == -1 || uri.port == 443)
    }.getOrDefault(false)

    fun notifyCalendarSessionUpdated() {
        val socket = liveSocket ?: return
        val sessionId = calendarSessionProvider?.invoke()?.trim().orEmpty()
        val msg = JSONObject()
            .put("type", "calendar_session")
            .put("sessionId", sessionId)
            .put("timeZone", TimeZone.getDefault().id)
            .toString()
        socket.send(msg)
    }

    private val wakeRegex = Regex("\\b(jarvis|jarves|jervis|jávis|ei jarvis|oi jarvis)\\b", RegexOption.IGNORE_CASE)
    private val exitRegex = Regex("\\b(obrigado[,\\s]+jarvis|encerrar|pode\\s+descansar|tchau[,\\s]+jarvis)\\b", RegexOption.IGNORE_CASE)

    fun updateServerBaseUrl(url: String): Boolean {
        val clean = url.trim().trimEnd('/')
        if (!isSecureServerTransport(clean)) return false
        if (clean == _serverBaseUrl.value.trimEnd('/')) return true
        prefs.edit().putString(KEY_SERVER_URL, clean).apply()
        _serverBaseUrl.value = clean
        // Calendar sessions are bound to their original server; consumers re-check the binding.
        onServerBaseUrlChanged?.invoke()
        return true
    }

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startWakeStandby(onWakeWordDetected: ((trailingText: String) -> Unit)? = null) {
        if (!hasRecordPermission()) {
            _errorMessage.value = "Permissão RECORD_AUDIO não concedida."
            _state.value = LiveVoiceState.ERROR
            Log.e(TAG, "[JARVIS-WAKE] RECORD_AUDIO negado.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _errorMessage.value = "Serviço de reconhecimento de voz indisponível neste aparelho."
            _state.value = LiveVoiceState.ERROR
            Log.e(TAG, "[JARVIS-WAKE] SpeechRecognizer indisponível.")
            return
        }

        wakeCallback = onWakeWordDetected
        _wakeStandbyEnabled.value = true
        stopLiveSession(keepStandbyState = true)
        _errorMessage.value = null
        _state.value = LiveVoiceState.AWAITING_WAKE

        mainHandler.post {
            runCatching {
                wakeRecognizer?.destroy()
                // Prefer the Android on-device recognizer when the OS and device expose one.
                // The generic recognizer is retained only as a compatibility fallback and may use cloud services.
                val onDeviceAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
                val recognizer = if (onDeviceAvailable) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    Log.w(TAG, "[JARVIS-WAKE] Reconhecimento estritamente local indisponível; usando serviço padrão do aparelho.")
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
                wakeRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        Log.i(TAG, "[JARVIS-WAKE] SpeechRecognizer pronto para vigília.")
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        Log.w(TAG, "[JARVIS-WAKE] Erro de reconhecimento code=$error")
                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            _wakeStandbyEnabled.value = false
                            _errorMessage.value = "Permissão de microfone necessária para detectar 'Jarvis'."
                            _state.value = LiveVoiceState.ERROR
                            return
                        }
                        if (_state.value == LiveVoiceState.AWAITING_WAKE && _wakeStandbyEnabled.value) {
                            val delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1000L else 450L
                            mainHandler.postDelayed({ restartWakeListening() }, delayMs)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) { /* aguarda resultado final para preservar o comando após a palavra-chave */ }
                    override fun onResults(results: Bundle?) {
                        inspectBundle(results)
                        if (_state.value == LiveVoiceState.AWAITING_WAKE && _wakeStandbyEnabled.value) {
                            mainHandler.postDelayed({ restartWakeListening() }, 300L)
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                restartWakeListening()
            }.onFailure { err ->
                Log.e(TAG, "[JARVIS-WAKE] Erro ao inicializar SpeechRecognizer", err)
                _errorMessage.value = "Não foi possível iniciar reconhecimento da palavra 'Jarvis': ${err.message}"
                _state.value = LiveVoiceState.ERROR
            }
        }
    }

    fun stopWakeStandby(resetStateIfAwaiting: Boolean = true) {
        _wakeStandbyEnabled.value = false
        mainHandler.post {
            runCatching {
                wakeRecognizer?.cancel()
                wakeRecognizer?.destroy()
            }
            wakeRecognizer = null
        }
        if (resetStateIfAwaiting && _state.value == LiveVoiceState.AWAITING_WAKE) {
            _state.value = LiveVoiceState.OFF
        }
    }

    private fun pauseWakeRecognizerForLiveSession() {
        mainHandler.post {
            runCatching {
                wakeRecognizer?.cancel()
                wakeRecognizer?.destroy()
            }
            wakeRecognizer = null
        }
    }

    private fun inspectBundle(bundle: Bundle?) {
        if (_state.value != LiveVoiceState.AWAITING_WAKE) return
        val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val hit = matches.firstOrNull { wakeRegex.containsMatchIn(it) }
        if (hit != null) {
            val match = wakeRegex.find(hit)
            val trailing = if (match != null) {
                hit.substring(match.range.last + 1).trim()
            } else {
                ""
            }
            Log.i(TAG, "[JARVIS-WAKE] Palavra-chave detectada: '$hit' (trailing='$trailing')")
            _lastTranscript.value = hit
            pauseWakeRecognizerForLiveSession()
            _state.value = LiveVoiceState.CONNECTING
            wakeCallback?.invoke(trailing)
        }
    }

    private fun restartWakeListening() {
        if (_state.value != LiveVoiceState.AWAITING_WAKE || !_wakeStandbyEnabled.value) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        runCatching {
            wakeRecognizer?.startListening(intent)
        }.onFailure { err ->
            Log.e(TAG, "[JARVIS-WAKE] Falha ao reiniciar SpeechRecognizer", err)
            _errorMessage.value = "Falha ao reiniciar escuta da palavra-chave: ${err.message}"
        }
    }

    /**
     * Solicita token temporário ao servidor (mantendo GEMINI_API_KEY protegida no backend)
     * e inicia a sessão bidirecional Gemini Live.
     */
    fun startLiveConversation(
        persona: String = "masculino",
        useExternalMicFeed: Boolean = true,
        initialPrompt: String? = null
    ) {
        if (!hasRecordPermission()) {
            _errorMessage.value = "Permissão RECORD_AUDIO necessária para iniciar o microfone."
            _state.value = LiveVoiceState.ERROR
            return
        }

        pauseWakeRecognizerForLiveSession()
        activePersona = persona
        manualCloseRequested = false
        reconnectAttemptCount = 0
        connectJob?.cancel()
        connectJob = ioScope.launch {
            fetchTokenAndConnectInternal(
                persona = persona,
                useExternalMicFeed = useExternalMicFeed,
                initialPrompt = initialPrompt,
                isReconnect = false
            )
        }
    }

    private suspend fun fetchTokenAndConnectInternal(
        persona: String,
        useExternalMicFeed: Boolean,
        initialPrompt: String?,
        isReconnect: Boolean
    ) {
        _errorMessage.value = null
        _state.value = if (isReconnect) LiveVoiceState.RECONNECTING else LiveVoiceState.CONNECTING

        val baseUrl = _serverBaseUrl.value.trimEnd('/')
        if (!isSecureServerTransport(baseUrl)) {
            _errorMessage.value = "Conexão remota recusada: configure um endereço HTTPS válido, sem credenciais na URL."
            _state.value = LiveVoiceState.ERROR
            return
        }
        val tokenEndpoint = "$baseUrl/api/jarvis/live-token"
        val timeZoneId = TimeZone.getDefault().id
        val calendarSessionId = calendarSessionProvider?.invoke()?.trim().orEmpty()

        val jsonPayload = JSONObject()
            .put("persona", persona)
            .put("initialPrompt", initialPrompt.orEmpty())
            .put("timeZone", timeZoneId)
        if (calendarSessionId.isNotEmpty()) {
            jsonPayload.put("calendarSessionId", calendarSessionId)
        }
        val jsonBody = jsonPayload.toString()

        val tokenResult = runCatching {
            val reqBuilder = Request.Builder()
                .url(tokenEndpoint)
                .header("Accept", "application/json")
                .header("X-Time-Zone", timeZoneId)
                .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            if (calendarSessionId.isNotEmpty()) {
                reqBuilder.header("X-Calendar-Session-Id", calendarSessionId)
            }
            val req = reqBuilder.build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val contentType = resp.header("Content-Type").orEmpty()
                val body = raw.trimStart()
                val looksLikeHtml = body.startsWith("<!doctype", ignoreCase = true) ||
                    body.startsWith("<html", ignoreCase = true) ||
                    body.startsWith("<head", ignoreCase = true) ||
                    body.startsWith("<body", ignoreCase = true)

                // Gateways, proxies and missing routes sometimes return an HTML page (even HTTP 200).
                // Never pass that page to JSONObject: report the HTTP/content-type context instead.
                if (looksLikeHtml || contentType.contains("text/html", ignoreCase = true)) {
                    val reason = if (resp.isSuccessful) {
                        "O servidor remoto retornou uma página HTML em vez de JSON."
                    } else {
                        "O servidor remoto retornou uma página HTML de erro."
                    }
                    throw IllegalStateException(
                        "$reason HTTP ${resp.code}; Content-Type: ${contentType.ifBlank { "não informado" }}. " +
                            "Verifique a rota /api/jarvis/live-token e a implantação do backend."
                    )
                }

                if (!resp.isSuccessful) {
                    val errText = if (body.startsWith("{")) {
                        runCatching {
                            val errorJson = JSONObject(raw)
                            errorJson.optString("error").takeIf { it.isNotBlank() }
                                ?: errorJson.optString("message").takeIf { it.isNotBlank() }
                        }.getOrNull()
                    } else null
                    throw IllegalStateException(
                        errText ?: "Servidor recusou token Live (HTTP ${resp.code}; Content-Type: ${contentType.ifBlank { "não informado" }})"
                    )
                }

                if (body.isBlank()) {
                    throw IllegalStateException("Servidor retornou resposta vazia ao solicitar o token Live (HTTP ${resp.code}).")
                }
                if (!body.startsWith("{")) {
                    throw IllegalStateException(
                        "Resposta inesperada do servidor ao solicitar token Live (HTTP ${resp.code}; " +
                            "Content-Type: ${contentType.ifBlank { "não informado" }}). Era esperado um objeto JSON."
                    )
                }

                val parsed = try {
                    JSONObject(raw)
                } catch (parseError: org.json.JSONException) {
                    throw IllegalStateException(
                        "O servidor retornou JSON inválido ao solicitar o token Live (HTTP ${resp.code}).",
                        parseError
                    )
                }
                val token = parsed.optString("token")
                if (token.isBlank()) {
                    throw IllegalStateException("Token Live ausente ou vazio na resposta JSON do servidor.")
                }
                token
            }
        }

        tokenResult.onSuccess { token ->
            connectWithEphemeralToken(
                ephemeralToken = token,
                useExternalMicFeed = useExternalMicFeed,
                initialPrompt = initialPrompt
            )
        }.onFailure { err ->
            Log.e(TAG, "[JARVIS-LIVE] Erro ao obter token temporário em $tokenEndpoint", err)
            _errorMessage.value = err.message ?: "Falha de conexão com servidor JARVIS ($baseUrl)."
            _state.value = LiveVoiceState.ERROR
        }
    }

    /**
     * Conecta ao WebSocket Gemini Live com token temporário.
     * Se useExternalMicFeed=true, o chamador (JarvisForegroundService / JarvisMicrophoneChannel)
     * envia frames via sendPcmAudioFrame().
     */
    fun connectWithEphemeralToken(
        ephemeralToken: String,
        useExternalMicFeed: Boolean = false,
        initialPrompt: String? = null
    ) {
        if (!hasRecordPermission()) {
            _errorMessage.value = "Permissão RECORD_AUDIO necessária para iniciar o microfone."
            _state.value = LiveVoiceState.ERROR
            return
        }

        stopLiveSession(keepStandbyState = true, keepManualFlag = true)
        manualCloseRequested = false
        usingExternalMicFeed = useExternalMicFeed
        _errorMessage.value = null
        _state.value = LiveVoiceState.CONNECTING

        val secureBase = _serverBaseUrl.value.trimEnd('/')
        if (!isSecureServerTransport(secureBase)) {
            _errorMessage.value = "Conexão remota recusada: o servidor deve usar HTTPS/WSS."
            _state.value = LiveVoiceState.ERROR
            return
        }
        val wsUrl = secureBase.replaceFirst(Regex("^https://", RegexOption.IGNORE_CASE), "wss://") + "/api/jarvis/live-ws"

        initAudioTrack24k()
        startPlaybackConsumerLoop()

        val req = Request.Builder().url(wsUrl).header("Authorization", "Bearer $ephemeralToken").build()
        Log.i(TAG, "[JARVIS-LIVE] Conectando WebSocket ao endpoint seguro (externalMic=$useExternalMicFeed)")

        liveSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i(TAG, "[JARVIS-LIVE] WebSocket aberto; aguardando evento ready.")
                reconnectAttemptCount = 0
                if (!initialPrompt.isNullOrBlank()) {
                    sendTextTurn(initialPrompt)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (json.optString("type")) {
                    "ready" -> {
                        Log.i(TAG, "[JARVIS-LIVE] Sessão pronta (voz masculina PT-BR).")
                        runCatching { audioTrack?.play() }
                        _state.value = LiveVoiceState.LISTENING
                        if (!usingExternalMicFeed) {
                            startStandaloneMicCapture16k()
                        }
                    }
                    "tool_call" -> {
                        _state.value = LiveVoiceState.PROCESSING
                    }
                    "calendar_update" -> {
                        _calendarRefreshTick.value = System.currentTimeMillis()
                    }
                    "calendar_error" -> {
                        val code = json.optString("code")
                        val errMsg = json.optString("error")
                        onCalendarAuthErrorCallback?.invoke(code, errMsg)
                    }
                    "audio" -> {
                        val b64 = json.optString("data")
                        if (b64.isNotEmpty()) {
                            val pcmBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                            if (pcmBytes != null && pcmBytes.isNotEmpty()) {
                                _state.value = LiveVoiceState.SPEAKING
                                audioPlaybackChannel?.trySend(pcmBytes)
                            }
                        }
                    }
                    "interrupted" -> {
                        Log.i(TAG, "[JARVIS-LIVE] Barge-in / interrupção confirmada.")
                        flushOutputPlayback()
                        _state.value = LiveVoiceState.LISTENING
                    }
                    "input_transcript" -> {
                        val userText = json.optString("text")
                        if (userText.isNotBlank()) {
                            _lastTranscript.value = userText
                            if (exitRegex.containsMatchIn(userText)) {
                                Log.i(TAG, "[JARVIS-LIVE] Comando de encerramento detectado: $userText")
                                ioScope.launch {
                                    delay(1600L)
                                    if (_wakeStandbyEnabled.value) {
                                        startWakeStandby(wakeCallback)
                                    } else {
                                        stopLiveSession()
                                    }
                                }
                            } else if (_state.value == LiveVoiceState.LISTENING) {
                                _state.value = LiveVoiceState.PROCESSING
                            }
                        }
                    }
                    "output_transcript" -> {
                        val outText = json.optString("text")
                        if (outText.isNotBlank()) {
                            _lastAssistantTranscript.value = (_lastAssistantTranscript.value + outText).trim()
                        }
                    }
                    "turn_complete" -> {
                        if (_state.value != LiveVoiceState.OFF && _state.value != LiveVoiceState.AWAITING_WAKE) {
                            _state.value = LiveVoiceState.LISTENING
                        }
                    }
                    "error" -> {
                        val msg = json.optString("message", "Erro na sessão Gemini Live.")
                        Log.e(TAG, "[JARVIS-LIVE] Erro recebido do servidor: $msg")
                        _errorMessage.value = msg
                        _state.value = LiveVoiceState.ERROR
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "[JARVIS-LIVE] Falha no WebSocket (http=${response?.code})", t)
                stopAudioCapture()
                if (!manualCloseRequested && reconnectAttemptCount < MAX_RECONNECT_ATTEMPTS) {
                    reconnectAttemptCount++
                    _state.value = LiveVoiceState.RECONNECTING
                    _errorMessage.value = "Conexão interrompida. Reconectando ($reconnectAttemptCount/$MAX_RECONNECT_ATTEMPTS)..."
                    ioScope.launch {
                        delay(reconnectAttemptCount * 1200L)
                        if (!manualCloseRequested) {
                            fetchTokenAndConnectInternal(
                                persona = activePersona,
                                useExternalMicFeed = usingExternalMicFeed,
                                initialPrompt = null,
                                isReconnect = true
                            )
                        }
                    }
                } else {
                    _errorMessage.value = t.message ?: "Falha na conexão WebSocket Live."
                    _state.value = LiveVoiceState.ERROR
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.i(TAG, "[JARVIS-LIVE] WebSocket encerrado ($code): $reason")
                stopAudioCapture()
                if (!manualCloseRequested && _wakeStandbyEnabled.value) {
                    startWakeStandby(wakeCallback)
                } else if (_state.value != LiveVoiceState.ERROR && _state.value != LiveVoiceState.AWAITING_WAKE) {
                    _state.value = LiveVoiceState.OFF
                }
            }
        })
    }

    fun interruptAssistantSpeech() {
        Log.i(TAG, "[JARVIS-LIVE] Fala do assistente interrompida pelo usuário.")
        flushOutputPlayback()
        if (_state.value == LiveVoiceState.SPEAKING || _state.value == LiveVoiceState.PROCESSING) {
            _state.value = LiveVoiceState.LISTENING
        }
    }

    /**
     * Envia um bloco PCM 16kHz 16-bit LE Mono diretamente pela conexão Gemini Live ativa.
     */
    fun sendPcmAudioFrame(pcmBytes: ByteArray, length: Int) {
        val socket = liveSocket ?: return
        if (length <= 0) return
        val currentState = _state.value
        if (currentState != LiveVoiceState.LISTENING &&
            currentState != LiveVoiceState.PROCESSING &&
            currentState != LiveVoiceState.SPEAKING
        ) {
            return
        }
        val payloadBytes = if (length == pcmBytes.size) pcmBytes else pcmBytes.copyOf(length)
        val b64 = Base64.encodeToString(payloadBytes, Base64.NO_WRAP)
        val msg = JSONObject()
            .put("type", "audio")
            .put("data", b64)
            .toString()
        socket.send(msg)
    }

    fun sendTextTurn(text: String) {
        val socket = liveSocket ?: return
        if (text.isBlank()) return
        val msg = JSONObject()
            .put("type", "text")
            .put("text", text)
            .toString()
        socket.send(msg)
    }

    private fun startPlaybackConsumerLoop() {
        playbackJob?.cancel()
        audioPlaybackChannel?.close()
        val channel = Channel<ByteArray>(capacity = Channel.UNLIMITED)
        audioPlaybackChannel = channel
        playbackJob = ioScope.launch {
            for (pcmBytes in channel) {
                val track = audioTrack ?: continue
                runCatching {
                    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        track.play()
                    }
                    track.write(pcmBytes, 0, pcmBytes.size)
                }
            }
        }
    }

    private fun flushOutputPlayback() {
        while (audioPlaybackChannel?.tryReceive()?.isSuccess == true) {
            // descarta blocos pendentes
        }
        audioTrack?.let { track ->
            runCatching {
                track.pause()
                track.flush()
                track.play()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startStandaloneMicCapture16k() {
        stopAudioCapture()
        if (!hasRecordPermission()) {
            _errorMessage.value = "Permissão RECORD_AUDIO revogada."
            _state.value = LiveVoiceState.ERROR
            return
        }

        val minBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(6400)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            ?: runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    INPUT_SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }

        if (recorder == null) {
            Log.e(TAG, "[JARVIS-MIC] Falha ao inicializar AudioRecord 16kHz.")
            _errorMessage.value = "Não foi possível abrir o hardware do microfone (16kHz)."
            _state.value = LiveVoiceState.ERROR
            return
        }

        audioRecord = recorder
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }
        if (NoiseSuppressor.isAvailable()) {
            noiseSuppressor = runCatching {
                NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        runCatching {
            recorder.startRecording()
        }.onFailure { err ->
            Log.e(TAG, "[JARVIS-MIC] Falha ao iniciar startRecording()", err)
            stopAudioCapture()
            _errorMessage.value = "Erro ao iniciar captura do microfone: ${err.message}"
            _state.value = LiveVoiceState.ERROR
            return
        }

        Log.i(TAG, "[JARVIS-MIC] Captura AudioRecord 16kHz iniciada.")
        captureJob = ioScope.launch {
            val buf = ByteArray(2048)
            while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) {
                    sendPcmAudioFrame(buf, read)
                } else if (read < 0) {
                    Log.e(TAG, "[JARVIS-MIC] Erro na leitura AudioRecord: code=$read")
                    break
                }
            }
        }
    }

    private fun stopAudioCapture() {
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
    }

    private fun initAudioTrack24k() {
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(OUTPUT_SAMPLE_RATE_HZ)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    fun stopLiveSession(keepStandbyState: Boolean = false, keepManualFlag: Boolean = false) {
        if (!keepManualFlag) {
            manualCloseRequested = true
            connectJob?.cancel()
            connectJob = null
        }
        runCatching {
            liveSocket?.send(JSONObject().put("type", "end").toString())
        }
        liveSocket?.close(1000, "Session closed")
        liveSocket = null
        stopAudioCapture()
        playbackJob?.cancel()
        playbackJob = null
        audioPlaybackChannel?.close()
        audioPlaybackChannel = null
        audioTrack?.let { track ->
            runCatching { track.stop() }
            runCatching { track.release() }
        }
        audioTrack = null
        if (!keepStandbyState) {
            _state.value = LiveVoiceState.OFF
        }
    }

    fun shutdown() {
        stopWakeStandby(resetStateIfAwaiting = false)
        stopLiveSession()
        ioScope.cancel()
    }
}
