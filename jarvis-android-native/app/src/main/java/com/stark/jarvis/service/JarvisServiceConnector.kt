package com.stark.jarvis.service

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class JarvisServiceCommand {
    START_BACKGROUND,
    START_WAKE_STANDBY,
    START_LIVE_SESSION,
    TOGGLE_MIC,
    INTERRUPT,
    STOP
}

/**
 * Classe utilitária baseada em ServiceConnection que conecta os componentes de UI
 * diretamente à instância ativa do JarvisForegroundService e sincroniza o estado
 * real do serviço em segundo plano.
 */
class JarvisServiceConnector(
    context: Context
) : ServiceConnection {

    companion object {
        private const val TAG = "JARVIS-SVC-CONN"
    }

    private val appContext: Context = context.applicationContext

    private val _isBound = MutableStateFlow(false)
    val isBound: StateFlow<Boolean> = _isBound.asStateFlow()

    private val _serviceState = MutableStateFlow(JarvisForegroundService.serviceState.value)
    val serviceState: StateFlow<ForegroundServiceState> = _serviceState.asStateFlow()

    private var boundService: JarvisForegroundService? = null
    private var bindRequested = false
    @Volatile
    private var lifecycleActive = false
    private var attachedScope: kotlinx.coroutines.CoroutineScope? = null
    private var sharedFallbackJob: Job? = null
    private var boundCollectorJob: Job? = null

    fun setLifecycleActive(active: Boolean) {
        lifecycleActive = active
    }

    fun attachScope(scope: kotlinx.coroutines.CoroutineScope) {
        attachedScope = scope
        if (sharedFallbackJob?.isActive == true) return
        sharedFallbackJob = scope.launch {
            JarvisForegroundService.serviceState.collect { latest ->
                if (boundService == null) {
                    _serviceState.value = latest
                }
                if (latest.isRunning && lifecycleActive && !bindRequested && !_isBound.value) {
                    bindIfRunning()
                } else if (!latest.isRunning && bindRequested) {
                    unbindSafely()
                }
            }
        }
    }

    fun bindIfRunning() {
        if (bindRequested && _isBound.value) return
        val intent = Intent(appContext, JarvisForegroundService::class.java)
        runCatching {
            val bound = appContext.bindService(intent, this, 0)
            bindRequested = bound
            if (!bound) {
                _isBound.value = false
                _serviceState.value = JarvisForegroundService.serviceState.value
            }
        }.onFailure { err ->
            Log.w(TAG, "Falha ao vincular ServiceConnection sem auto-create: ${err.message}")
            bindRequested = false
            _isBound.value = false
        }
    }

    fun unbindSafely() {
        boundCollectorJob?.cancel()
        boundCollectorJob = null
        if (bindRequested) {
            runCatching { appContext.unbindService(this) }
            bindRequested = false
        }
        boundService = null
        _isBound.value = false
        _serviceState.value = JarvisForegroundService.serviceState.value
    }

    fun sendCommand(
        command: JarvisServiceCommand,
        scope: kotlinx.coroutines.CoroutineScope,
        initialPrompt: String? = null
    ) {
        attachScope(scope)
        when (command) {
            JarvisServiceCommand.START_BACKGROUND -> {
                val bound = boundService
                if (bound != null && _isBound.value) {
                    bound.startBackgroundFromClient()
                } else {
                    JarvisForegroundService.start(appContext, enableMic = false)
                    bindIfRunning()
                }
            }
            JarvisServiceCommand.START_WAKE_STANDBY -> {
                val bound = boundService
                if (bound != null && _isBound.value) {
                    bound.startWakeModeFromClient()
                } else {
                    JarvisForegroundService.startWakeStandby(appContext)
                    bindIfRunning()
                }
            }
            JarvisServiceCommand.START_LIVE_SESSION -> {
                val bound = boundService
                if (bound != null && _isBound.value) {
                    bound.startLiveModeFromClient(initialPrompt)
                } else {
                    JarvisForegroundService.startLiveConversation(appContext, initialPrompt)
                    bindIfRunning()
                }
            }
            JarvisServiceCommand.TOGGLE_MIC -> {
                val bound = boundService
                if (bound != null && _isBound.value) {
                    bound.toggleMicrophoneFromClient()
                } else {
                    JarvisForegroundService.toggleMicrophone(appContext)
                    bindIfRunning()
                }
            }
            JarvisServiceCommand.INTERRUPT -> {
                val bound = boundService
                if (bound != null && _isBound.value) {
                    bound.interruptAssistantFromClient()
                } else {
                    JarvisForegroundService.interruptAssistant(appContext)
                }
            }
            JarvisServiceCommand.STOP -> {
                val bound = boundService
                unbindSafely()
                if (bound != null) {
                    bound.stopFromClient()
                } else {
                    JarvisForegroundService.stop(appContext)
                }
            }
        }
    }

    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        val localBinder = service as? JarvisForegroundService.JarvisServiceBinder ?: return
        val instance = localBinder.getService()
        boundService = instance
        _isBound.value = true
        _serviceState.value = instance.currentState.value
        Log.i(TAG, "ServiceConnection vinculada ao JarvisForegroundService.")

        boundCollectorJob?.cancel()
        val collectorScope = attachedScope ?: kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
        )
        boundCollectorJob = collectorScope.launch {
            instance.currentState.collect { realState ->
                _serviceState.value = realState
                if (!realState.isRunning && bindRequested) {
                    unbindSafely()
                }
            }
        }
    }

    override fun onServiceDisconnected(name: ComponentName?) {
        Log.w(TAG, "JarvisForegroundService desconectado inesperadamente.")
        boundCollectorJob?.cancel()
        boundCollectorJob = null
        boundService = null
        _isBound.value = false
        _serviceState.value = JarvisForegroundService.serviceState.value
    }

    override fun onBindingDied(name: ComponentName?) {
        onServiceDisconnected(name)
        bindRequested = false
    }

    override fun onNullBinding(name: ComponentName?) {
        bindRequested = false
        _isBound.value = false
    }

    fun release() {
        lifecycleActive = false
        sharedFallbackJob?.cancel()
        sharedFallbackJob = null
        attachedScope = null
        unbindSafely()
    }
}

