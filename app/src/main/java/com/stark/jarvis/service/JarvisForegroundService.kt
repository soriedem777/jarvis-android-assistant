package com.stark.jarvis.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.stark.jarvis.JarvisApplication
import com.stark.jarvis.MainActivity
import com.stark.jarvis.R
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.live.LiveVoiceState
import com.stark.jarvis.core.ai.voice.VoicePersona
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ForegroundServiceState(
    val isRunning: Boolean = false,
    val micChannelActive: Boolean = false,
    val micMuted: Boolean = false,
    val micRmsLevel: Float = 0f,
    val liveVoiceState: LiveVoiceState = LiveVoiceState.OFF,
    val wakeStandbyActive: Boolean = false,
    val lastTranscript: String = "",
    val lastAssistantTranscript: String = "",
    val errorMessage: String? = null,
    val statusText: String = "Serviço em espera"
)

/**
 * Serviço em primeiro plano (ForegroundService) responsável por manter o JARVIS
 * ativo com notificação persistente, vigília por palavra-chave "Jarvis" e canal
 * de áudio de microfone 16 kHz integrado ao Gemini Live.
 */
class JarvisForegroundService : Service() {

    companion object {
        private const val TAG = "JARVIS-FGS"
        const val CHANNEL_ID = "jarvis_background_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.stark.jarvis.action.START_FOREGROUND"
        const val ACTION_START_WAKE = "com.stark.jarvis.action.START_WAKE_STANDBY"
        const val ACTION_START_LIVE = "com.stark.jarvis.action.START_LIVE_SESSION"
        const val ACTION_INTERRUPT = "com.stark.jarvis.action.INTERRUPT_ASSISTANT"
        const val ACTION_TOGGLE_MIC = "com.stark.jarvis.action.TOGGLE_MICROPHONE"
        const val ACTION_STOP = "com.stark.jarvis.action.STOP_FOREGROUND"
        const val EXTRA_ENABLE_MIC = "extra_enable_mic"
        const val EXTRA_INITIAL_PROMPT = "extra_initial_prompt"

        private val _serviceState = MutableStateFlow(ForegroundServiceState())
        val serviceState: StateFlow<ForegroundServiceState> = _serviceState.asStateFlow()

        @Volatile
        private var liveAudioConsumer: ((pcmBytes: ByteArray, bytesRead: Int, rmsNormalized: Float) -> Unit)? = null

        fun setLiveAudioConsumer(
            consumer: ((pcmBytes: ByteArray, bytesRead: Int, rmsNormalized: Float) -> Unit)?
        ) {
            liveAudioConsumer = consumer
        }

        fun start(context: Context, enableMic: Boolean = true) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = if (enableMic) ACTION_START_WAKE else ACTION_START
                putExtra(EXTRA_ENABLE_MIC, enableMic)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startWakeStandby(context: Context) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_START_WAKE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startLiveConversation(context: Context, initialPrompt: String? = null) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_START_LIVE
                if (!initialPrompt.isNullOrBlank()) {
                    putExtra(EXTRA_INITIAL_PROMPT, initialPrompt)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun interruptAssistant(context: Context) {
            if (!_serviceState.value.isRunning) return
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_INTERRUPT
            }
            context.startService(intent)
        }

        fun toggleMicrophone(context: Context) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_TOGGLE_MIC
            }
            if (_serviceState.value.isRunning) {
                context.startService(intent)
            } else {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            if (_serviceState.value.isRunning) {
                context.startService(intent)
            } else {
                context.stopService(Intent(context, JarvisForegroundService::class.java))
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var microphoneChannel: JarvisMicrophoneChannel
    private var liveClient: JarvisLiveWakeWordClient? = null
    private var rmsCollectorJob: Job? = null
    private var liveStateCollectorJob: Job? = null
    private var isPromotedToForeground = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var activeModeBeforeFocusLoss: String? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                liveClient?.interruptAssistantSpeech()
                (applicationContext as? JarvisApplication)?.voiceEngine?.stop()
                if (microphoneChannel.isCapturing.value) {
                    activeModeBeforeFocusLoss = "live"
                    microphoneChannel.setMuted(true)
                    publishState(customStatus = "Pausado temporariamente (foco de áudio)")
                    refreshNotification()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                activeModeBeforeFocusLoss = null
                liveClient?.interruptAssistantSpeech()
                (applicationContext as? JarvisApplication)?.voiceEngine?.stop()
                microphoneChannel.setMuted(true)
                publishState(customStatus = "Microfone silenciado (outro app assumiu áudio)")
                refreshNotification()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (activeModeBeforeFocusLoss == "live" && hasRecordAudioPermission()) {
                    activeModeBeforeFocusLoss = null
                    microphoneChannel.setMuted(false)
                    publishState()
                    refreshNotification()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        microphoneChannel = JarvisMicrophoneChannel(applicationContext)
        liveClient = (applicationContext as? JarvisApplication)?.liveClient
        createNotificationChannel()
        observeMicrophoneTelemetry()
        observeLiveClientTelemetry()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        // Se o sistema recriar sem intent explícito ou for solicitado encerramento, não capturar mic silenciosamente
        if (action == ACTION_STOP || intent == null) {
            shutdownService()
            return START_NOT_STICKY
        }

        if (!promoteToForegroundSafe()) {
            shutdownService()
            return START_NOT_STICKY
        }

        acquireWakeLockSafe()

        when (action) {
            ACTION_START_WAKE -> startWakeModeInsideService()
            ACTION_START_LIVE -> {
                val prompt = intent.getStringExtra(EXTRA_INITIAL_PROMPT)
                startLiveModeInsideService(prompt)
            }
            ACTION_INTERRUPT -> {
                liveClient?.interruptAssistantSpeech()
                (applicationContext as? JarvisApplication)?.voiceEngine?.stop()
                publishState()
                refreshNotification()
            }
            ACTION_TOGGLE_MIC -> handleToggleMicrophone()
            else -> {
                val enableMic = intent.getBooleanExtra(EXTRA_ENABLE_MIC, true)
                if (enableMic) {
                    startWakeModeInsideService()
                } else {
                    microphoneChannel.setMuted(true)
                    publishState()
                    refreshNotification()
                }
            }
        }
        return START_NOT_STICKY
    }

    inner class JarvisServiceBinder : Binder() {
        fun getService(): JarvisForegroundService = this@JarvisForegroundService
    }

    private val binder = JarvisServiceBinder()
    val currentState: StateFlow<ForegroundServiceState>
        get() = _serviceState.asStateFlow()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onRebind(intent: Intent?) {
        super.onRebind(intent)
        publishState()
    }

    fun startBackgroundFromClient() {
        if (!isPromotedToForeground && !promoteToForegroundSafe()) {
            shutdownService()
            return
        }
        acquireWakeLockSafe()
        microphoneChannel.setMuted(true)
        publishState()
        refreshNotification()
    }

    fun startWakeModeFromClient() {
        if (!isPromotedToForeground && !promoteToForegroundSafe()) {
            shutdownService()
            return
        }
        acquireWakeLockSafe()
        startWakeModeInsideService()
    }

    fun startLiveModeFromClient(initialPrompt: String? = null) {
        if (!isPromotedToForeground && !promoteToForegroundSafe()) {
            shutdownService()
            return
        }
        acquireWakeLockSafe()
        startLiveModeInsideService(initialPrompt)
    }

    fun toggleMicrophoneFromClient() {
        if (!isPromotedToForeground && !promoteToForegroundSafe()) {
            shutdownService()
            return
        }
        handleToggleMicrophone()
    }

    fun interruptAssistantFromClient() {
        liveClient?.interruptAssistantSpeech()
        (applicationContext as? JarvisApplication)?.voiceEngine?.stop()
        publishState()
        refreshNotification()
    }

    fun stopFromClient() {
        shutdownService()
    }

    override fun onDestroy() {
        rmsCollectorJob?.cancel()
        liveStateCollectorJob?.cancel()
        liveAudioConsumer = null
        liveClient?.stopWakeStandby(resetStateIfAwaiting = true)
        liveClient?.stopLiveSession()
        microphoneChannel.stop()
        abandonAudioFocus()
        releaseWakeLockSafe()
        serviceScope.cancel()
        isPromotedToForeground = false
        _serviceState.value = ForegroundServiceState(
            isRunning = false,
            micChannelActive = false,
            micMuted = false,
            micRmsLevel = 0f,
            liveVoiceState = LiveVoiceState.OFF,
            wakeStandbyActive = false,
            statusText = "Serviço encerrado · Microfone liberado"
        )
        super.onDestroy()
    }

    private fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun promoteToForegroundSafe(): Boolean {
        val notification = buildNotification()
        val hasMic = hasRecordAudioPermission()

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val fgTypes = if (hasMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(NOTIFICATION_ID, notification, fgTypes)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (hasMic) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isPromotedToForeground = true
            publishState()
            true
        }.getOrElse { err ->
            Log.e(TAG, "Falha ao promover ForegroundService (Android 14+ / permissão)", err)
            _serviceState.value = _serviceState.value.copy(
                isRunning = false,
                errorMessage = "Android impediu iniciar o serviço de microfone neste estado: ${err.message}",
                statusText = "Falha ao iniciar em primeiro plano"
            )
            false
        }
    }

    private fun startWakeModeInsideService() {
        if (!hasRecordAudioPermission()) {
            microphoneChannel.stop()
            publishState(customStatus = "Conceda permissão RECORD_AUDIO para ouvir 'Jarvis'")
            refreshNotification()
            return
        }

        // Evita disputa de hardware entre AudioRecord e SpeechRecognizer durante vigília
        liveAudioConsumer = null
        microphoneChannel.stop()
        microphoneChannel.setMuted(false)

        val client = liveClient
        if (client != null) {
            client.startWakeStandby { trailing ->
                Log.i(TAG, "Palavra-chave 'Jarvis' acionada; roteando para Gemma local.")
                handleLocalGemmaWakeCommand(trailing)
            }
        } else {
            microphoneChannel.start(serviceScope)
        }
        publishState()
        refreshNotification()
    }


    private fun handleLocalGemmaWakeCommand(trailingText: String) {
        val app = applicationContext as? JarvisApplication ?: return

        val command = trailingText.trim()

        // During TTS, ignore a bare wake-word hit (which may be acoustic echo).
        // Require a trailing command such as "Jarvis, leia a tela" to interrupt.
        if (app.voiceEngine.isSpeaking.value && command.isBlank()) {
            liveClient?.startWakeStandby { next -> handleLocalGemmaWakeCommand(next) }
            return
        }

        // Stop the current utterance before routing the new command to local Gemma.
        app.voiceEngine.stop()
        if (command.isBlank()) {
            speakLocalResponse(app, "Estou ouvindo. Diga seu comando.")
            return
        }

        serviceScope.launch {
            val answer = runCatching { app.agentCoordinator.respond(command) }
                .getOrElse { "O processamento local encontrou uma falha: ${it.message ?: "erro desconhecido"}." }
            speakLocalResponse(app, answer)
            publishState(customStatus = "Resposta processada pelo Gemma local")
            refreshNotification()
        }
    }

    /**
     * When barge-in is enabled, keep the local wake-word recognizer active during TTS.
     * A detected "Jarvis" stops the current utterance immediately and routes the trailing
     * speech to the local Gemma agent. No remote model is introduced into this path.
     */
    private fun speakLocalResponse(app: JarvisApplication, text: String) {
        val canListen = app.voiceEngine.currentConfig.value.bargeInEnabled && hasRecordAudioPermission()
        if (canListen) {
            liveClient?.startWakeStandby { next -> handleLocalGemmaWakeCommand(next) }
        }
        app.voiceEngine.speak(text) {
            if (!canListen && hasRecordAudioPermission()) {
                liveClient?.startWakeStandby { next -> handleLocalGemmaWakeCommand(next) }
            }
        }
    }

    private fun startLiveModeInsideService(initialPrompt: String?) {
        if (!hasRecordAudioPermission()) {
            microphoneChannel.stop()
            publishState(customStatus = "Permissão RECORD_AUDIO necessária para conversar")
            refreshNotification()
            return
        }

        requestAudioFocus()
        val client = liveClient
        client?.stopWakeStandby(resetStateIfAwaiting = false)

        val app = applicationContext as? JarvisApplication
        val personaStr = if (app?.voiceEngine?.currentConfig?.value?.persona == VoicePersona.FEMININO) {
            "feminino"
        } else {
            "masculino"
        }

        microphoneChannel.setMuted(false)
        setLiveAudioConsumer { pcmBytes, bytesRead, _ ->
            client?.sendPcmAudioFrame(pcmBytes, bytesRead)
        }

        val micStarted = microphoneChannel.start(serviceScope) { pcmBytes, bytesRead, rmsNormalized ->
            liveAudioConsumer?.invoke(pcmBytes, bytesRead, rmsNormalized)
        }

        if (!micStarted) {
            publishState(customStatus = "Falha ao abrir canal de áudio 16 kHz")
            refreshNotification()
            return
        }

        client?.startLiveConversation(
            persona = personaStr,
            useExternalMicFeed = true,
            initialPrompt = initialPrompt
        )

        publishState()
        refreshNotification()
    }

    private fun handleToggleMicrophone() {
        if (!hasRecordAudioPermission()) {
            publishState(customStatus = "Conceda permissão de microfone no aplicativo")
            refreshNotification()
            return
        }

        val client = liveClient
        val currentLiveState = client?.state?.value ?: LiveVoiceState.OFF

        if (currentLiveState == LiveVoiceState.AWAITING_WAKE) {
            // Alterna silenciamento da vigília
            client?.stopWakeStandby(resetStateIfAwaiting = true)
            microphoneChannel.setMuted(true)
        } else if (!microphoneChannel.isCapturing.value && microphoneChannel.isMuted.value) {
            microphoneChannel.setMuted(false)
            startWakeModeInsideService()
            return
        } else if (!microphoneChannel.isCapturing.value) {
            microphoneChannel.setMuted(false)
            microphoneChannel.start(serviceScope) { pcmBytes, bytesRead, rmsNormalized ->
                liveAudioConsumer?.invoke(pcmBytes, bytesRead, rmsNormalized)
            }
        } else {
            microphoneChannel.setMuted(!microphoneChannel.isMuted.value)
        }

        publishState()
        refreshNotification()
    }

    private fun observeMicrophoneTelemetry() {
        rmsCollectorJob?.cancel()
        rmsCollectorJob = serviceScope.launch {
            microphoneChannel.rmsLevel.collect { level ->
                if (_serviceState.value.isRunning) {
                    _serviceState.value = _serviceState.value.copy(micRmsLevel = level)
                }
            }
        }
    }

    private fun observeLiveClientTelemetry() {
        val client = liveClient ?: return
        liveStateCollectorJob?.cancel()
        liveStateCollectorJob = serviceScope.launch {
            launch {
                client.state.collect { state ->
                    if (state == LiveVoiceState.AWAITING_WAKE && microphoneChannel.isCapturing.value) {
                        liveAudioConsumer = null
                        microphoneChannel.stop()
                    }
                    if (isPromotedToForeground) {
                        publishState()
                        refreshNotification()
                    }
                }
            }
            launch {
                client.lastTranscript.collect { tx ->
                    if (isPromotedToForeground) {
                        _serviceState.value = _serviceState.value.copy(lastTranscript = tx)
                    }
                }
            }
            launch {
                client.lastAssistantTranscript.collect { tx ->
                    if (isPromotedToForeground) {
                        _serviceState.value = _serviceState.value.copy(lastAssistantTranscript = tx)
                    }
                }
            }
            launch {
                client.errorMessage.collect { err ->
                    if (isPromotedToForeground) {
                        _serviceState.value = _serviceState.value.copy(errorMessage = err)
                    }
                }
            }
        }
    }

    private fun publishState(customStatus: String? = null) {
        val capturing = microphoneChannel.isCapturing.value
        val muted = microphoneChannel.isMuted.value
        val hasMic = hasRecordAudioPermission()
        val liveState = liveClient?.state?.value ?: LiveVoiceState.OFF
        val wakeActive = liveClient?.wakeStandbyEnabled?.value ?: false

        val status = customStatus ?: when {
            !hasMic -> "Vigília limitada · Microfone não autorizado"
            muted -> "Microfone silenciado pelo usuário"
            liveState == LiveVoiceState.AWAITING_WAKE -> "Aguardando palavra-chave 'Jarvis'"
            liveState == LiveVoiceState.CONNECTING -> "Autenticando modo remoto Gemini Live..."
            liveState == LiveVoiceState.LISTENING -> "Ouvindo você (PCM 16 kHz)"
            liveState == LiveVoiceState.PROCESSING -> "Processando resposta..."
            liveState == LiveVoiceState.SPEAKING -> "JARVIS falando (Voz PT-BR)"
            liveState == LiveVoiceState.RECONNECTING -> "Reconectando canal de voz..."
            liveState == LiveVoiceState.ERROR -> liveClient?.errorMessage?.value ?: "Falha na sessão de voz"
            capturing -> "Canal de áudio 16 kHz ativo"
            else -> "Serviço em primeiro plano operacional"
        }

        _serviceState.value = ForegroundServiceState(
            isRunning = isPromotedToForeground,
            micChannelActive = capturing,
            micMuted = muted,
            micRmsLevel = microphoneChannel.rmsLevel.value,
            liveVoiceState = liveState,
            wakeStandbyActive = wakeActive,
            lastTranscript = liveClient?.lastTranscript?.value.orEmpty(),
            lastAssistantTranscript = liveClient?.lastAssistantTranscript?.value.orEmpty(),
            errorMessage = liveClient?.errorMessage?.value,
            statusText = status
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.foreground_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.foreground_channel_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleMicPendingIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JarvisForegroundService::class.java).apply { action = ACTION_TOGGLE_MIC },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPendingIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val talkPendingIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, JarvisForegroundService::class.java).apply { action = ACTION_START_LIVE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val interruptPendingIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, JarvisForegroundService::class.java).apply { action = ACTION_INTERRUPT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val capturing = microphoneChannel.isCapturing.value
        val muted = microphoneChannel.isMuted.value
        val hasMic = hasRecordAudioPermission()
        val liveState = liveClient?.state?.value ?: LiveVoiceState.OFF

        val contentText = when {
            !hasMic -> "Ativo em segundo plano · Autorize o microfone no app"
            muted -> "Microfone silenciado · Toque em Ativar Mic"
            liveState == LiveVoiceState.AWAITING_WAKE -> "Vigília ativa · Diga 'Jarvis' para conversar"
            liveState == LiveVoiceState.LISTENING -> "Sessão ao vivo · Ouvindo microfone (16 kHz)"
            liveState == LiveVoiceState.PROCESSING -> "Processando sua solicitação..."
            liveState == LiveVoiceState.SPEAKING -> "JARVIS falando · Toque em Interromper se desejar"
            liveState == LiveVoiceState.RECONNECTING -> "Reconectando sessão de voz..."
            capturing -> "Canal de áudio 16 kHz ativo · Pronto para 'Jarvis'"
            else -> "Monitoramento contínuo operacional"
        }

        val micActionLabel = if (muted || (!capturing && liveState != LiveVoiceState.AWAITING_WAKE)) {
            getString(R.string.foreground_action_unmute)
        } else {
            getString(R.string.foreground_action_mute)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.foreground_notif_title))
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openPendingIntent)

        if (liveState == LiveVoiceState.SPEAKING) {
            builder.addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.foreground_action_interrupt),
                interruptPendingIntent
            )
        } else if (liveState == LiveVoiceState.AWAITING_WAKE || liveState == LiveVoiceState.OFF) {
            builder.addAction(
                android.R.drawable.ic_btn_speak_now,
                getString(R.string.foreground_action_talk),
                talkPendingIntent
            )
        }