/**
 * ViewModel vinculado ao JarvisForegroundService via JarvisServiceConnector (ServiceConnection).
 * Permite aos botões Compose enviarem Start/Stop e sincronizarem o estado real em segundo plano.
 */
class JarvisForegroundViewModel(
    application: Application
) : AndroidViewModel(application), DefaultLifecycleObserver {

    private val connector = JarvisServiceConnector(application)

    val serviceState: StateFlow<ForegroundServiceState> = connector.serviceState
    val isServiceBound: StateFlow<Boolean> = connector.isBound

    init {
        connector.attachScope(viewModelScope)
    }

    override fun onStart(owner: LifecycleOwner) {
        syncWithService()
    }

    override fun onStop(owner: LifecycleOwner) {
        // Desvincula apenas o ServiceConnection da UI; o ForegroundService permanece ativo em background.
        detachBinding()
    }

    fun syncWithService() {
        connector.setLifecycleActive(true)
        connector.attachScope(viewModelScope)
        connector.bindIfRunning()
    }

    fun detachBinding() {
        connector.setLifecycleActive(false)
        connector.unbindSafely()
    }

    fun startService(enableMic: Boolean = true) {
        val cmd = if (enableMic) JarvisServiceCommand.START_WAKE_STANDBY else JarvisServiceCommand.START_BACKGROUND
        connector.sendCommand(cmd, viewModelScope)
    }

    fun startWakeStandby() {
        connector.sendCommand(JarvisServiceCommand.START_WAKE_STANDBY, viewModelScope)
    }

    fun startLiveConversation(initialPrompt: String? = null) {
        connector.sendCommand(JarvisServiceCommand.START_LIVE_SESSION, viewModelScope, initialPrompt)
    }

    fun toggleMicrophone() {
        connector.sendCommand(JarvisServiceCommand.TOGGLE_MIC, viewModelScope)
    }

    fun interruptAssistant() {
        connector.sendCommand(JarvisServiceCommand.INTERRUPT, viewModelScope)
    }

    fun stopService() {
        connector.sendCommand(JarvisServiceCommand.STOP, viewModelScope)
    }

    override fun onCleared() {
        connector.release()
        super.onCleared()
    }
}