        builder
            .addAction(android.R.drawable.ic_lock_silent_mode, micActionLabel, toggleMicPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.foreground_action_stop), stopPendingIntent)

        return builder.build()
    }

    private fun refreshNotification() {
        if (!isPromotedToForeground) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun requestAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(audioFocusListener)
            .build()
        audioFocusRequest = req
        am.requestAudioFocus(req)
    }

    private fun abandonAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioFocusRequest?.let { req ->
            runCatching { am.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    private fun acquireWakeLockSafe() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Jarvis::ForegroundVoiceLock").apply {
                setReferenceCounted(false)
                acquire(30 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLockSafe() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun shutdownService() {
        liveAudioConsumer = null
        liveClient?.stopWakeStandby(resetStateIfAwaiting = true)
        liveClient?.stopLiveSession()
        microphoneChannel.stop()
        abandonAudioFocus()
        releaseWakeLockSafe()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        isPromotedToForeground = false
        _serviceState.value = ForegroundServiceState(
            isRunning = false,
            micChannelActive = false,
            micMuted = false,
            micRmsLevel = 0f,
            liveVoiceState = LiveVoiceState.OFF,
            wakeStandbyActive = false,
            statusText = "Serviço encerrado · Microfone liberado"
        )
        stopSelf()
    }
}
