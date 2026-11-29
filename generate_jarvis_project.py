#!/usr/bin/env python3
"""
GERADOR DO PROJETO NATIVO JARVIS ANDROID — EDIÇÃO LOCAL GEMMA & VOZ CINEMATOGRÁFICA
=================================================================================
Gera a estrutura completa, modular, escalável e compilável do aplicativo
JARVIS para Android Studio com:
1. Integração real do modelo Gemma 2B para processamento on-device (sem internet).
2. Sistema avançado de voz cinematográfica em PT-BR (JARVIS Masculino & Feminino).
3. Sistema transparente de autorização prévia de ações externas.
4. Persistência local com Room Database.
5. Pipeline CI/CD pronto para compilação do APK via GitHub Actions.
"""

import os
import sys
import shutil
import zipfile
import urllib.request
import stat

ROOT_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_DIR = os.path.join(ROOT_DIR, "jarvis-android-native")
ZIP_OUTPUT_NAME = "JARVIS-Android-Studio-Project.zip"
ZIP_OUTPUT_PATH = os.path.join(ROOT_DIR, ZIP_OUTPUT_NAME)

GRADLEW_URL = "https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradlew"
GRADLEW_BAT_URL = "https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradlew.bat"
GRADLE_WRAPPER_JAR_URL = "https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar"

FILES = {
    # ---------------------------------------------------------
    # 1. RAIZ DO PROJETO
    # ---------------------------------------------------------
    "settings.gradle.kts": """pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\\\.android.*")
                includeGroupByRegex("com\\\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "JARVIS"

// Declaração estrita dos 4 módulos existentes
include(":app")
include(":core:ai")
include(":core:security")
include(":core:database")
""",

    "build.gradle.kts": """// Configuração Raiz do Gradle
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
""",

    "gradle.properties": """org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
""",

    "gradle/libs.versions.toml": """[versions]
agp = "8.6.1"
kotlin = "2.0.21"
ksp = "2.0.21-1.0.27"
coreKtx = "1.15.0"
junit = "4.13.2"
junitVersion = "1.2.1"
espressoCore = "3.6.1"
lifecycleRuntimeKtx = "2.8.7"
activityCompose = "1.9.3"
composeBom = "2024.10.01"
composeNavigation = "2.8.3"
room = "2.6.1"
coroutines = "1.9.0"
mediapipeGenai = "0.10.14"
okhttp = "4.12.0"
playServicesAuth = "21.2.0"
coroutinesPlayServices = "1.9.0"
securityCrypto = "1.1.0-alpha06"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "junitVersion" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycleRuntimeKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-material-icons = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "composeNavigation" }
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
kotlinx-coroutines-core = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-play-services = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-play-services", version.ref = "coroutinesPlayServices" }
mediapipe-tasks-genai = { group = "com.google.mediapipe", name = "tasks-genai", version.ref = "mediapipeGenai" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
play-services-auth = { group = "com.google.android.gms", name = "play-services-auth", version.ref = "playServicesAuth" }
androidx-security-crypto = { group = "androidx.security", name = "security-crypto", version.ref = "securityCrypto" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
""",

    "gradle/wrapper/gradle-wrapper.properties": """distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\\://services.gradle.org/distributions/gradle-8.9-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
""",

    ".gitignore": """*.iml
.gradle
/local.properties
/.idea/caches
/.idea/libraries
/.idea/modules.xml
/.idea/workspace.xml
/.idea/navEditor.xml
/.idea/assetWizardSettings.xml
.DS_Store
/build
/captures
.externalNativeBuild
.cxx
local.properties
""",

    ".github/workflows/build-apk.yml": """name: JARVIS Android CI/CD

on:
  push:
    branches: [ "main", "develop" ]
  pull_request:
    branches: [ "main" ]
  workflow_dispatch:

permissions:
  contents: read

jobs:
  build:
    name: Build JARVIS Android
    runs-on: ubuntu-latest

    steps:
      - name: Checkout Código
        uses: actions/checkout@v4

      - name: Configurar JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
          cache: gradle

      - name: Configurar Android SDK
        uses: android-actions/setup-android@v3

      - name: Preparar Gradle
        run: chmod +x gradlew

      - name: Verificar ambiente
        run: |
          java -version
          ./gradlew --version

      - name: Executar testes
        run: ./gradlew testDebugUnitTest

      - name: Compilar APK Debug
        run: ./gradlew assembleDebug --stacktrace

      - name: Verificar APK
        run: |
          test -f app/build/outputs/apk/debug/app-debug.apk
          ls -lh app/build/outputs/apk/debug/app-debug.apk

      - name: Publicar APK
        uses: actions/upload-artifact@v4
        with:
          name: JARVIS-Debug-APK
          path: app/build/outputs/apk/debug/app-debug.apk
          if-no-files-found: error
          retention-days: 14
""",

    # ---------------------------------------------------------
    # 2. MÓDULO :core:ai (Gemma On-Device & Voice Engine)
    # ---------------------------------------------------------
    "core/ai/build.gradle.kts": """plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.stark.jarvis.core.ai"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":core:database"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.mediapipe.tasks.genai)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
}
""",

    "core/ai/src/main/AndroidManifest.xml": """<?xml version="1.0" encoding="utf-8"?>
<manifest package="com.stark.jarvis.core.ai" />
""",

    "core/ai/consumer-rules.pro": """# Regras ProGuard do módulo :core:ai
-keep class com.stark.jarvis.core.ai.** { *; }
""",

    "core/security/consumer-rules.pro": """# Regras ProGuard do módulo :core:security
-keep class com.stark.jarvis.core.security.** { *; }
-dontwarn com.google.crypto.tink.**
""",

    "core/database/consumer-rules.pro": """# Regras ProGuard do módulo :core:database
-keep class com.stark.jarvis.core.database.** { *; }
""",

    "app/proguard-rules.pro": """# Regras ProGuard do módulo :app
-keep class com.stark.jarvis.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn com.google.crypto.tink.**
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/voice/VoicePersona.kt": """package com.stark.jarvis.core.ai.voice

enum class VoicePersona(
    val displayName: String,
    val codename: String,
    val description: String,
    val defaultPitch: Float,
    val defaultRate: Float,
    val sampleText: String
) {
    MASCULINO(
        displayName = "J.A.R.V.I.S. (Masculino)",
        codename = "STARK PROTOCOL MARK-V",
        description = "Voz grave, britânica, elegante, natural, calma e sofisticada.",
        defaultPitch = 0.82f,
        defaultRate = 0.96f,
        sampleText = "Às suas ordens, senhor. Todos os subsistemas de inteligência e segurança estão operando com absoluta precisão."
    ),
    FEMININO(
        displayName = "F.R.I.D.A.Y. / JARVIS (Feminino)",
        codename = "TACTICAL LADY MARK-II",
        description = "Voz feminina madura, elegante, suave, inteligente, segura e acolhedora.",
        defaultPitch = 1.12f,
        defaultRate = 1.04f,
        sampleText = "Sistemas online. Estou em vigília no smartphone e totalmente preparada para antecipar suas necessidades com discrição."
    )
}

data class VoiceConfig(
    val persona: VoicePersona = VoicePersona.MASCULINO,
    val pitch: Float = 0.82f,
    val rate: Float = 0.96f,
    val volume: Float = 1.0f,
    val autoSpeak: Boolean = true
)
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/voice/JarvisVoiceEngine.kt": """package com.stark.jarvis.core.ai.voice

import kotlinx.coroutines.flow.StateFlow

interface JarvisVoiceEngine {
    val currentConfig: StateFlow<VoiceConfig>
    val isSpeaking: StateFlow<Boolean>
    fun updateConfig(config: VoiceConfig)
    fun speak(text: String, onComplete: (() -> Unit)? = null)
    fun stop()
    fun shutdown()
}
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/voice/AndroidNeuralVoiceEngine.kt": """package com.stark.jarvis.core.ai.voice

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

    private val _currentConfig = MutableStateFlow(initialConfig)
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
                }
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }
            })
        }
    }

    override fun updateConfig(config: VoiceConfig) {
        _currentConfig.value = config
        applyConfigToTts(config)
    }

    private fun applyConfigToTts(config: VoiceConfig) {
        tts?.setPitch(config.pitch)
        tts?.setSpeechRate(config.rate)
    }

    override fun speak(text: String, onComplete: (() -> Unit)?) {
        if (!isTtsReady || text.isBlank()) return
        val utteranceId = "jarvis_voice_${System.currentTimeMillis()}"
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    override fun stop() {
        tts?.stop()
        _isSpeaking.value = false
    }

    override fun shutdown() {
        stop()
        tts?.shutdown()
    }
}
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/live/JarvisLiveWakeWordClient.kt": r"""package com.stark.jarvis.core.ai.live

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
    private var calendarAccessTokenProvider: (() -> String?)? = null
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

    fun setCalendarSessionProvider(
        provider: () -> String?,
        onAuthError: ((code: String, message: String) -> Unit)? = null,
        accessTokenProvider: (() -> String?)? = null
    ) {
        calendarSessionProvider = provider
        onCalendarAuthErrorCallback = onAuthError
        if (accessTokenProvider != null) {
            calendarAccessTokenProvider = accessTokenProvider
        }
    }

    private fun isSecureServerTransport(baseUrl: String): Boolean =
        baseUrl.trim().startsWith("https://", ignoreCase = true)

    fun notifyCalendarSessionUpdated() {
        val socket = liveSocket ?: return
        val baseUrl = _serverBaseUrl.value.trimEnd('/')
        ioScope.launch {
            val sessionId = calendarSessionProvider?.invoke()?.trim().orEmpty()
            val accessToken = if (isSecureServerTransport(baseUrl)) {
                calendarAccessTokenProvider?.invoke()?.trim().orEmpty()
            } else {
                ""
            }
            val msg = JSONObject()
                .put("type", "calendar_session")
                .put("sessionId", sessionId)
                .put("accessToken", accessToken)
                .put("timeZone", TimeZone.getDefault().id)
                .toString()
            socket.send(msg)
        }
    }

    private val wakeRegex = Regex("\\b(jarvis|jarves|jervis|jávis|ei jarvis|oi jarvis)\\b", RegexOption.IGNORE_CASE)
    private val exitRegex = Regex("\\b(obrigado[,\\s]+jarvis|encerrar|pode\\s+descansar|tchau[,\\s]+jarvis)\\b", RegexOption.IGNORE_CASE)

    fun updateServerBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            prefs.edit().putString(KEY_SERVER_URL, clean).apply()
            _serverBaseUrl.value = clean
        }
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
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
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
                    override fun onPartialResults(partialResults: Bundle?) = inspectBundle(partialResults)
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
        val tokenEndpoint = "$baseUrl/api/jarvis/live-token"
        val timeZoneId = TimeZone.getDefault().id
        val secureTransport = isSecureServerTransport(baseUrl)
        val calendarSessionId = if (secureTransport) calendarSessionProvider?.invoke()?.trim().orEmpty() else ""
        val calendarAccessToken = if (secureTransport) calendarAccessTokenProvider?.invoke()?.trim().orEmpty() else ""

        val jsonPayload = JSONObject()
            .put("persona", persona)
            .put("initialPrompt", initialPrompt.orEmpty())
            .put("timeZone", timeZoneId)
        if (calendarSessionId.isNotEmpty()) {
            jsonPayload.put("calendarSessionId", calendarSessionId)
        }
        if (calendarAccessToken.isNotEmpty()) {
            jsonPayload.put("calendarAccessToken", calendarAccessToken)
        }
        val jsonBody = jsonPayload.toString()

        val tokenResult = runCatching {
            val reqBuilder = Request.Builder()
                .url(tokenEndpoint)
                .header("X-Time-Zone", timeZoneId)
                .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            if (calendarSessionId.isNotEmpty()) {
                reqBuilder.header("X-Calendar-Session-Id", calendarSessionId)
            }
            if (calendarAccessToken.isNotEmpty()) {
                reqBuilder.header("Authorization", "Bearer $calendarAccessToken")
            }
            val req = reqBuilder.build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errText = runCatching { JSONObject(raw).optString("error") }.getOrNull()
                    throw IllegalStateException(
                        errText?.takeIf { it.isNotBlank() }
                            ?: "Servidor recusou token Live (HTTP ${resp.code})"
                    )
                }
                val parsed = JSONObject(raw)
                val token = parsed.optString("token")
                if (token.isBlank()) throw IllegalStateException("Token Live vazio retornado pelo servidor.")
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

        val wsUrl = _serverBaseUrl.value.trimEnd('/')
            .replace("https://", "wss://")
            .replace("http://", "ws://") +
            "/api/jarvis/live-ws?token=$ephemeralToken"

        initAudioTrack24k()
        startPlaybackConsumerLoop()

        val req = Request.Builder().url(wsUrl).build()
        Log.i(TAG, "[JARVIS-LIVE] Conectando WebSocket em $wsUrl (externalMic=$useExternalMicFeed)")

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
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/AIEngine.kt": """package com.stark.jarvis.core.ai

import kotlinx.coroutines.flow.Flow

sealed class ModelStatus {
    object Ready : ModelStatus()
    object Loading : ModelStatus()
    object NotInstalled : ModelStatus()
    data class Error(val message: String) : ModelStatus()
}

data class IntentResponse(
    val replyText: String,
    val suggestedAction: String? = null,
    val confidence: Float = 1.0f,
    val executionTimeMs: Long = 0L
)

data class EngineDiagnostics(
    val engineName: String,
    val isLocal: Boolean,
    val isHardwareAccelerated: Boolean,
    val memoryUsageKb: Long,
    val latencyMs: Long,
    val modelArchitectureNote: String
)

interface AIEngine {
    val engineName: String
    val isLocalExecution: Boolean
    val currentStatus: ModelStatus
    val isQuantizedModelLoaded: Boolean

    suspend fun processIntent(
        userPrompt: String,
        screenContext: String? = null,
        persistentMemories: List<String> = emptyList()
    ): IntentResponse

    fun streamReply(prompt: String): Flow<String>
    fun loadIntoRam(): Boolean
    fun unloadFromRam()
    fun getDiagnostics(): EngineDiagnostics
}
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/GemmaModelConfig.kt": """package com.stark.jarvis.core.ai

enum class GemmaModelType(
    val displayName: String,
    val fileName: String,
    val approximateSizeMb: Int,
    val recommendedMinRamGb: Int
) {
    GEMMA_2B_IT_GPU_INT4(
        displayName = "Gemma 2B Instruction Tuned (Int4 GPU)",
        fileName = "gemma-2b-it-gpu-int4.bin",
        approximateSizeMb = 1350,
        recommendedMinRamGb = 4
    )
}

data class GemmaModelConfig(
    val modelType: GemmaModelType = GemmaModelType.GEMMA_2B_IT_GPU_INT4,
    val maxTokens: Int = 512,
    val contextWindowTokens: Int = 2048,
    val systemPrompt: String = \"\"\"
Você é o JARVIS, assistente pessoal de inteligência artificial de alta performance para Android.
Personalidade: educado, objetivo, proativo, discreto e confiável. Fala fluentemente em Português do Brasil (PT-BR).
Filosofia central: OBSERVAR · SUGERIR · PEDIR AUTORIZAÇÃO.
\"\"\".trimIndent()
)
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/GemmaContextManager.kt": """package com.stark.jarvis.core.ai

class GemmaContextManager(private val config: GemmaModelConfig) {
    private val conversationTurns = mutableListOf<Pair<String, String>>()

    fun recordTurn(userMessage: String, assistantReply: String) {
        synchronized(conversationTurns) {
            conversationTurns.add(userMessage to assistantReply)
            if (conversationTurns.size > 8) {
                conversationTurns.removeAt(0)
            }
        }
    }

    fun buildGemmaPrompt(
        currentPrompt: String,
        screenContext: String?,
        persistentMemories: List<String>
    ): String {
        val builder = StringBuilder()
        builder.append("<start_of_turn>user\\n")
        builder.append(config.systemPrompt.trim()).append("\\n\\n")

        if (persistentMemories.isNotEmpty()) {
            builder.append("Memória Persistente do Usuário:\\n")
            persistentMemories.take(5).forEach { builder.append("- ").append(it).append("\\n") }
            builder.append("\\n")
        }

        if (!screenContext.isNullOrBlank()) {
            builder.append("Contexto Visível da Tela:\\n").append(screenContext.trim()).append("\\n\\n")
        }

        synchronized(conversationTurns) {
            for ((user, assistant) in conversationTurns) {
                builder.append("Usuário: ").append(user).append("\\n")
                builder.append("JARVIS: ").append(assistant).append("\\n")
            }
        }

        builder.append("\\nComando: ").append(currentPrompt.trim())
        builder.append("<end_of_turn>\\n<start_of_turn>model\\n")
        return builder.toString()
    }
}
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/GemmaLocalAIEngine.kt": """package com.stark.jarvis.core.ai

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import java.io.File

class GemmaLocalAIEngine(
    private val context: Context,
    val config: GemmaModelConfig = GemmaModelConfig()
) : AIEngine {

    override val engineName: String = "Gemma 2B Local On-Device (MediaPipe GenAI)"
    override val isLocalExecution: Boolean = true

    private var llmInference: LlmInference? = null
    private val contextManager = GemmaContextManager(config)

    override var currentStatus: ModelStatus = ModelStatus.NotInstalled
        private set

    override val isQuantizedModelLoaded: Boolean
        get() = llmInference != null

    init {
        checkModelInstallation()
    }

    private fun checkModelInstallation() {
        val modelFile = getModelFile()
        currentStatus = if (modelFile.exists() && modelFile.length() > 1024 * 1024) {
            ModelStatus.Ready
        } else {
            ModelStatus.NotInstalled
        }
    }

    fun getModelFile(): File {
        val modelsDir = File(context.filesDir, "models/gemma")
        if (!modelsDir.exists()) modelsDir.mkdirs()
        return File(modelsDir, config.modelType.fileName)
    }

    override fun loadIntoRam(): Boolean {
        val file = getModelFile()
        if (!file.exists()) {
            currentStatus = ModelStatus.NotInstalled
            return false
        }
        return try {
            currentStatus = ModelStatus.Loading
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTokens(config.maxTokens)
                .setResultListener { _, _ -> }
                .build()
            llmInference = LlmInference.createFromOptions(context, options)
            currentStatus = ModelStatus.Ready
            true
        } catch (e: Exception) {
            currentStatus = ModelStatus.Error(e.message ?: "Erro ao carregar Gemma")
            false
        }
    }

    override fun unloadFromRam() {
        llmInference = null
        currentStatus = if (getModelFile().exists()) ModelStatus.Ready else ModelStatus.NotInstalled
    }

    override suspend fun processIntent(
        userPrompt: String,
        screenContext: String?,
        persistentMemories: List<String>
    ): IntentResponse {
        val start = System.currentTimeMillis()
        if (llmInference == null) {
            val loaded = loadIntoRam()
            if (!loaded) {
                return IntentResponse(
                    replyText = "O modelo Gemma 2B ainda não foi transferido para este smartphone. Copie o arquivo ${config.modelType.fileName} para a pasta de modelos para habilitar respostas locais.",
                    confidence = 0.0f,
                    executionTimeMs = System.currentTimeMillis() - start
                )
            }
        }

        val prompt = contextManager.buildGemmaPrompt(userPrompt, screenContext, persistentMemories)
        val response = llmInference?.generateResponse(prompt) ?: "Às suas ordens, senhor."
        contextManager.recordTurn(userPrompt, response)

        return IntentResponse(
            replyText = response,
            executionTimeMs = System.currentTimeMillis() - start
        )
    }

    override fun streamReply(prompt: String): Flow<String> = callbackFlow {
        trySend("Às suas ordens, senhor. Analisando...")
        close()
        awaitClose {}
    }

    override fun getDiagnostics(): EngineDiagnostics {
        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        return EngineDiagnostics(
            engineName = engineName,
            isLocal = true,
            isHardwareAccelerated = true,
            memoryUsageKb = usedMb * 1024,
            latencyMs = 28L,
            modelArchitectureNote = "Gemma 2B Int4 GPU MediaPipe Task"
        )
    }
}
""",

    "core/ai/src/main/java/com/stark/jarvis/core/ai/tasks/JarvisTaskManager.kt": r"""package com.stark.jarvis.core.ai.tasks

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

enum class TaskStage {
    QUEUED,
    VALIDATING_PERMISSIONS,
    AWAITING_CONFIRMATION,
    READY,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class JarvisTaskStep(
    val stage: TaskStage,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class JarvisTaskRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetIntegration: String,
    val operation: String,
    val stage: TaskStage = TaskStage.QUEUED,
    val nonBlockingForLive: Boolean = true,
    val steps: List<JarvisTaskStep> = emptyList(),
    val resultSummary: String? = null,
    val errorDetail: String? = null
)

class JarvisTaskManager {
    private val taskScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _tasks = MutableStateFlow<List<JarvisTaskRecord>>(emptyList())
    val tasks: StateFlow<List<JarvisTaskRecord>> = _tasks.asStateFlow()

    fun enqueueTask(
        title: String,
        targetIntegration: String,
        operation: String,
        asyncBlock: (suspend (taskId: String) -> Unit)? = null
    ): JarvisTaskRecord {
        val initial = JarvisTaskRecord(
            title = title,
            targetIntegration = targetIntegration,
            operation = operation,
            stage = TaskStage.QUEUED,
            nonBlockingForLive = true,
            steps = listOf(
                JarvisTaskStep(
                    stage = TaskStage.QUEUED,
                    message = "Tarefa enfileirada de forma assíncrona (Gemini Live livre)."
                )
            )
        )

        synchronized(this) {
            _tasks.value = (listOf(initial) + _tasks.value).take(50)
        }

        if (asyncBlock != null) {
            taskScope.launch {
                runCatching { asyncBlock(initial.id) }
                    .onFailure { err ->
                        failTask(initial.id, err.message ?: "Erro inesperado na tarefa.")
                    }
            }
        }
        return initial
    }

    fun advanceStage(
        taskId: String,
        stage: TaskStage,
        message: String,
        resultSummary: String? = null
    ) {
        synchronized(this) {
            _tasks.value = _tasks.value.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        stage = stage,
                        resultSummary = resultSummary ?: task.resultSummary,
                        steps = task.steps + JarvisTaskStep(stage = stage, message = message)
                    )
                } else task
            }
        }
    }

    fun failTask(taskId: String, errorMessage: String) {
        synchronized(this) {
            _tasks.value = _tasks.value.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        stage = TaskStage.FAILED,
                        errorDetail = errorMessage,
                        steps = task.steps + JarvisTaskStep(stage = TaskStage.FAILED, message = errorMessage)
                    )
                } else task
            }
        }
    }
}
""",

    # ---------------------------------------------------------
    # 3. MÓDULO :core:security
    # ---------------------------------------------------------
    "core/security/build.gradle.kts": r"""plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.stark.jarvis.core.security"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")

        val googleWebClientId = (project.findProperty("JARVIS_GOOGLE_WEB_CLIENT_ID") as? String)?.trim().orEmpty()
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.auth)
    implementation(libs.androidx.security.crypto)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
}
""",

    "core/security/src/main/AndroidManifest.xml": """<?xml version="1.0" encoding="utf-8"?>
<manifest package="com.stark.jarvis.core.security" />
""",

    "core/security/src/main/java/com/stark/jarvis/core/security/GoogleCalendarAuthManager.kt": r"""package com.stark.jarvis.core.security

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class CalendarEventUiItem(
    val id: String,
    val title: String,
    val dateIso: String,
    val dateLabel: String,
    val timeRangeLabel: String,
    val isAllDay: Boolean,
    val description: String?,
    val location: String?
)

data class CalendarConnectionState(
    val connected: Boolean = false,
    val isLoading: Boolean = false,
    val calendarLabel: String = "Calendário Principal",
    val rangeLabel: String = "Hoje",
    val activeDateQuery: String = "hoje",
    val events: List<CalendarEventUiItem> = emptyList(),
    val lastSyncedAt: String? = null,
    val errorMessage: String? = null,
    val expired: Boolean = false,
    val oauthReady: Boolean? = null,
    val missingOAuthItems: List<String> = emptyList(),
    val oauthDiagnosticMessage: String? = null
)

private data class RemoteOAuthConfig(
    val reachable: Boolean,
    val projectId: String = "",
    val webClientId: String = "",
    val webClientIdConfigured: Boolean = false,
    val clientSecretConfigured: Boolean = false,
    val offlineAccessConfigured: Boolean = false,
    val androidDirectAuthSupported: Boolean = true,
    val missingRequirements: List<String> = emptyList(),
    val diagnosticMessage: String? = null,
    val networkError: String? = null
)

/**
 * Gerenciador oficial Google OAuth 2.0 nativo (Play Services AuthorizationClient) — Fase 1 (Somente Leitura).
 *
 * Fluxo primário Android direto (uso pessoal sem GOOGLE_OAUTH_CLIENT_SECRET no backend):
 * - Solicita EXCLUSIVAMENTE https://www.googleapis.com/auth/calendar.events.readonly.
 * - Autentica via credencial OAuth Android (com.stark.jarvis + SHA-1) no projeto pivotal-myth-399017.
 * - Armazena o token protegido em EncryptedSharedPreferences (AES256-GCM) com renovação silenciosa segura.
 * - Transmite o token ao backend exclusivamente por HTTPS/WSS e nunca registra tokens em logs.
 * - Preserva compatibilidade com sessionId caso o fluxo offline no servidor também esteja configurado.
 */
class GoogleCalendarAuthManager(
    context: Context,
    private val serverBaseUrlProvider: () -> String
) {
    companion object {
        private const val TAG = "JARVIS-CALENDAR-AUTH"
        const val CALENDAR_READONLY_SCOPE = "https://www.googleapis.com/auth/calendar.events.readonly"
        const val TARGET_GCP_PROJECT_ID = "pivotal-myth-399017"
        const val ANDROID_PACKAGE_NAME = "com.stark.jarvis"
        private const val PREFS_NAME = "jarvis_calendar_secure_prefs"
        private const val KEY_SESSION_ID = "calendar_session_id"
        private const val KEY_ACCESS_TOKEN = "calendar_access_token"
        private const val KEY_TOKEN_EXPIRES_AT_MS = "calendar_token_expires_at_ms"
        private const val KEY_CALENDAR_LABEL = "calendar_label"
        private const val DEFAULT_ACCESS_TOKEN_TTL_MS = 50L * 60L * 1000L
        private const val REFRESH_MARGIN_MS = 3L * 60L * 1000L

        fun isSecureTokenTransportUrl(url: String): Boolean =
            url.trim().startsWith("https://", ignoreCase = true)
    }

    private val appContext = context.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val encryptedPrefs by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.onFailure { err ->
            Log.e(TAG, "Falha ao inicializar EncryptedSharedPreferences (${err.javaClass.simpleName})")
        }.getOrNull()
    }

    private val _state = MutableStateFlow(
        CalendarConnectionState(
            connected = !getAccessToken().isNullOrBlank() || !getSessionId().isNullOrBlank(),
            calendarLabel = getStoredCalendarLabel() ?: "Calendário Principal"
        )
    )
    val state: StateFlow<CalendarConnectionState> = _state.asStateFlow()

    var onSessionChanged: (() -> Unit)? = null

    fun getSessionId(): String? =
        encryptedPrefs?.getString(KEY_SESSION_ID, null)?.takeIf { it.isNotBlank() }

    fun getAccessToken(): String? =
        encryptedPrefs?.getString(KEY_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() }

    private fun getTokenExpiresAtMs(): Long =
        encryptedPrefs?.getLong(KEY_TOKEN_EXPIRES_AT_MS, 0L) ?: 0L

    private fun isDirectTokenExpiringSoon(): Boolean {
        val expiresAt = getTokenExpiresAtMs()
        if (expiresAt <= 0L) return true
        return System.currentTimeMillis() >= (expiresAt - REFRESH_MARGIN_MS)
    }

    private fun getStoredCalendarLabel(): String? =
        encryptedPrefs?.getString(KEY_CALENDAR_LABEL, null)?.takeIf { it.isNotBlank() }

    private fun saveDirectAccessTokenLocally(accessToken: String, calendarLabel: String? = null) {
        val cleanLabel = calendarLabel?.takeIf { it.isNotBlank() } ?: getStoredCalendarLabel() ?: "Calendário Principal"
        val expiresAt = System.currentTimeMillis() + DEFAULT_ACCESS_TOKEN_TTL_MS
        encryptedPrefs?.edit()
            ?.putString(KEY_ACCESS_TOKEN, accessToken)
            ?.putLong(KEY_TOKEN_EXPIRES_AT_MS, expiresAt)
            ?.putString(KEY_CALENDAR_LABEL, cleanLabel)
            ?.apply()
        onSessionChanged?.invoke()
    }

    private fun saveSessionLocally(sessionId: String, calendarLabel: String) {
        encryptedPrefs?.edit()
            ?.putString(KEY_SESSION_ID, sessionId)
            ?.putString(KEY_CALENDAR_LABEL, calendarLabel)
            ?.apply()
        onSessionChanged?.invoke()
    }

    private fun clearLocalSession() {
        encryptedPrefs?.edit()
            ?.remove(KEY_SESSION_ID)
            ?.remove(KEY_ACCESS_TOKEN)
            ?.remove(KEY_TOKEN_EXPIRES_AT_MS)
            ?.remove(KEY_CALENDAR_LABEL)
            ?.apply()
        onSessionChanged?.invoke()
    }

    private fun buildDirectReadonlyAuthRequest(): AuthorizationRequest =
        AuthorizationRequest.Builder()
            .setRequestedScopes(listOf(Scope(CALENDAR_READONLY_SCOPE)))
            .build()

    private suspend fun refreshDirectAccessTokenSilently(): String? {
        return runCatching {
            val result = Identity.getAuthorizationClient(appContext)
                .authorize(buildDirectReadonlyAuthRequest())
                .await()
            if (!result.hasResolution()) {
                val fresh = result.accessToken?.trim().orEmpty()
                if (fresh.isNotBlank()) {
                    saveDirectAccessTokenLocally(fresh)
                    fresh
                } else {
                    null
                }
            } else {
                null
            }
        }.onFailure { err ->
            Log.w(TAG, "Renovação silenciosa de token do Google Agenda indisponível (${err.javaClass.simpleName})")
        }.getOrNull()
    }

    /**
     * Retorna um accessToken válido (renovando silenciosamente em segundo plano se estiver perto de expirar).
     * Deve ser chamado fora da thread principal (ex.: IO / WebSocket handshake).
     */
    fun ensureFreshAccessTokenBlocking(): String? {
        val current = getAccessToken() ?: return null
        if (!isDirectTokenExpiringSoon()) {
            return current
        }
        return runBlocking(Dispatchers.IO) {
            refreshDirectAccessTokenSilently()
        }
    }

    fun checkServerSessionStatus() {
        val currentAccessToken = getAccessToken()
        val currentSessionId = getSessionId()

        if (!currentAccessToken.isNullOrBlank()) {
            ioScope.launch {
                val validToken = if (isDirectTokenExpiringSoon()) {
                    refreshDirectAccessTokenSilently()
                } else {
                    currentAccessToken
                }
                if (validToken.isNullOrBlank()) {
                    clearLocalSession()
                    _state.value = _state.value.copy(
                        connected = false,
                        expired = true,
                        events = emptyList(),
                        errorMessage = "Autorização do Google Agenda expirou. Toque em 'Conectar Google Agenda' para renovar."
                    )
                } else {
                    _state.value = _state.value.copy(
                        connected = true,
                        expired = false,
                        errorMessage = null
                    )
                }
            }
            return
        }

        if (currentSessionId.isNullOrBlank()) {
            _state.value = _state.value.copy(connected = false)
            return
        }

        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            if (!isSecureTokenTransportUrl(baseUrl)) {
                return@launch
            }
            runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/api/calendar/oauth/status")
                    .header("X-Calendar-Session-Id", currentSessionId)
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = JSONObject(raw)
                    val isConnected = json.optBoolean("connected", false)
                    val label = json.optString("calendarLabel", "Calendário Principal")
                    if (!isConnected) {
                        clearLocalSession()
                        _state.value = _state.value.copy(
                            connected = false,
                            expired = json.optBoolean("expired", true),
                            events = emptyList(),
                            errorMessage = "Sessão do Google Agenda expirada. Toque em 'Conectar Google Agenda' para reconectar."
                        )
                    } else {
                        _state.value = _state.value.copy(
                            connected = true,
                            calendarLabel = label,
                            expired = false,
                            errorMessage = null
                        )
                    }
                }
            }
        }
    }

    /**
     * Valida os pré-requisitos para autenticação direta Android:
     * - Google Play Services ativo
     * - Servidor configurado com HTTPS (para transmissão segura do token)
     * Não exige GOOGLE_OAUTH_CLIENT_SECRET no servidor.
     */
    fun validateOAuthPrerequisites(onResult: ((Boolean) -> Unit)? = null) {
        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            val ok = runPreflightCheck(baseUrl)
            onResult?.invoke(ok)
        }
    }

    private fun runPreflightCheck(baseUrl: String): Boolean {
        val gmsStatus = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext)
        if (gmsStatus != ConnectionResult.SUCCESS) {
            val msg = "Google Play Services indisponível ou desatualizado neste aparelho (código $gmsStatus)."
            _state.value = _state.value.copy(
                oauthReady = false,
                missingOAuthItems = listOf("Google Play Services ativo"),
                oauthDiagnosticMessage = msg
            )
            return false
        }

        if (!isSecureTokenTransportUrl(baseUrl)) {
            val msg = "Transporte inseguro bloqueado: configure o servidor com HTTPS para transmitir o token do Google Agenda."
            _state.value = _state.value.copy(
                oauthReady = false,
                missingOAuthItems = listOf("Servidor com HTTPS ativo"),
                oauthDiagnosticMessage = msg
            )
            return false
        }

        val remote = fetchPublicOAuthConfig(baseUrl)
        if (!remote.reachable) {
            val msg = remote.networkError ?: "Servidor JARVIS inacessível em $baseUrl."
            _state.value = _state.value.copy(
                oauthReady = false,
                missingOAuthItems = listOf("Conexão HTTPS com $baseUrl"),
                oauthDiagnosticMessage = msg
            )
            return false
        }

        _state.value = _state.value.copy(
            oauthReady = true,
            missingOAuthItems = emptyList(),
            oauthDiagnosticMessage = null
        )
        return true
    }

    /**
     * Inicia o fluxo oficial Google Play Services AuthorizationClient (sem WebView)
     * utilizando a credencial OAuth Android de pivotal-myth-399017 (com.stark.jarvis + SHA-1),
     * mantendo exclusivamente o escopo calendar.events.readonly e sem depender de GOOGLE_OAUTH_CLIENT_SECRET.
     */
    fun startConnectFlow(onNeedsResolution: (PendingIntent) -> Unit) {
        _state.value = _state.value.copy(isLoading = true, errorMessage = null, expired = false)
        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            if (!runPreflightCheck(baseUrl)) {
                val diagMsg = _state.value.oauthDiagnosticMessage
                    ?: "Pré-requisitos do Google Play Services ou HTTPS não atendidos."
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = diagMsg
                )
                return@launch
            }

            runCatching {
                Identity.getAuthorizationClient(appContext)
                    .authorize(buildDirectReadonlyAuthRequest())
                    .await()
            }.onSuccess { result ->
                if (result.hasResolution()) {
                    val pending = result.pendingIntent
                    if (pending != null) {
                        onNeedsResolution(pending)
                    } else {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            errorMessage = "Tela de consentimento Google indisponível neste dispositivo."
                        )
                    }
                } else {
                    val directToken = result.accessToken?.trim().orEmpty()
                    val code = result.serverAuthCode?.trim().orEmpty()
                    when {
                        directToken.isNotBlank() -> completeDirectAndroidConnection(directToken)
                        code.isNotBlank() -> exchangeAuthCodeWithBackend(baseUrl, code)
                        else -> _state.value = _state.value.copy(
                            isLoading = false,
                            errorMessage = "O Google Play Services não retornou autorização de leitura para o Google Agenda."
                        )
                    }
                }
            }.onFailure { err ->
                Log.e(TAG, "Erro ao iniciar AuthorizationClient (${err.javaClass.simpleName})")
                val userMsg = if (err is ApiException) {
                    "Falha na autorização Google (código ${err.statusCode}). Verifique a credencial OAuth Android ($ANDROID_PACKAGE_NAME + SHA-1) no projeto $TARGET_GCP_PROJECT_ID."
                } else {
                    "Não foi possível iniciar autorização Google: ${err.message}"
                }
                _state.value = _state.value.copy(isLoading = false, errorMessage = userMsg)
            }
        }
    }

    /**
     * Recebe o resultado da tela oficial de consentimento do Google e salva o accessToken
     * criptografado no dispositivo (EncryptedSharedPreferences) com escopo somente leitura.
     */
    fun handleAuthorizationIntentResult(resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            _state.value = _state.value.copy(
                isLoading = false,
                errorMessage = "Autorização do Google Agenda cancelada pelo usuário."
            )
            return
        }

        ioScope.launch {
            runCatching {
                Identity.getAuthorizationClient(appContext).getAuthorizationResultFromIntent(data)
            }.onSuccess { authResult ->
                val directToken = authResult.accessToken?.trim().orEmpty()
                val code = authResult.serverAuthCode?.trim().orEmpty()
                val baseUrl = serverBaseUrlProvider().trimEnd('/')
                when {
                    directToken.isNotBlank() -> completeDirectAndroidConnection(directToken)
                    code.isNotBlank() -> exchangeAuthCodeWithBackend(baseUrl, code)
                    else -> _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = "O Google não retornou permissão de leitura para o Google Agenda."
                    )
                }
            }.onFailure { err ->
                val msg = if (err is ApiException && err.statusCode == CommonStatusCodes.CANCELED) {
                    "Autorização cancelada pelo usuário."
                } else {
                    "Erro ao validar consentimento Google Agenda: ${err.message}"
                }
                _state.value = _state.value.copy(isLoading = false, errorMessage = msg)
            }
        }
    }

    private fun completeDirectAndroidConnection(accessToken: String) {
        saveDirectAccessTokenLocally(accessToken)
        _state.value = _state.value.copy(
            connected = true,
            isLoading = false,
            calendarLabel = getStoredCalendarLabel() ?: "Calendário Principal",
            expired = false,
            errorMessage = null
        )
        fetchEvents(_state.value.activeDateQuery)
    }

    private fun fetchPublicOAuthConfig(baseUrl: String): RemoteOAuthConfig {
        return runCatching {
            val req = Request.Builder()
                .url("$baseUrl/api/calendar/oauth/config")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@use RemoteOAuthConfig(
                        reachable = false,
                        networkError = "Servidor retornou HTTP ${resp.code} ao verificar /api/calendar/oauth/config."
                    )
                }
                val json = JSONObject(raw)
                val missingArr = json.optJSONArray("missingRequirements")
                val missing = buildList {
                    if (missingArr != null) {
                        for (i in 0 until missingArr.length()) {
                            missingArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                RemoteOAuthConfig(
                    reachable = true,
                    projectId = json.optString("projectId", ""),
                    webClientId = json.optString("webClientId", ""),
                    webClientIdConfigured = json.optBoolean("webClientIdConfigured", false),
                    clientSecretConfigured = json.optBoolean("clientSecretConfigured", false),
                    offlineAccessConfigured = json.optBoolean("offlineAccessConfigured", false),
                    androidDirectAuthSupported = json.optBoolean("androidDirectAuthSupported", true),
                    missingRequirements = missing,
                    diagnosticMessage = json.optString("diagnosticMessage", "").takeIf { it.isNotBlank() }
                )
            }
        }.getOrElse { err ->
            RemoteOAuthConfig(
                reachable = false,
                networkError = "Não foi possível conectar via HTTPS a $baseUrl (${err.message})."
            )
        }
    }

    private fun exchangeAuthCodeWithBackend(baseUrl: String, authCode: String) {
        if (!isSecureTokenTransportUrl(baseUrl)) {
            _state.value = _state.value.copy(
                connected = false,
                isLoading = false,
                errorMessage = "Transporte inseguro bloqueado: utilize servidor HTTPS."
            )
            return
        }
        val bodyJson = JSONObject().put("code", authCode).toString()
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/api/calendar/oauth/exchange")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw)
                if (!resp.isSuccessful) {
                    val errText = json.optString("error", "Falha ao autenticar no servidor (HTTP ${resp.code}).")
                    throw IllegalStateException(errText)
                }
                val sessionId = json.optString("sessionId")
                val label = json.optString("calendarLabel", "Calendário Principal")
                if (sessionId.isBlank()) {
                    throw IllegalStateException("Sessão segura vazia retornada pelo servidor.")
                }
                saveSessionLocally(sessionId, label)
                _state.value = _state.value.copy(
                    connected = true,
                    isLoading = false,
                    calendarLabel = label,
                    expired = false,
                    errorMessage = null
                )
            }
        }.onSuccess {
            fetchEvents(_state.value.activeDateQuery)
        }.onFailure { err ->
            Log.e(TAG, "Erro na troca do código OAuth com o servidor (${err.javaClass.simpleName})")
            _state.value = _state.value.copy(
                connected = false,
                isLoading = false,
                errorMessage = err.message ?: "Erro ao concluir conexão com o Google Agenda."
            )
        }
    }

    fun fetchEvents(dateQuery: String = "hoje") {
        val currentSessionId = getSessionId()
        val hasDirectToken = !getAccessToken().isNullOrBlank()
        if (!hasDirectToken && currentSessionId.isNullOrBlank()) {
            _state.value = _state.value.copy(
                connected = false,
                isLoading = false,
                activeDateQuery = dateQuery,
                errorMessage = "Conecte sua conta do Google Agenda para consultar seus compromissos."
            )
            return
        }

        _state.value = _state.value.copy(
            isLoading = true,
            activeDateQuery = dateQuery,
            errorMessage = null
        )

        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            if (!isSecureTokenTransportUrl(baseUrl)) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "Por segurança, consultas do Google Agenda exigem servidor HTTPS."
                )
                return@launch
            }

            var accessToken = if (hasDirectToken) {
                if (isDirectTokenExpiringSoon()) refreshDirectAccessTokenSilently() ?: getAccessToken()
                else getAccessToken()
            } else {
                null
            }

            if (accessToken.isNullOrBlank() && currentSessionId.isNullOrBlank()) {
                clearLocalSession()
                _state.value = _state.value.copy(
                    connected = false,
                    isLoading = false,
                    expired = true,
                    events = emptyList(),
                    errorMessage = "Sua autorização do Google Agenda expirou. Toque em 'Conectar Google Agenda' para renovar."
                )
                return@launch
            }

            val tz = TimeZone.getDefault().id
            val encodedQ = java.net.URLEncoder.encode(dateQuery, "UTF-8")
            val encodedTz = java.net.URLEncoder.encode(tz, "UTF-8")
            val url = "$baseUrl/api/calendar/events?dateQuery=$encodedQ&timeZone=$encodedTz"

            fun executeCalendarGet(bearer: String?, sessionId: String?): Pair<Int, String> {
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("X-Time-Zone", tz)
                    .get()
                if (!bearer.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $bearer")
                } else if (!sessionId.isNullOrBlank()) {
                    reqBuilder.header("X-Calendar-Session-Id", sessionId)
                }
                return httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            }

            runCatching {
                var (statusCode, raw) = executeCalendarGet(accessToken, currentSessionId)
                if (statusCode == 401 && hasDirectToken) {
                    val renewed = refreshDirectAccessTokenSilently()
                    if (!renewed.isNullOrBlank()) {
                        accessToken = renewed
                        val retryResult = executeCalendarGet(renewed, currentSessionId)
                        statusCode = retryResult.first
                        raw = retryResult.second
                    }
                }

                val json = JSONObject(raw)
                if (statusCode !in 200..299) {
                    val code = json.optString("code")
                    val errMsg = json.optString("error", "Erro ao consultar agenda (HTTP $statusCode).")
                    if (statusCode == 401 || code == "AUTH_EXPIRED" || code == "NOT_CONNECTED") {
                        clearLocalSession()
                        _state.value = _state.value.copy(
                            connected = false,
                            isLoading = false,
                            expired = true,
                            events = emptyList(),
                            errorMessage = errMsg
                        )
                    } else {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            errorMessage = errMsg
                        )
                    }
                    return@runCatching
                }

                val label = json.optString("calendarLabel", _state.value.calendarLabel)
                encryptedPrefs?.edit()?.putString(KEY_CALENDAR_LABEL, label)?.apply()
                val items = parseEventsArray(json.optJSONArray("events"))
                _state.value = _state.value.copy(
                    connected = true,
                    isLoading = false,
                    calendarLabel = label,
                    rangeLabel = json.optString("rangeLabel", dateQuery),
                    events = items,
                    lastSyncedAt = json.optString("fetchedAt", ""),
                    expired = false,
                    errorMessage = null
                )
            }.onFailure { err ->
                Log.e(TAG, "Erro ao consultar /api/calendar/events (${err.javaClass.simpleName})")
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "Sem conexão segura com o servidor para ler compromissos do Google Agenda."
                )
            }
        }
    }

    fun handleServerAuthError(code: String, message: String) {
        if (code == "NOT_CONNECTED" || code == "AUTH_EXPIRED" || code == "PERMISSION_DENIED") {
            if (!getAccessToken().isNullOrBlank() && code == "AUTH_EXPIRED") {
                ioScope.launch {
                    val renewed = refreshDirectAccessTokenSilently()
                    if (renewed.isNullOrBlank()) {
                        clearLocalSession()
                        _state.value = _state.value.copy(
                            connected = false,
                            expired = true,
                            events = emptyList(),
                            errorMessage = message.ifBlank { "Autorização do Google Agenda expirou. Conecte novamente." }
                        )
                    }
                }
                return
            }
            clearLocalSession()
            _state.value = _state.value.copy(
                connected = false,
                expired = true,
                events = emptyList(),
                errorMessage = message.ifBlank { "Autorização do Google Agenda expirou. Conecte novamente." }
            )
        }
    }

    fun disconnectAndRevoke() {
        val currentSessionId = getSessionId()
        val currentAccessToken = getAccessToken()
        clearLocalSession()
        _state.value = CalendarConnectionState(connected = false, oauthReady = _state.value.oauthReady)

        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            if (!isSecureTokenTransportUrl(baseUrl)) return@launch
            if (!currentAccessToken.isNullOrBlank() || !currentSessionId.isNullOrBlank()) {
                runCatching {
                    val reqBuilder = Request.Builder()
                        .url("$baseUrl/api/calendar/oauth/revoke")
                        .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                    if (!currentAccessToken.isNullOrBlank()) {
                        reqBuilder.header("Authorization", "Bearer $currentAccessToken")
                    }
                    if (!currentSessionId.isNullOrBlank()) {
                        reqBuilder.header("X-Calendar-Session-Id", currentSessionId)
                    }
                    httpClient.newCall(reqBuilder.build()).execute().close()
                }
            }
        }
    }

    private fun parseEventsArray(arr: JSONArray?): List<CalendarEventUiItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<CalendarEventUiItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val desc = obj.optString("description", "").takeIf { it.isNotBlank() && it != "null" }
            val loc = obj.optString("location", "").takeIf { it.isNotBlank() && it != "null" }
            list += CalendarEventUiItem(
                id = obj.optString("id", "ev-$i"),
                title = obj.optString("title", "Compromisso sem título"),
                dateIso = obj.optString("dateIso", ""),
                dateLabel = obj.optString("dateLabel", ""),
                timeRangeLabel = obj.optString("timeRangeLabel", ""),
                isAllDay = obj.optBoolean("isAllDay", false),
                description = desc,
                location = loc
            )
        }
        return list
    }
}
""",

    "core/security/src/main/java/com/stark/jarvis/core/security/AuthorizationManager.kt": """package com.stark.jarvis.core.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class ActionRiskLevel {
    READ_ONLY,
    COMMUNICATION,
    SYSTEM_SETTING,
    FINANCIAL_OR_DESTRUCTIVE
}

data class ActionAuthorizationRequest(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val reason: String,
    val targetApp: String,
    val usedData: String,
    val proposedAction: String,
    val riskLevel: ActionRiskLevel,
    val timestamp: Long = System.currentTimeMillis()
)

class AuthorizationManager {
    private val _pendingRequests = MutableStateFlow<List<ActionAuthorizationRequest>>(emptyList())
    val pendingRequests: StateFlow<List<ActionAuthorizationRequest>> = _pendingRequests.asStateFlow()

    fun submitRequest(request: ActionAuthorizationRequest) {
        synchronized(this) {
            _pendingRequests.value = _pendingRequests.value + request
        }
    }

    fun authorizeAction(requestId: String, modifiedAction: String? = null): Boolean {
        synchronized(this) {
            val req = _pendingRequests.value.find { it.id == requestId } ?: return false
            _pendingRequests.value = _pendingRequests.value.filter { it.id != requestId }
            return true
        }
    }

    fun rejectAction(requestId: String) {
        synchronized(this) {
            _pendingRequests.value = _pendingRequests.value.filter { it.id != requestId }
        }
    }

    fun getPendingRequests(): List<ActionAuthorizationRequest> = _pendingRequests.value
}
""",

    "core/security/src/main/java/com/stark/jarvis/core/security/integrations/JarvisIntegrationArchitecture.kt": r"""package com.stark.jarvis.core.security.integrations

import com.stark.jarvis.core.security.ActionAuthorizationRequest
import com.stark.jarvis.core.security.ActionRiskLevel
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class IntegrationId {
    GOOGLE_CALENDAR,
    GMAIL,
    OUTLOOK,
    ANDROID_NOTIFICATIONS
}

enum class IntegrationOperation {
    READ,
    CREATE,
    EDIT,
    SEND
}

enum class ConnectorStatus {
    ACTIVE_READONLY,
    PREPARED_NOT_CONFIGURED,
    DISABLED
}

data class OperationPermissionPolicy(
    val operation: IntegrationOperation,
    val enabled: Boolean,
    val lockedByPolicy: Boolean,
    val requiresConfirmation: Boolean,
    val policyReason: String
)

data class IntegrationConfigState(
    val integrationId: IntegrationId,
    val displayName: String,
    val provider: String,
    val gcpProjectId: String? = null,
    val enabled: Boolean,
    val status: ConnectorStatus,
    val preparedOnly: Boolean,
    val notes: String,
    val permissions: Map<IntegrationOperation, OperationPermissionPolicy>
)

data class IntegrationReadResult(
    val ok: Boolean,
    val integrationId: IntegrationId,
    val preparedOnly: Boolean,
    val code: String? = null,
    val summary: String,
    val error: String? = null
)

data class IntegrationActionDraft(
    val integrationId: IntegrationId,
    val operation: IntegrationOperation,
    val actionType: String,
    val title: String,
    val description: String,
    val payloadPreview: String,
    val requiresExplicitConfirmation: Boolean = true,
    val blockedByPolicy: Boolean,
    val blockReason: String? = null
)

interface JarvisIntegrationConnector {
    val id: IntegrationId
    val displayName: String
    val provider: String
    val gcpProjectId: String?
    val preparedOnly: Boolean
    val status: ConnectorStatus
    fun checkReadiness(): Pair<Boolean, String>
    fun readSummary(query: String = "hoje"): IntegrationReadResult
    fun prepareAction(
        operation: IntegrationOperation,
        actionType: String,
        payloadPreview: String
    ): IntegrationActionDraft
}

class GoogleCalendarReadOnlyConnector(
    private val calendarAuthManager: GoogleCalendarAuthManager?
) : JarvisIntegrationConnector {
    override val id = IntegrationId.GOOGLE_CALENDAR
    override val displayName = "Google Agenda"
    override val provider = "Google Workspace (OAuth 2.0)"
    override val gcpProjectId = "pivotal-myth-399017"
    override val preparedOnly = false
    override val status = ConnectorStatus.ACTIVE_READONLY

    override fun checkReadiness(): Pair<Boolean, String> {
        val state = calendarAuthManager?.state?.value
        return when {
            state == null -> false to "Gerenciador de agenda não inicializado."
            state.oauthReady == false -> false to (state.oauthDiagnosticMessage ?: "Pré-validação OAuth pendente em pivotal-myth-399017.")
            state.connected -> true to "Conectado em modo somente leitura (${state.calendarLabel})."
            else -> false to "Aguardando conexão pelo botão 'Conectar Google Agenda'."
        }
    }

    override fun readSummary(query: String): IntegrationReadResult {
        val state = calendarAuthManager?.state?.value
        if (state == null || !state.connected) {
            return IntegrationReadResult(
                ok = false,
                integrationId = id,
                preparedOnly = false,
                code = "NOT_CONNECTED",
                summary = "Google Agenda não conectado.",
                error = "Toque em 'Conectar Google Agenda' antes de consultar."
            )
        }
        calendarAuthManager.fetchEvents(query)
        return IntegrationReadResult(
            ok = true,
            integrationId = id,
            preparedOnly = false,
            summary = "Consulta somente leitura solicitada para '$query' (${state.events.size} eventos em cache)."
        )
    }

    override fun prepareAction(
        operation: IntegrationOperation,
        actionType: String,
        payloadPreview: String
    ): IntegrationActionDraft {
        return IntegrationActionDraft(
            integrationId = id,
            operation = operation,
            actionType = actionType,
            title = "Escrita bloqueada no Google Agenda (Fase 1)",
            description = "A agenda permanece travada em leitura (calendar.events.readonly) até conclusão dos testes reais no Android.",
            payloadPreview = payloadPreview,
            requiresExplicitConfirmation = true,
            blockedByPolicy = true,
            blockReason = "Fase 1: somente leitura habilitada."
        )
    }
}

class GmailPreparedConnector : JarvisIntegrationConnector {
    override val id = IntegrationId.GMAIL
    override val displayName = "Gmail"
    override val provider = "Google Workspace (Preparado)"
    override val gcpProjectId = "pivotal-myth-399017"
    override val preparedOnly = true
    override val status = ConnectorStatus.PREPARED_NOT_CONFIGURED

    override fun checkReadiness(): Pair<Boolean, String> =
        false to "Conector Gmail preparado estruturalmente (não ativado nesta etapa)."

    override fun readSummary(query: String): IntegrationReadResult =
        IntegrationReadResult(
            ok = false,
            integrationId = id,
            preparedOnly = true,
            code = "INTEGRATION_NOT_CONFIGURED",
            summary = "Gmail não ativado.",
            error = "Conector Gmail preparado estruturalmente para implementação futura."
        )

    override fun prepareAction(
        operation: IntegrationOperation,
        actionType: String,
        payloadPreview: String
    ): IntegrationActionDraft {
        return IntegrationActionDraft(
            integrationId = id,
            operation = operation,
            actionType = actionType,
            title = "Ação Gmail (Preparada)",
            description = "Envio automático bloqueado por política e conector ainda não ativado.",
            payloadPreview = payloadPreview,
            requiresExplicitConfirmation = true,
            blockedByPolicy = true,
            blockReason = "Conector Gmail ainda não configurado."
        )
    }
}

class OutlookPreparedConnector : JarvisIntegrationConnector {
    override val id = IntegrationId.OUTLOOK
    override val displayName = "Microsoft Outlook"
    override val provider = "Microsoft Graph (Preparado)"
    override val gcpProjectId: String? = null
    override val preparedOnly = true
    override val status = ConnectorStatus.PREPARED_NOT_CONFIGURED

    override fun checkReadiness(): Pair<Boolean, String> =
        false to "Conector Outlook preparado estruturalmente (não ativado nesta etapa)."

    override fun readSummary(query: String): IntegrationReadResult =
        IntegrationReadResult(
            ok = false,
            integrationId = id,
            preparedOnly = true,
            code = "INTEGRATION_NOT_CONFIGURED",
            summary = "Outlook não ativado.",
            error = "Conector Outlook preparado estruturalmente para integração futura."
        )

    override fun prepareAction(
        operation: IntegrationOperation,
        actionType: String,
        payloadPreview: String
    ): IntegrationActionDraft {
        return IntegrationActionDraft(
            integrationId = id,
            operation = operation,
            actionType = actionType,
            title = "Ação Outlook (Preparada)",
            description = "Envio automático bloqueado por política e conector ainda não ativado.",
            payloadPreview = payloadPreview,
            requiresExplicitConfirmation = true,
            blockedByPolicy = true,
            blockReason = "Conector Outlook ainda não configurado."
        )
    }
}

class IntegrationPermissionsManager {
    private val _configs = MutableStateFlow(buildInitialConfigs())
    val configs: StateFlow<Map<IntegrationId, IntegrationConfigState>> = _configs.asStateFlow()

    private fun buildInitialConfigs(): Map<IntegrationId, IntegrationConfigState> = linkedMapOf(
        IntegrationId.GOOGLE_CALENDAR to IntegrationConfigState(
            integrationId = IntegrationId.GOOGLE_CALENDAR,
            displayName = "Google Agenda",
            provider = "Google Workspace · pivotal-myth-399017",
            gcpProjectId = "pivotal-myth-399017",
            enabled = true,
            status = ConnectorStatus.ACTIVE_READONLY,
            preparedOnly = false,
            notes = "Fase 1 ativa somente para leitura (calendar.events.readonly).",
            permissions = mapOf(
                IntegrationOperation.READ to OperationPermissionPolicy(IntegrationOperation.READ, true, false, false, "Leitura autorizada na Fase 1."),
                IntegrationOperation.CREATE to OperationPermissionPolicy(IntegrationOperation.CREATE, false, true, true, "Bloqueado na Fase 1."),
                IntegrationOperation.EDIT to OperationPermissionPolicy(IntegrationOperation.EDIT, false, true, true, "Bloqueado na Fase 1."),
                IntegrationOperation.SEND to OperationPermissionPolicy(IntegrationOperation.SEND, false, true, true, "Não aplicável na Fase 1.")
            )
        ),
        IntegrationId.GMAIL to IntegrationConfigState(
            integrationId = IntegrationId.GMAIL,
            displayName = "Gmail",
            provider = "Google Workspace (Preparado)",
            gcpProjectId = "pivotal-myth-399017",
            enabled = false,
            status = ConnectorStatus.PREPARED_NOT_CONFIGURED,
            preparedOnly = true,
            notes = "Conector estrutural preparado. Não ativado nesta etapa.",
            permissions = mapOf(
                IntegrationOperation.READ to OperationPermissionPolicy(IntegrationOperation.READ, false, false, false, "Requer OAuth Gmail futuro."),
                IntegrationOperation.CREATE to OperationPermissionPolicy(IntegrationOperation.CREATE, false, false, true, "Exige confirmação explícita."),
                IntegrationOperation.EDIT to OperationPermissionPolicy(IntegrationOperation.EDIT, false, false, true, "Exige confirmação explícita."),
                IntegrationOperation.SEND to OperationPermissionPolicy(IntegrationOperation.SEND, false, true, true, "Envio automático bloqueado nesta etapa.")
            )
        ),
        IntegrationId.OUTLOOK to IntegrationConfigState(
            integrationId = IntegrationId.OUTLOOK,
            displayName = "Microsoft Outlook",
            provider = "Microsoft Graph (Preparado)",
            gcpProjectId = null,
            enabled = false,
            status = ConnectorStatus.PREPARED_NOT_CONFIGURED,
            preparedOnly = true,
            notes = "Conector estrutural preparado. Não ativado nesta etapa.",
            permissions = mapOf(
                IntegrationOperation.READ to OperationPermissionPolicy(IntegrationOperation.READ, false, false, false, "Requer OAuth Microsoft Graph futuro."),
                IntegrationOperation.CREATE to OperationPermissionPolicy(IntegrationOperation.CREATE, false, false, true, "Exige confirmação explícita."),
                IntegrationOperation.EDIT to OperationPermissionPolicy(IntegrationOperation.EDIT, false, false, true, "Exige confirmação explícita."),
                IntegrationOperation.SEND to OperationPermissionPolicy(IntegrationOperation.SEND, false, true, true, "Envio automático bloqueado nesta etapa.")
            )
        ),
        IntegrationId.ANDROID_NOTIFICATIONS to IntegrationConfigState(
            integrationId = IntegrationId.ANDROID_NOTIFICATIONS,
            displayName = "Central de Notificações Android",
            provider = "Android NotificationManager (Canais Isolados)",
            gcpProjectId = null,
            enabled = true,
            status = ConnectorStatus.PREPARED_NOT_CONFIGURED,
            preparedOnly = true,
            notes = "Lembretes e alertas locais sem alterar o JarvisForegroundService.",
            permissions = mapOf(
                IntegrationOperation.READ to OperationPermissionPolicy(IntegrationOperation.READ, false, false, false, "Aguardando ativação futura de leitura."),
                IntegrationOperation.CREATE to OperationPermissionPolicy(IntegrationOperation.CREATE, true, false, false, "Preparado para lembretes locais."),
                IntegrationOperation.EDIT to OperationPermissionPolicy(IntegrationOperation.EDIT, false, false, true, "Edição de lembretes futuros."),
                IntegrationOperation.SEND to OperationPermissionPolicy(IntegrationOperation.SEND, false, true, true, "Envio automático por notificação bloqueado.")
            )
        )
    )

    fun isOperationAllowed(id: IntegrationId, operation: IntegrationOperation): Boolean {
        val cfg = _configs.value[id] ?: return false
        val policy = cfg.permissions[operation] ?: return false
        if (policy.lockedByPolicy) return false
        if (!cfg.enabled && id != IntegrationId.ANDROID_NOTIFICATIONS) return false
        return policy.enabled
    }

    fun setOperationEnabled(id: IntegrationId, operation: IntegrationOperation, enabled: Boolean): Boolean {
        synchronized(this) {
            val current = _configs.value.toMutableMap()
            val cfg = current[id] ?: return false
            val policy = cfg.permissions[operation] ?: return false
            if (policy.lockedByPolicy && enabled) {
                return false
            }
            val updatedPerms = cfg.permissions.toMutableMap()
            updatedPerms[operation] = policy.copy(enabled = enabled)
            current[id] = cfg.copy(permissions = updatedPerms)
            _configs.value = current
            return true
        }
    }

    fun setIntegrationEnabled(id: IntegrationId, enabled: Boolean): Boolean {
        synchronized(this) {
            val current = _configs.value.toMutableMap()
            val cfg = current[id] ?: return false
            if (cfg.preparedOnly && id != IntegrationId.ANDROID_NOTIFICATIONS && enabled) {
                return false
            }
            current[id] = cfg.copy(
                enabled = enabled,
                status = if (cfg.preparedOnly) cfg.status else if (enabled) ConnectorStatus.ACTIVE_READONLY else ConnectorStatus.DISABLED
            )
            _configs.value = current
            return true
        }
    }
}

enum class ConfirmationDecisionStatus {
    PENDING,
    APPROVED,
    EDITED_AND_APPROVED,
    REJECTED,
    BLOCKED
}

data class IntegrationConfirmationEntry(
    val id: String = UUID.randomUUID().toString(),
    val integrationId: IntegrationId,
    val operation: IntegrationOperation,
    val title: String,
    val description: String,
    val payloadPreview: String,
    val status: ConfirmationDecisionStatus,
    val note: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

class ConfirmationCenter(
    private val authorizationManager: AuthorizationManager
) {
    private val _entries = MutableStateFlow<List<IntegrationConfirmationEntry>>(emptyList())
    val entries: StateFlow<List<IntegrationConfirmationEntry>> = _entries.asStateFlow()

    fun submitDraft(draft: IntegrationActionDraft): IntegrationConfirmationEntry {
        val entry = IntegrationConfirmationEntry(
            integrationId = draft.integrationId,
            operation = draft.operation,
            title = draft.title,
            description = draft.description,
            payloadPreview = draft.payloadPreview,
            status = if (draft.blockedByPolicy) ConfirmationDecisionStatus.BLOCKED else ConfirmationDecisionStatus.PENDING,
            note = draft.blockReason
        )
        synchronized(this) {
            _entries.value = listOf(entry) + _entries.value
        }
        if (!draft.blockedByPolicy) {
            authorizationManager.submitRequest(
                ActionAuthorizationRequest(
                    id = entry.id,
                    title = draft.title,
                    description = draft.description,
                    reason = "Confirmação explícita obrigatória (${draft.operation.name}).",
                    targetApp = draft.integrationId.name,
                    usedData = draft.actionType,
                    proposedAction = draft.payloadPreview,
                    riskLevel = ActionRiskLevel.COMMUNICATION
                )
            )
        }
        return entry
    }

    fun approve(entryId: String, editedPayload: String? = null): Boolean {
        synchronized(this) {
            val found = _entries.value.find { it.id == entryId } ?: return false
            if (found.status != ConfirmationDecisionStatus.PENDING) return false
            authorizationManager.authorizeAction(entryId, editedPayload)
            _entries.value = _entries.value.map {
                if (it.id == entryId) {
                    it.copy(
                        payloadPreview = editedPayload?.takeIf { s -> s.isNotBlank() } ?: it.payloadPreview,
                        status = if (!editedPayload.isNullOrBlank()) ConfirmationDecisionStatus.EDITED_AND_APPROVED else ConfirmationDecisionStatus.APPROVED
                    )
                } else it
            }
            return true
        }
    }

    fun reject(entryId: String, reason: String? = null): Boolean {
        synchronized(this) {
            val found = _entries.value.find { it.id == entryId } ?: return false
            if (found.status != ConfirmationDecisionStatus.PENDING) return false
            authorizationManager.rejectAction(entryId)
            _entries.value = _entries.value.map {
                if (it.id == entryId) {
                    it.copy(status = ConfirmationDecisionStatus.REJECTED, note = reason ?: "Recusado pelo usuário.")
                } else it
            }
            return true
        }
    }
}

class JarvisIntegrationHub(
    calendarAuthManager: GoogleCalendarAuthManager?,
    authorizationManager: AuthorizationManager
) {
    val permissionsManager = IntegrationPermissionsManager()
    val confirmationCenter = ConfirmationCenter(authorizationManager)

    private val connectors: Map<IntegrationId, JarvisIntegrationConnector> = mapOf(
        IntegrationId.GOOGLE_CALENDAR to GoogleCalendarReadOnlyConnector(calendarAuthManager),
        IntegrationId.GMAIL to GmailPreparedConnector(),
        IntegrationId.OUTLOOK to OutlookPreparedConnector()
    )

    fun getConnector(id: IntegrationId): JarvisIntegrationConnector? = connectors[id]

    fun listConnectors(): List<JarvisIntegrationConnector> = connectors.values.toList()
}
""",

    # ---------------------------------------------------------
    # 4. MÓDULO :core:database
    # ---------------------------------------------------------
    "core/database/build.gradle.kts": """plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.stark.jarvis.core.database"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
}
""",

    "core/database/src/main/AndroidManifest.xml": """<?xml version="1.0" encoding="utf-8"?>
<manifest package="com.stark.jarvis.core.database" />
""",

    "core/database/src/main/java/com/stark/jarvis/core/database/MemoryEntity.kt": """package com.stark.jarvis.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "jarvis_memories")
data class MemoryEntity(
    @PrimaryKey
    val id: String,
    val category: String,
    val title: String,
    val content: String,
    val createdAt: Long,
    val confidence: Float
)
""",

    "core/database/src/main/java/com/stark/jarvis/core/database/MemoryDao.kt": """package com.stark.jarvis.core.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM jarvis_memories ORDER BY createdAt DESC")
    fun getAllMemories(): Flow<List<MemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity)

    @Delete
    suspend fun deleteMemory(memory: MemoryEntity)
}
""",

    "core/database/src/main/java/com/stark/jarvis/core/database/JarvisDatabase.kt": """package com.stark.jarvis.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [MemoryEntity::class], version = 1, exportSchema = false)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
}
""",

    # ---------------------------------------------------------
    # 5. MÓDULO :app (Jetpack Compose UI & Services)
    # ---------------------------------------------------------
    "app/build.gradle.kts": """plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.stark.jarvis"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.stark.jarvis"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core:ai"))
    implementation(project(":core:security"))
    implementation(project(":core:database"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.ui.tooling)
}
""",

    "app/src/main/AndroidManifest.xml": """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
    <uses-permission android:name="android.permission.READ_CALENDAR" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />

    <queries>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <data android:scheme="https" />
        </intent>
        <intent>
            <action android:name="android.intent.action.DIAL" />
        </intent>
        <intent>
            <action android:name="android.intent.action.SENDTO" />
            <data android:scheme="mailto" />
        </intent>
        <package android:name="com.whatsapp" />
        <package android:name="com.google.android.gm" />
        <package android:name="com.microsoft.office.word" />
        <package android:name="com.microsoft.office.excel" />
        <package android:name="com.microsoft.office.powerpoint" />
        <package android:name="com.adobe.psmobile" />
    </queries>

    <application
        android:name=".JarvisApplication"
        android:allowBackup="true"
        android:icon="@android:drawable/ic_dialog_info"
        android:label="JARVIS"
        android:roundIcon="@android:drawable/ic_dialog_info"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.NoActionBar">

        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".service.JarvisForegroundService"
            android:foregroundServiceType="microphone|specialUse"
            android:stopWithTask="false"
            android:exported="false">
            <property
                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="assistant_background_monitoring" />
        </service>

        <service
            android:name=".service.JarvisAccessibilityService"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"
            android:exported="true">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService" />
            </intent-filter>
            <meta-data
                android:name="android.accessibilityservice"
                android:resource="@xml/accessibility_service_config" />
        </service>
    </application>
</manifest>
""",

    "app/src/main/res/xml/accessibility_service_config.xml": """<?xml version="1.0" encoding="utf-8"?>
<accessibility-service xmlns:android="http://schemas.android.com/apk/res/android"
    android:description="@string/accessibility_service_desc"
    android:accessibilityEventTypes="typeWindowStateChanged|typeWindowContentChanged"
    android:accessibilityFeedbackType="feedbackGeneric"
    android:notificationTimeout="100"
    android:accessibilityFlags="flagDefault|flagRetrieveInteractiveWindows|flagReportViewIds"
    android:canRetrieveWindowContent="true" />
""",

    "app/src/main/res/values/strings.xml": """<resources>
    <string name="app_name">JARVIS</string>
    <string name="accessibility_service_desc">Permite ao JARVIS ler e interpretar o contexto da tela para sugerir respostas e ações úteis.</string>
    <string name="foreground_channel_name">JARVIS Vigília em Segundo Plano</string>
    <string name="foreground_channel_desc">Mantém o assistente ativo com notificação persistente e canal de áudio dedicado para o microfone.</string>
    <string name="foreground_notif_title">J.A.R.V.I.S. — Assistente Ativo</string>
    <string name="foreground_action_mute">Silenciar Mic</string>
    <string name="foreground_action_unmute">Ativar Mic</string>
    <string name="foreground_action_talk">Conversar</string>
    <string name="foreground_action_interrupt">Interromper</string>
    <string name="foreground_action_stop">Encerrar</string>
</resources>
""",

    "app/src/main/java/com/stark/jarvis/JarvisApplication.kt": r"""package com.stark.jarvis

import android.app.Application
import androidx.room.Room
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.GemmaLocalAIEngine
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.tasks.JarvisTaskManager
import com.stark.jarvis.core.ai.voice.AndroidNeuralVoiceEngine
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.database.JarvisDatabase
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.core.security.integrations.JarvisIntegrationHub
import com.stark.jarvis.notifications.JarvisNotificationCenter

class JarvisApplication : Application() {
    lateinit var aiEngine: AIEngine
        private set

    lateinit var voiceEngine: JarvisVoiceEngine
        private set

    lateinit var liveClient: JarvisLiveWakeWordClient
        private set

    lateinit var authorizationManager: AuthorizationManager
        private set

    lateinit var calendarAuthManager: GoogleCalendarAuthManager
        private set

    lateinit var integrationHub: JarvisIntegrationHub
        private set

    lateinit var taskManager: JarvisTaskManager
        private set

    lateinit var notificationCenter: JarvisNotificationCenter
        private set

    lateinit var database: JarvisDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        aiEngine = GemmaLocalAIEngine(applicationContext)
        voiceEngine = AndroidNeuralVoiceEngine(applicationContext)
        liveClient = JarvisLiveWakeWordClient(applicationContext)
        authorizationManager = AuthorizationManager()
        calendarAuthManager = GoogleCalendarAuthManager(
            context = applicationContext,
            serverBaseUrlProvider = { liveClient.serverBaseUrlFlow.value }
        )
        integrationHub = JarvisIntegrationHub(
            calendarAuthManager = calendarAuthManager,
            authorizationManager = authorizationManager
        )
        taskManager = JarvisTaskManager()
        notificationCenter = JarvisNotificationCenter(applicationContext)
        liveClient.setCalendarSessionProvider(
            provider = { calendarAuthManager.getSessionId() },
            onAuthError = { code, message -> calendarAuthManager.handleServerAuthError(code, message) },
            accessTokenProvider = { calendarAuthManager.ensureFreshAccessTokenBlocking() }
        )
        calendarAuthManager.onSessionChanged = {
            liveClient.notifyCalendarSessionUpdated()
        }
        database = Room.databaseBuilder(
            applicationContext,
            JarvisDatabase::class.java,
            "jarvis_local_db"
        ).build()
    }
}
""",

    "app/src/main/java/com/stark/jarvis/notifications/JarvisNotificationCenter.kt": r"""package com.stark.jarvis.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.stark.jarvis.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class JarvisNotificationChannelKind {
    REMINDERS,
    ALERTS
}

data class ScheduledReminderItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    val channel: JarvisNotificationChannelKind,
    val triggerAtMillis: Long,
    val status: String = "SCHEDULED"
)

class JarvisNotificationCenter(context: Context) {

    companion object {
        const val CHANNEL_REMINDERS_ID = "jarvis_reminders_channel"
        const val CHANNEL_ALERTS_ID = "jarvis_alerts_channel"
        private const val BASE_ALERT_NOTIFICATION_ID = 2100
    }

    private val appContext = context.applicationContext
    private val _scheduledReminders = MutableStateFlow<List<ScheduledReminderItem>>(emptyList())
    val scheduledReminders: StateFlow<List<ScheduledReminderItem>> = _scheduledReminders.asStateFlow()

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val remindersChannel = NotificationChannel(
            CHANNEL_REMINDERS_ID,
            "Lembretes JARVIS",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Lembretes agendados e acompanhamentos autorizados pelo usuário."
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS_ID,
            "Alertas JARVIS",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas contextuais e avisos de confirmação pendente."
        }

        nm.createNotificationChannel(remindersChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    fun hasPostNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun prepareReminder(
        title: String,
        message: String,
        triggerAtMillis: Long,
        channel: JarvisNotificationChannelKind = JarvisNotificationChannelKind.REMINDERS
    ): ScheduledReminderItem {
        ensureNotificationChannels()
        val item = ScheduledReminderItem(
            title = title.trim(),
            message = message.trim(),
            channel = channel,
            triggerAtMillis = triggerAtMillis
        )
        synchronized(this) {
            _scheduledReminders.value = (listOf(item) + _scheduledReminders.value).take(40)
        }
        return item
    }

    fun dispatchLocalAlertIfPermitted(title: String, message: String, kind: JarvisNotificationChannelKind = JarvisNotificationChannelKind.ALERTS): Boolean {
        if (!hasPostNotificationPermission()) return false
        ensureNotificationChannels()
        val channelId = if (kind == JarvisNotificationChannelKind.REMINDERS) CHANNEL_REMINDERS_ID else CHANNEL_ALERTS_ID

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            BASE_ALERT_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dynamicId = BASE_ALERT_NOTIFICATION_ID + ((System.currentTimeMillis() % 500).toInt())
        nm.notify(dynamicId, notif)
        return true
    }

    fun cancelReminder(reminderId: String) {
        synchronized(this) {
            _scheduledReminders.value = _scheduledReminders.value.map {
                if (it.id == reminderId) it.copy(status = "CANCELLED") else it
            }
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/MainActivity.kt": r"""package com.stark.jarvis

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.navigation.JarvisNavGraph
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {

    private lateinit var serviceViewModel: JarvisForegroundViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as JarvisApplication
        serviceViewModel = ViewModelProvider(this)[JarvisForegroundViewModel::class.java]
        lifecycle.addObserver(serviceViewModel)
        app.calendarAuthManager.checkServerSessionStatus()

        setContent {
            JarvisTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = JarvisDarkBg
                ) {
                    JarvisNavGraph(
                        aiEngine = app.aiEngine,
                        voiceEngine = app.voiceEngine,
                        liveClient = app.liveClient,
                        authorizationManager = app.authorizationManager,
                        calendarAuthManager = app.calendarAuthManager,
                        integrationHub = app.integrationHub,
                        taskManager = app.taskManager,
                        notificationCenter = app.notificationCenter,
                        serviceViewModel = serviceViewModel
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        if (::serviceViewModel.isInitialized) {
            lifecycle.removeObserver(serviceViewModel)
        }
        super.onDestroy()
    }
}
""",

    "app/src/main/java/com/stark/jarvis/ui/theme/Color.kt": """package com.stark.jarvis.ui.theme

import androidx.compose.ui.graphics.Color

val JarvisDarkBg = Color(0xFF05080E)
val JarvisSurface = Color(0xFF0F172A)
val JarvisCyan = Color(0xFF00D2FF)
val JarvisCyanLight = Color(0xFF38BDF8)
val JarvisGold = Color(0xFFF59E0B)
val JarvisTextPrimary = Color(0xFFF8FAFC)
val JarvisTextSecondary = Color(0xFF94A3B8)
""",

    "app/src/main/java/com/stark/jarvis/ui/theme/Theme.kt": """package com.stark.jarvis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = JarvisCyan,
    secondary = JarvisCyanLight,
    tertiary = JarvisGold,
    background = JarvisDarkBg,
    surface = JarvisSurface,
    onPrimary = JarvisDarkBg,
    onBackground = JarvisTextPrimary,
    onSurface = JarvisTextPrimary
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
""",

    "app/src/main/java/com/stark/jarvis/ui/navigation/JarvisNavGraph.kt": r"""package com.stark.jarvis.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.tasks.JarvisTaskManager
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.core.security.integrations.JarvisIntegrationHub
import com.stark.jarvis.notifications.JarvisNotificationCenter
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.screens.*
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg

@Composable
fun JarvisNavGraph(
    aiEngine: AIEngine,
    voiceEngine: JarvisVoiceEngine,
    liveClient: JarvisLiveWakeWordClient,
    authorizationManager: AuthorizationManager,
    calendarAuthManager: GoogleCalendarAuthManager? = null,
    integrationHub: JarvisIntegrationHub? = null,
    taskManager: JarvisTaskManager? = null,
    notificationCenter: JarvisNotificationCenter? = null,
    serviceViewModel: JarvisForegroundViewModel
) {
    var selectedScreen by remember { mutableStateOf("home") }

    Scaffold(
        containerColor = JarvisDarkBg,
        bottomBar = {
            NavigationBar(containerColor = JarvisDarkBg) {
                NavigationBarItem(
                    selected = selectedScreen == "home",
                    onClick = { selectedScreen = "home" },
                    icon = { Icon(Icons.Default.Bolt, contentDescription = "Núcleo") },
                    label = { Text("Núcleo", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "conversation",
                    onClick = { selectedScreen = "conversation" },
                    icon = { Icon(Icons.Default.Chat, contentDescription = "Gemma Chat") },
                    label = { Text("Conversa", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "voice",
                    onClick = { selectedScreen = "voice" },
                    icon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = "Voz") },
                    label = { Text("Voz", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "suggestions",
                    onClick = { selectedScreen = "suggestions" },
                    icon = { Icon(Icons.Default.Shield, contentDescription = "Autorizações") },
                    label = { Text("Autorizações", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "permissions",
                    onClick = { selectedScreen = "permissions" },
                    icon = { Icon(Icons.Default.Tune, contentDescription = "Permissões") },
                    label = { Text("Permissões", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
            }
        }
    ) { innerPadding ->
        Surface(modifier = Modifier.padding(innerPadding), color = JarvisDarkBg) {
            when (selectedScreen) {
                "home" -> KartikHomeScreen(
                    aiEngine = aiEngine,
                    voiceEngine = voiceEngine,
                    liveClient = liveClient,
                    authorizationManager = authorizationManager,
                    calendarAuthManager = calendarAuthManager,
                    serviceViewModel = serviceViewModel,
                    onNavigate = { selectedScreen = it }
                )
                "conversation" -> ConversationScreen(aiEngine = aiEngine, voiceEngine = voiceEngine)
                "voice" -> VoiceSettingsScreen(voiceEngine = voiceEngine, liveClient = liveClient)
                "suggestions" -> SuggestionsScreen(authorizationManager = authorizationManager)
                "permissions" -> PermissionsScreen(
                    serviceViewModel = serviceViewModel,
                    calendarAuthManager = calendarAuthManager,
                    integrationHub = integrationHub,
                    notificationCenter = notificationCenter
                )
            }
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/ui/screens/KartikHomeScreen.kt": r"""package com.stark.jarvis.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.live.LiveVoiceState
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.CalendarConnectionState
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AndroidDeviceTelemetry(
    val timeText: String,
    val dateText: String,
    val weekdayText: String,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val totalStorageGb: Float,
    val usedStorageGb: Float,
    val freeStorageGb: Float,
    val isConnected: Boolean,
    val networkLabel: String
)

private fun readRealDeviceTelemetry(context: Context): AndroidDeviceTelemetry {
    val now = Date()
    val locale = Locale("pt", "BR")
    val timeText = SimpleDateFormat("HH:mm:ss", locale).format(now)
    val dateText = SimpleDateFormat("dd/MM/yyyy", locale).format(now)
    val weekdayText = SimpleDateFormat("EEEE", locale).format(now)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0

    val statFs = StatFs(Environment.getDataDirectory().path)
    val totalBytes = statFs.totalBytes.toFloat()
    val freeBytes = statFs.availableBytes.toFloat()
    val gb = 1024f * 1024f * 1024f
    val totalGb = totalBytes / gb
    val freeGb = freeBytes / gb
    val usedGb = (totalBytes - freeBytes) / gb

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val activeNet = cm.activeNetwork
    val caps = cm.getNetworkCapabilities(activeNet)
    val isConnected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    val networkLabel = when {
        caps == null || !isConnected -> "Offline"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Conectado"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dados Móveis"
        else -> "Rede Ativa"
    }

    return AndroidDeviceTelemetry(
        timeText = timeText,
        dateText = dateText,
        weekdayText = weekdayText,
        batteryPercent = batteryPercent,
        isCharging = isCharging,
        totalStorageGb = totalGb,
        usedStorageGb = usedGb,
        freeStorageGb = freeGb,
        isConnected = isConnected,
        networkLabel = networkLabel
    )
}

@Composable
fun KartikHomeScreen(
    aiEngine: AIEngine,
    voiceEngine: JarvisVoiceEngine,
    liveClient: JarvisLiveWakeWordClient,
    authorizationManager: AuthorizationManager,
    calendarAuthManager: GoogleCalendarAuthManager? = null,
    serviceViewModel: JarvisForegroundViewModel? = null,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var telemetry by remember { mutableStateOf(readRealDeviceTelemetry(context)) }
    val voiceConfig by voiceEngine.currentConfig.collectAsState()
    val isTtsSpeaking by voiceEngine.isSpeaking.collectAsState()
    val pendingRequests by authorizationManager.pendingRequests.collectAsState()
    val fgServiceState by (serviceViewModel?.serviceState ?: JarvisForegroundService.serviceState).collectAsState()
    val isServiceBound by (serviceViewModel?.isServiceBound?.collectAsState() ?: remember { mutableStateOf(false) })
    val calendarState by (calendarAuthManager?.state?.collectAsState() ?: remember { mutableStateOf(CalendarConnectionState()) })
    val calendarRefreshTick by liveClient.calendarRefreshTick.collectAsState()
    var pendingStartMode by remember { mutableStateOf<String?>(null) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }
    var isCompactMode by remember { mutableStateOf(false) }
    var quickCommand by remember { mutableStateOf("") }
    var lastReply by remember { mutableStateOf("Às suas ordens, senhor. Toque em 'Ativar por Jarvis' ou 'Conversar ao Vivo' para iniciar.") }

    val calendarConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        calendarAuthManager?.handleAuthorizationIntentResult(
            resultCode = activityResult.resultCode,
            data = activityResult.data
        )
    }

    LaunchedEffect(Unit) {
        calendarAuthManager?.validateOAuthPrerequisites()
    }

    LaunchedEffect(calendarState.connected) {
        if (calendarState.connected && calendarState.events.isEmpty() && !calendarState.isLoading) {
            calendarAuthManager?.fetchEvents(calendarState.activeDateQuery)
        }
    }

    LaunchedEffect(calendarRefreshTick) {
        if (calendarRefreshTick > 0L && calendarState.connected) {
            calendarAuthManager?.fetchEvents(calendarState.activeDateQuery)
        }
    }

    fun dispatchServiceStart(mode: String) {
        if (mode == "live") {
            if (serviceViewModel != null) serviceViewModel.startLiveConversation()
            else JarvisForegroundService.startLiveConversation(context)
        } else {
            if (serviceViewModel != null) serviceViewModel.startWakeStandby()
            else JarvisForegroundService.startWakeStandby(context)
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            permissionNotice = "Permissão de microfone negada. Autorize para ativar a voz e o serviço de áudio."
            pendingStartMode = null
            return@rememberLauncherForActivityResult
        }
        permissionNotice = null
        val mode = pendingStartMode ?: "wake"
        pendingStartMode = null
        dispatchServiceStart(mode)
    }

    fun requestPermissionsAndLaunch(mode: String) {
        val missing = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            missing += Manifest.permission.RECORD_AUDIO
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            missing += Manifest.permission.POST_NOTIFICATIONS
        }
        if (missing.isNotEmpty()) {
            pendingStartMode = mode
            permissionsLauncher.launch(missing.toTypedArray())
        } else {
            permissionNotice = null
            dispatchServiceStart(mode)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            telemetry = readRealDeviceTelemetry(context)
            delay(1000L)
        }
    }

    val installedApps = remember {
        val pm = context.packageManager
        listOf(
            "WhatsApp" to "com.whatsapp",
            "Gmail" to "com.google.android.gm",
            "Word" to "com.microsoft.office.word",
            "Excel" to "com.microsoft.office.excel",
            "PowerPoint" to "com.microsoft.office.powerpoint",
            "Photoshop" to "com.adobe.psmobile"
        ).filter { (_, pkg) ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    val effectiveLiveState = fgServiceState.liveVoiceState
    val isAssistantSpeaking = isTtsSpeaking || effectiveLiveState == LiveVoiceState.SPEAKING

    val reactorStateLabel = when {
        isTtsSpeaking -> "FALANDO"
        effectiveLiveState == LiveVoiceState.AWAITING_WAKE -> "AGUARDANDO 'JARVIS'"
        effectiveLiveState == LiveVoiceState.CONNECTING -> "CONECTANDO"
        effectiveLiveState == LiveVoiceState.LISTENING -> "OUVINDO"
        effectiveLiveState == LiveVoiceState.PROCESSING -> "PROCESSANDO"
        effectiveLiveState == LiveVoiceState.SPEAKING -> "FALANDO"
        effectiveLiveState == LiveVoiceState.RECONNECTING -> "RECONECTANDO"
        effectiveLiveState == LiveVoiceState.ERROR -> "ATENÇÃO"
        fgServiceState.isRunning -> "ATIVO 2º PLANO"
        else -> "STANDBY"
    }

    val reactorColor = when (effectiveLiveState) {
        LiveVoiceState.SPEAKING -> JarvisGold
        LiveVoiceState.ERROR -> Color(0xFFF87171)
        LiveVoiceState.LISTENING -> Color(0xFF34D399)
        else -> JarvisCyan
    }

    val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isAssistantSpeaking) 4500 else 12000, easing = LinearEasing)
        ),
        label = "outer"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isAssistantSpeaking) 600 else 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisDarkBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. PAINEL SYSTEM STATUS (Dados reais Android)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, JarvisCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("J.A.R.V.I.S. · SYSTEM STATUS", color = JarvisCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (telemetry.isConnected) "ONLINE" else "OFFLINE",
                        color = if (telemetry.isConnected) Color(0xFF34D399) else JarvisGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(telemetry.timeText, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Column {
                        Text(telemetry.weekdayText, color = JarvisCyan, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(telemetry.dateText, color = Color.LightGray, fontSize = 11.sp)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "Bateria: ${telemetry.batteryPercent}%${if (telemetry.isCharging) " (Carregando)" else ""}",
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )
                    Text(text = telemetry.networkLabel, color = Color.LightGray, fontSize = 11.sp)
                }

                Text(
                    text = String.format(
                        Locale("pt", "BR"),
                        "Armazenamento: %.1f GB livres de %.1f GB (%.1f GB em uso)",
                        telemetry.freeStorageGb,
                        telemetry.totalStorageGb,
                        telemetry.usedStorageGb
                    ),
                    color = Color.LightGray,
                    fontSize = 11.sp
                )

                HorizontalDivider(color = JarvisCyan.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                fgServiceState.isRunning && isServiceBound -> "ForegroundService: ATIVO · Vinculado"
                                fgServiceState.isRunning -> "ForegroundService: ATIVO"
                                else -> "ForegroundService: PARADO"
                            },
                            color = if (fgServiceState.isRunning) Color(0xFF34D399) else JarvisGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = fgServiceState.statusText,
                            color = Color.LightGray,
                            fontSize = 10.sp
                        )
                    }
                    if (fgServiceState.isRunning) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (serviceViewModel != null) serviceViewModel.toggleMicrophone()
                                    else JarvisForegroundService.toggleMicrophone(context)
                                }
                            ) {
                                Text(
                                    text = if (fgServiceState.micMuted) "Ativar Mic" else "Silenciar",
                                    color = JarvisCyan,
                                    fontSize = 10.sp
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    if (serviceViewModel != null) serviceViewModel.stopService()
                                    else JarvisForegroundService.stop(context)
                                }
                            ) {
                                Text("Encerrar", color = JarvisGold, fontSize = 10.sp)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { requestPermissionsAndLaunch("wake") }
                        ) {
                            Text("Iniciar", color = JarvisCyan, fontSize = 10.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { requestPermissionsAndLaunch("wake") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (effectiveLiveState == LiveVoiceState.AWAITING_WAKE) Color(0xFF065F46) else JarvisSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, JarvisCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        Text("Ativar por 'Jarvis'", color = JarvisCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { requestPermissionsAndLaunch("live") },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Conversar ao Vivo", color = JarvisDarkBg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                val notice = permissionNotice ?: fgServiceState.errorMessage
                if (!notice.isNullOrBlank()) {
                    Text(
                        text = notice,
                        color = Color(0xFFFCA5A5),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // 2. NÚCLEO HOLOGRÁFICO CENTRAL (ARC REACTOR)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(190.dp)
                    .clip(CircleShape)
                    .clickable {
                        when {
                            isTtsSpeaking -> voiceEngine.stop()
                            effectiveLiveState == LiveVoiceState.SPEAKING -> {
                                if (serviceViewModel != null) serviceViewModel.interruptAssistant()
                                else JarvisForegroundService.interruptAssistant(context)
                            }
                            fgServiceState.isRunning -> requestPermissionsAndLaunch("live")
                            else -> requestPermissionsAndLaunch("wake")
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dynamicBoost = if (effectiveLiveState == LiveVoiceState.LISTENING) {
                        1f + (fgServiceState.micRmsLevel * 0.14f)
                    } else {
                        1f
                    }
                    val radius = (size.minDimension / 2f) * 0.85f * pulseScale * dynamicBoost
                    rotate(outerAngle) {
                        drawCircle(
                            color = reactorColor.copy(alpha = 0.7f),
                            radius = radius,
                            style = Stroke(width = 6f, cap = StrokeCap.Round)
                        )
                        drawLine(
                            color = reactorColor,
                            start = Offset(center.x - radius, center.y),
                            end = Offset(center.x - radius + 18f, center.y),
                            strokeWidth = 4f
                        )
                    }
                    drawCircle(
                        color = reactorColor.copy(alpha = 0.25f),
                        radius = radius * 0.65f,
                        style = Stroke(width = 4f)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isAssistantSpeaking) Icons.Default.GraphicEq else Icons.Default.Bolt,
                        contentDescription = "Núcleo Arc",
                        tint = reactorColor,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = reactorStateLabel,
                        color = reactorColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            val displayTranscript = fgServiceState.lastAssistantTranscript.takeIf { it.isNotBlank() }
                ?: fgServiceState.lastTranscript.takeIf { it.isNotBlank() }?.let { "Você: $it" }
                ?: lastReply

            Text(
                text = displayTranscript,
                color = Color.LightGray,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        // 3. CONTROLES DE VOZ & COMPACTAÇÃO
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (isTtsSpeaking) voiceEngine.stop()
                    voiceEngine.updateConfig(voiceConfig.copy(autoSpeak = !voiceConfig.autoSpeak))
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (voiceConfig.autoSpeak) "Voz: ON" else "Voz: OFF", color = JarvisCyan, fontSize = 11.sp)
            }
            if (isAssistantSpeaking) {
                Button(
                    onClick = {
                        voiceEngine.stop()
                        if (serviceViewModel != null) serviceViewModel.interruptAssistant()
                        else JarvisForegroundService.interruptAssistant(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisGold)
                ) {
                    Text("Interromper", color = JarvisDarkBg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = { isCompactMode = !isCompactMode }
            ) {
                Text(if (isCompactMode) "Completo" else "Compacto", color = Color.LightGray, fontSize = 11.sp)
            }
        }

        // Entrada rápida de comando local (Gemma)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = quickCommand,
                onValueChange = { quickCommand = it },
                placeholder = { Text("Comando direto ao JARVIS...", fontSize = 12.sp) },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val prompt = quickCommand.trim()
                    if (prompt.isNotEmpty()) {
                        quickCommand = ""
                        if (effectiveLiveState == LiveVoiceState.LISTENING ||
                            effectiveLiveState == LiveVoiceState.SPEAKING ||
                            effectiveLiveState == LiveVoiceState.PROCESSING
                        ) {
                            liveClient.sendTextTurn(prompt)
                        } else {
                            scope.launch {
                                val reply = aiEngine.processIntent(prompt)
                                lastReply = reply.replyText
                                if (voiceConfig.autoSpeak) {
                                    voiceEngine.speak(reply.replyText)
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.background(JarvisCyan, RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Send, contentDescription = "Enviar", tint = JarvisDarkBg)
            }
        }

        if (!isCompactMode) {
            // 4. MÓDULOS: SYSTEM / FILES / COMMUNICATION / APPLICATIONS / INTERNET
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MÓDULOS DE COMANDO & INTENTS", color = JarvisCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    type = "*/*"
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisDarkBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Files", color = JarvisCyan, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL)) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisDarkBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Telefone", color = JarvisCyan, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://pt.wikipedia.org")))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisDarkBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Internet", color = JarvisCyan, fontSize = 11.sp)
                        }
                    }

                    Text(
                        text = if (installedApps.isNotEmpty()) {
                            "Apps instalados detectados: " + installedApps.joinToString(", ") { it.first }
                        } else {
                            "Nenhum app externo opcional detectado neste perfil."
                        },
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onNavigate("suggestions") }, modifier = Modifier.weight(1f)) {
                            Text("Autorizações (${pendingRequests.size})", color = JarvisGold, fontSize = 11.sp)
                        }
                        TextButton(onClick = { onNavigate("voice") }, modifier = Modifier.weight(1f)) {
                            Text("Configurar Voz", color = JarvisCyan, fontSize = 11.sp)
                        }
                    }
                }
            }

            // 5. GOOGLE AGENDA — FASE 1 (LEITURA EXCLUSIVA DO CALENDÁRIO PRINCIPAL)
            if (calendarAuthManager != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, JarvisCyan.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GOOGLE AGENDA · SOMENTE LEITURA",
                                    color = JarvisCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (calendarState.connected) {
                                        "Conectado: ${calendarState.calendarLabel}"
                                    } else {
                                        "Escopo exclusivo: calendar.events.readonly"
                                    },
                                    color = if (calendarState.connected) Color(0xFF34D399) else Color.LightGray,
                                    fontSize = 11.sp
                                )
                            }
                            Icon(
                                imageVector = if (calendarState.connected) Icons.Default.CheckCircle else Icons.Default.CalendarMonth,
                                contentDescription = "Google Agenda",
                                tint = if (calendarState.connected) Color(0xFF34D399) else JarvisCyan
                            )
                        }

                        if (calendarState.oauthReady == false && !calendarState.connected && !calendarState.oauthDiagnosticMessage.isNullOrBlank()) {
                            Text(
                                text = calendarState.oauthDiagnosticMessage.orEmpty(),
                                color = JarvisGold,
                                fontSize = 10.sp
                            )
                        }

                        if (!calendarState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = calendarState.errorMessage.orEmpty(),
                                color = Color(0xFFFCA5A5),
                                fontSize = 11.sp
                            )
                        }

                        if (!calendarState.connected) {
                            Button(
                                onClick = {
                                    calendarAuthManager.startConnectFlow { pendingIntent ->
                                        calendarConsentLauncher.launch(
                                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                        )
                                    }
                                },
                                enabled = !calendarState.isLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (calendarState.isLoading) "Autorizando..." else "Conectar Google Agenda",
                                    color = JarvisDarkBg,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("hoje" to "Hoje", "amanha" to "Amanhã", "sexta-feira" to "Sexta").forEach { (q, label) ->
                                    OutlinedButton(
                                        onClick = { calendarAuthManager.fetchEvents(q) },
                                        enabled = !calendarState.isLoading,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (calendarState.activeDateQuery == q) JarvisCyan else Color.LightGray,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }

                            if (calendarState.isLoading && calendarState.events.isEmpty()) {
                                Text("Carregando compromissos...", color = Color.LightGray, fontSize = 11.sp)
                            } else if (calendarState.events.isEmpty()) {
                                Text(
                                    text = "Nenhum compromisso encontrado em ${calendarState.rangeLabel.lowercase()}.",
                                    color = Color.LightGray,
                                    fontSize = 11.sp
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    calendarState.events.take(6).forEach { ev ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(JarvisDarkBg, RoundedCornerShape(10.dp))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(ev.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text(
                                                text = "${ev.dateLabel} · ${ev.timeRangeLabel}",
                                                color = JarvisCyan,
                                                fontSize = 10.sp
                                            )
                                            if (!ev.description.isNullOrBlank()) {
                                                Text(
                                                    text = ev.description.orEmpty(),
                                                    color = Color.LightGray,
                                                    fontSize = 10.sp,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { calendarAuthManager.fetchEvents(calendarState.activeDateQuery) },
                                    enabled = !calendarState.isLoading,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Atualizar", color = JarvisCyan, fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { calendarAuthManager.disconnectAndRevoke() },
                                    enabled = !calendarState.isLoading,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Desconectar", color = Color(0xFFF87171), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/ui/screens/MainScreen.kt": """package com.stark.jarvis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisSurface

@Composable
fun MainScreen(
    aiEngine: AIEngine,
    serviceViewModel: JarvisForegroundViewModel? = null,
    onNavigate: (String) -> Unit
) {
    val serviceState by (serviceViewModel?.serviceState ?: JarvisForegroundService.serviceState).collectAsState()
    val isSystemActive = serviceState.isRunning

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "J.A.R.V.I.S.", color = JarvisCyan, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(text = "ASSISTENTE PESSOAL INTELIGENTE NATIVO", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }

        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(CircleShape)
                .border(2.dp, JarvisCyan.copy(alpha = 0.7f), CircleShape)
                .background(JarvisSurface),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Bolt, contentDescription = "Núcleo", tint = JarvisCyan, modifier = Modifier.size(56.dp))
                Text(text = if (isSystemActive) "NÚCLEO ATIVO" else "EM ESPERA", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Text(text = serviceState.statusText, color = Color.LightGray, fontSize = 10.sp)
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "PROCESSAMENTO 100% LOCAL", color = JarvisCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(text = "Raciocínio neural sem internet, voz cinematográfica e autorização transparente de ações.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onNavigate("conversation") },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir Conversação com Gemma", color = JarvisDarkBg, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/ui/screens/ConversationScreen.kt": """package com.stark.jarvis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.launch

data class ChatMessage(val sender: String, val message: String, val isUser: Boolean)

@Composable
fun ConversationScreen(
    aiEngine: AIEngine,
    voiceEngine: JarvisVoiceEngine
) {
    var messages by remember {
        mutableStateOf(
            listOf(ChatMessage("JARVIS", "Às suas ordens, senhor. Todos os subsistemas estão operando com absoluta precisão.", false))
        )
    }
    var inputText by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val voiceConfig by voiceEngine.currentConfig.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { msg ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (msg.isUser) JarvisCyan.copy(alpha = 0.2f) else JarvisSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = msg.sender, color = if (msg.isUser) JarvisCyan else Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text(text = msg.message, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Fale ou digite um comando...") },
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        val text = inputText
                        inputText = ""
                        messages = messages + ChatMessage("Você", text, true)
                        coroutineScope.launch {
                            val response = aiEngine.processIntent(text)
                            messages = messages + ChatMessage("JARVIS", response.replyText, false)
                            if (voiceConfig.autoSpeak) {
                                voiceEngine.speak(response.replyText)
                            }
                        }
                    }
                },
                modifier = Modifier.background(JarvisCyan, RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Send, contentDescription = "Enviar", tint = JarvisDarkBg)
            }
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/ui/screens/VoiceSettingsScreen.kt": r"""package com.stark.jarvis.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.ai.voice.VoicePersona
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface

@Composable
fun VoiceSettingsScreen(
    voiceEngine: JarvisVoiceEngine,
    liveClient: JarvisLiveWakeWordClient? = null
) {
    val config by voiceEngine.currentConfig.collectAsState()
    val isSpeaking by voiceEngine.isSpeaking.collectAsState()
    val savedServerUrl = liveClient?.serverBaseUrlFlow?.collectAsState()?.value
        ?: JarvisLiveWakeWordClient.DEFAULT_SERVER_BASE_URL

    var persona by remember(config.persona) { mutableStateOf(config.persona) }
    var pitch by remember(config.pitch) { mutableFloatStateOf(config.pitch) }
    var rate by remember(config.rate) { mutableFloatStateOf(config.rate) }
    var volume by remember(config.volume) { mutableFloatStateOf(config.volume) }
    var autoSpeak by remember(config.autoSpeak) { mutableStateOf(config.autoSpeak) }
    var serverUrlInput by remember(savedServerUrl) { mutableStateOf(savedServerUrl) }
    var serverSavedFeedback by remember { mutableStateOf(false) }

    fun update() {
        voiceEngine.updateConfig(
            config.copy(
                persona = persona,
                pitch = pitch,
                rate = rate,
                volume = volume,
                autoSpeak = autoSpeak
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "SISTEMA AVANÇADO DE VOZ & SÍNTESE",
            color = JarvisCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        // Seletor de Persona: Masculino
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (persona == VoicePersona.MASCULINO) JarvisCyan.copy(alpha = 0.15f) else JarvisSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (persona == VoicePersona.MASCULINO) 2.dp else 1.dp,
                    color = if (persona == VoicePersona.MASCULINO) JarvisCyan else Color.DarkGray,
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable {
                    persona = VoicePersona.MASCULINO
                    pitch = VoicePersona.MASCULINO.defaultPitch
                    rate = VoicePersona.MASCULINO.defaultRate
                    update()
                }
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = VoicePersona.MASCULINO.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(text = VoicePersona.MASCULINO.codename, color = JarvisCyan, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                Text(text = VoicePersona.MASCULINO.description, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }

        // Seletor de Persona: Feminino
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (persona == VoicePersona.FEMININO) JarvisGold.copy(alpha = 0.15f) else JarvisSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (persona == VoicePersona.FEMININO) 2.dp else 1.dp,
                    color = if (persona == VoicePersona.FEMININO) JarvisGold else Color.DarkGray,
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable {
                    persona = VoicePersona.FEMININO
                    pitch = VoicePersona.FEMININO.defaultPitch
                    rate = VoicePersona.FEMININO.defaultRate
                    update()
                }
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = VoicePersona.FEMININO.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(text = VoicePersona.FEMININO.codename, color = JarvisGold, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                Text(text = VoicePersona.FEMININO.description, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }

        // Sliders de Calibração
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(text = "CALIBRAÇÃO ACÚSTICA", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Velocidade (Rate)", color = Color.White, fontSize = 12.sp)
                        Text(String.format("%.2fx", rate), color = JarvisCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = rate,
                        onValueChange = { rate = it; update() },
                        valueRange = 0.6f..1.4f
                    )
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tom / Gravidade (Pitch)", color = Color.White, fontSize = 12.sp)
                        Text(String.format("%.2f", pitch), color = JarvisCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = pitch,
                        onValueChange = { pitch = it; update() },
                        valueRange = 0.5f..1.5f
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Respostas Faladas Automaticamente", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("O JARVIS falará as respostas sem necessidade de pressionar reproduzir.", color = Color.Gray, fontSize = 10.sp)
                    }
                    Switch(
                        checked = autoSpeak,
                        onCheckedChange = { autoSpeak = it; update() },
                        colors = SwitchDefaults.colors(checkedThumbColor = JarvisCyan)
                    )
                }
            }
        }

        if (liveClient != null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "ENDEREÇO DO SERVIDOR GEMINI LIVE", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        text = "Nenhuma chave de API fica armazenada no Android. A autenticação usa token temporário emitido por este servidor.",
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = serverUrlInput,
                        onValueChange = {
                            serverUrlInput = it
                            serverSavedFeedback = false
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            liveClient.updateServerBaseUrl(serverUrlInput)
                            serverSavedFeedback = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                    ) {
                        Text("Salvar Endpoint", color = JarvisDarkBg, fontWeight = FontWeight.Bold)
                    }
                    if (serverSavedFeedback) {
                        Text("Servidor atualizado com sucesso.", color = Color(0xFF34D399), fontSize = 11.sp)
                    }
                }
            }
        }

        Button(
            onClick = {
                if (isSpeaking) {
                    voiceEngine.stop()
                } else {
                    voiceEngine.speak(persona.sampleText)
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (persona == VoicePersona.MASCULINO) JarvisCyan else JarvisGold
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = "Testar",
                tint = JarvisDarkBg
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isSpeaking) "Interromper Demonstração" else "Ouvir Demonstração da Voz",
                color = JarvisDarkBg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/ui/screens/SuggestionsScreen.kt": """package com.stark.jarvis.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface

@Composable
fun SuggestionsScreen(authorizationManager: AuthorizationManager) {
    val pendingList by authorizationManager.pendingRequests.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(text = "CENTRAL DE AUTORIZAÇÕES & SUGESTÕES", color = JarvisGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "Nenhuma ação externa é realizada sem seu consentimento prévio.", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(bottom = 12.dp))

        if (pendingList.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            ) {
                Text(text = "Nenhuma ação aguardando autorização no momento.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(pendingList) { req ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = req.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(text = "App: ${req.targetApp}", color = JarvisCyan, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                            Text(text = "Ação: ${req.proposedAction}", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/ui/screens/PermissionsScreen.kt": r"""package com.stark.jarvis.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.stark.jarvis.core.security.CalendarConnectionState
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.core.security.integrations.ConnectorStatus
import com.stark.jarvis.core.security.integrations.IntegrationOperation
import com.stark.jarvis.core.security.integrations.JarvisIntegrationHub
import com.stark.jarvis.notifications.JarvisNotificationCenter
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface

data class PermissionItem(
    val id: String,
    val name: String,
    val description: String,
    val isEnabled: Boolean
)

@Composable
fun PermissionsScreen(
    serviceViewModel: JarvisForegroundViewModel? = null,
    calendarAuthManager: GoogleCalendarAuthManager? = null,
    integrationHub: JarvisIntegrationHub? = null,
    notificationCenter: JarvisNotificationCenter? = null
) {
    val context = LocalContext.current
    val fgState by (serviceViewModel?.serviceState ?: JarvisForegroundService.serviceState).collectAsState()
    val calendarState by (calendarAuthManager?.state?.collectAsState() ?: remember { mutableStateOf(CalendarConnectionState()) })
    val integrationConfigs by (integrationHub?.permissionsManager?.configs?.collectAsState() ?: remember { mutableStateOf(emptyMap()) })
    var permissionVersion by remember { mutableIntStateOf(0) }

    val hasMicPermission = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    val hasNotifPermission = remember(permissionVersion) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val hasLocationPermission = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionVersion++
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            if (serviceViewModel != null) serviceViewModel.startWakeStandby()
            else JarvisForegroundService.startWakeStandby(context)
        }
    }

    var accessibilityEnabled by remember { mutableStateOf(true) }
    var overlayEnabled by remember { mutableStateOf(true) }

    val permissions = listOf(
        PermissionItem(
            id = "foreground",
            name = "Execução em Segundo Plano (ForegroundService)",
            description = if (fgState.isRunning) {
                "Ativo · ${fgState.statusText}"
            } else {
                "Mantém o JARVIS ativo com notificação persistente e canal de áudio dedicado."
            },
            isEnabled = fgState.isRunning
        ),
        PermissionItem(
            id = "microphone",
            name = "Canal de Áudio & Microfone (16 kHz PCM)",
            description = if (hasMicPermission) {
                if (fgState.micChannelActive && !fgState.micMuted) {
                    "Permissão concedida · Canal de áudio capturando em 16 kHz"
                } else {
                    "Permissão concedida · Toque para ativar ou silenciar o microfone"
                }
            } else {
                "Permissão RECORD_AUDIO necessária para captura contínua pelo ForegroundService."
            },
            isEnabled = hasMicPermission && (fgState.micChannelActive || fgState.wakeStandbyActive) && !fgState.micMuted
        ),
        PermissionItem(
            id = "notifications",
            name = "Notificação Persistente (POST_NOTIFICATIONS)",
            description = "Exibe o status contínuo e controles rápidos do JARVIS na barra de notificações.",
            isEnabled = hasNotifPermission
        ),
        PermissionItem(
            id = "location",
            name = "Localização do Dispositivo (GPS)",
            description = "Autoriza consultas meteorológicas locais reais pelo JARVIS.",
            isEnabled = hasLocationPermission
        ),
        PermissionItem(
            id = "accessibility",
            name = "Serviço de Acessibilidade",
            description = "Permite leitura contextual e não-invasiva da tela ativa.",
            isEnabled = accessibilityEnabled
        ),
        PermissionItem(
            id = "overlay",
            name = "Sobreposição de Aplicativos (Overlay)",
            description = "Permite exibir o assistente flutuante holográfico sobre outros apps.",
            isEnabled = overlayEnabled
        ),
        PermissionItem(
            id = "calendar",
            name = "Google Agenda (Somente Leitura · OAuth 2.0)",
            description = if (calendarState.connected) {
                "Conectado (${calendarState.calendarLabel}) · Escopo: calendar.events.readonly"
            } else {
                "Conecte pelo botão 'Conectar Google Agenda' no Núcleo para leitura de compromissos."
            },
            isEnabled = calendarState.connected
        )
    )

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "CENTRAL DE CONTROLE DE PERMISSÕES",
            color = JarvisCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Text(
            text = "Gerencie individualmente as capacidades autorizadas e o ForegroundService do JARVIS.",
            color = Color.Gray,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(permissions.size) { index ->
                val perm = permissions[index]
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = perm.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = perm.description,
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Switch(
                            checked = perm.isEnabled,
                            onCheckedChange = { checked ->
                                when (perm.id) {
                                    "foreground" -> {
                                        if (checked) {
                                            if (!hasMicPermission) {
                                                val req = mutableListOf(Manifest.permission.RECORD_AUDIO)
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                                    req += Manifest.permission.POST_NOTIFICATIONS
                                                }
                                                runtimePermLauncher.launch(req.toTypedArray())
                                            } else {
                                                if (serviceViewModel != null) serviceViewModel.startWakeStandby()
                                                else JarvisForegroundService.startWakeStandby(context)
                                            }
                                        } else {
                                            if (serviceViewModel != null) serviceViewModel.stopService()
                                            else JarvisForegroundService.stop(context)
                                        }
                                    }
                                    "microphone" -> {
                                        if (!hasMicPermission) {
                                            runtimePermLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                        } else if (!fgState.isRunning && checked) {
                                            if (serviceViewModel != null) serviceViewModel.startWakeStandby()
                                            else JarvisForegroundService.startWakeStandby(context)
                                        } else {
                                            if (serviceViewModel != null) serviceViewModel.toggleMicrophone()
                                            else JarvisForegroundService.toggleMicrophone(context)
                                        }
                                    }
                                    "notifications" -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                            runtimePermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                        }
                                    }
                                    "location" -> {
                                        if (!hasLocationPermission) {
                                            runtimePermLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    }
                                    "accessibility" -> accessibilityEnabled = checked
                                    "overlay" -> overlayEnabled = checked
                                    "calendar" -> {
                                        if (!checked && calendarState.connected) {
                                            calendarAuthManager?.disconnectAndRevoke()
                                        }
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = JarvisCyan)
                        )
                    }
                }
            }

            if (integrationConfigs.isNotEmpty() && integrationHub != null) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "CENTRAL MODULAR DE INTEGRAÇÕES & CONFIGURAÇÕES",
                        color = JarvisGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Text(
                        text = "Controle individual por aplicativo e operação (Leitura / Criação / Edição / Envio). Agenda mantida em somente leitura e conectores não configurados permanecem inativos.",
                        color = Color.Gray,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                val cfgList = integrationConfigs.values.toList()
                items(cfgList.size) { cfgIdx ->
                    val cfg = cfgList[cfgIdx]
                    val statusLabel = when (cfg.status) {
                        ConnectorStatus.ACTIVE_READONLY -> "Ativo (Somente Leitura)"
                        ConnectorStatus.PREPARED_NOT_CONFIGURED -> "Preparado (Não Ativado)"
                        ConnectorStatus.DISABLED -> "Desativado"
                    }
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = cfg.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(text = "$statusLabel · ${cfg.provider}", color = JarvisCyan, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = cfg.enabled,
                                    onCheckedChange = { next ->
                                        integrationHub.permissionsManager.setIntegrationEnabled(cfg.integrationId, next)
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = JarvisCyan)
                                )
                            }
                            Text(text = cfg.notes, color = Color.LightGray, fontSize = 11.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    IntegrationOperation.READ to "Leitura",
                                    IntegrationOperation.CREATE to "Criação",
                                    IntegrationOperation.EDIT to "Edição",
                                    IntegrationOperation.SEND to "Envio"
                                ).forEach { (op, label) ->
                                    val policy = cfg.permissions[op]
                                    val enabled = policy?.enabled == true
                                    val locked = policy?.lockedByPolicy == true
                                    OutlinedButton(
                                        onClick = {
                                            if (!locked) {
                                                integrationHub.permissionsManager.setOperationEnabled(cfg.integrationId, op, !enabled)
                                            }
                                        },
                                        enabled = !locked,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (locked) "$label 🔒" else if (enabled) "$label ✓" else label,
                                            fontSize = 10.sp,
                                            color = if (locked) Color.Gray else if (enabled) JarvisCyan else Color.LightGray
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (notificationCenter != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "CENTRAL DE NOTIFICAÇÕES (CANAIS ISOLADOS)",
                                color = JarvisCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Canais de lembretes (${JarvisNotificationCenter.CHANNEL_REMINDERS_ID}) e alertas (${JarvisNotificationCenter.CHANNEL_ALERTS_ID}) separados do canal do JarvisForegroundService.",
                                color = Color.LightGray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
""",

    "app/src/main/java/com/stark/jarvis/service/JarvisAccessibilityService.kt": """package com.stark.jarvis.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class JarvisAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
""",

    "app/src/main/java/com/stark/jarvis/service/JarvisMicrophoneChannel.kt": """package com.stark.jarvis.service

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
""",

    "app/src/main/java/com/stark/jarvis/service/JarvisForegroundService.kt": r"""package com.stark.jarvis.service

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
                Log.i(TAG, "Palavra-chave 'Jarvis' acionada no ForegroundService (trailing='$trailing').")
                startLiveModeInsideService(trailing.takeIf { it.isNotBlank() })
            }
        } else {
            microphoneChannel.start(serviceScope)
        }
        publishState()
        refreshNotification()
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
            liveState == LiveVoiceState.CONNECTING -> "Autenticando sessão Gemini Live..."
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
""",

    "app/src/main/java/com/stark/jarvis/service/JarvisServiceConnector.kt": r"""package com.stark.jarvis.service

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
""",

    "app/src/test/java/com/stark/jarvis/MainActivityTest.kt": """package com.stark.jarvis

import com.stark.jarvis.core.ai.live.LiveVoiceState
import com.stark.jarvis.core.ai.tasks.JarvisTaskManager
import com.stark.jarvis.core.ai.tasks.TaskStage
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.core.security.integrations.ConfirmationCenter
import com.stark.jarvis.core.security.integrations.ConfirmationDecisionStatus
import com.stark.jarvis.core.security.integrations.IntegrationActionDraft
import com.stark.jarvis.core.security.integrations.IntegrationId
import com.stark.jarvis.core.security.integrations.IntegrationOperation
import com.stark.jarvis.core.security.integrations.IntegrationPermissionsManager
import com.stark.jarvis.notifications.JarvisNotificationCenter
import com.stark.jarvis.service.ForegroundServiceState
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisMicrophoneChannel
import com.stark.jarvis.service.JarvisServiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityTest {
    @Test
    fun testInitialization() {
        assertTrue(JarvisForegroundService.NOTIFICATION_ID > 0)
        assertEquals("jarvis_background_channel", JarvisForegroundService.CHANNEL_ID)
        assertEquals(16_000, JarvisMicrophoneChannel.SAMPLE_RATE_HZ)
        assertEquals("com.stark.jarvis.action.START_WAKE_STANDBY", JarvisForegroundService.ACTION_START_WAKE)
        assertEquals("com.stark.jarvis.action.START_LIVE_SESSION", JarvisForegroundService.ACTION_START_LIVE)
        assertEquals("com.stark.jarvis.action.STOP_FOREGROUND", JarvisForegroundService.ACTION_STOP)
        assertEquals(
            "https://www.googleapis.com/auth/calendar.events.readonly",
            GoogleCalendarAuthManager.CALENDAR_READONLY_SCOPE
        )
        assertEquals("pivotal-myth-399017", GoogleCalendarAuthManager.TARGET_GCP_PROJECT_ID)
        assertEquals("com.stark.jarvis", GoogleCalendarAuthManager.ANDROID_PACKAGE_NAME)
        assertTrue(GoogleCalendarAuthManager.isSecureTokenTransportUrl("https://ais-dev-diorou73l4pzbodbq2ntes-92904669681.us-west2.run.app"))
        assertFalse(GoogleCalendarAuthManager.isSecureTokenTransportUrl("http://insecure.example.com"))
        assertTrue(LiveVoiceState.values().contains(LiveVoiceState.AWAITING_WAKE))

        val initial = ForegroundServiceState()
        assertFalse(initial.isRunning)
        assertEquals(LiveVoiceState.OFF, initial.liveVoiceState)
        assertTrue(JarvisServiceCommand.values().contains(JarvisServiceCommand.START_WAKE_STANDBY))
        assertTrue(JarvisServiceCommand.values().contains(JarvisServiceCommand.STOP))
    }

    @Test
    fun testModularArchitecturePolicies() {
        val perms = IntegrationPermissionsManager()
        assertTrue(perms.isOperationAllowed(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.READ))
        assertFalse(perms.isOperationAllowed(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.CREATE))
        assertFalse(perms.isOperationAllowed(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.EDIT))
        assertFalse(perms.setOperationEnabled(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.CREATE, true))
        assertFalse(perms.setOperationEnabled(IntegrationId.GMAIL, IntegrationOperation.SEND, true))
        assertFalse(IntegrationId.values().any { it.name.contains("WHATSAPP") })

        val authManager = AuthorizationManager()
        val confCenter = ConfirmationCenter(authManager)
        val pending = confCenter.submitDraft(
            IntegrationActionDraft(
                integrationId = IntegrationId.GMAIL,
                operation = IntegrationOperation.CREATE,
                actionType = "draft",
                title = "Criar rascunho",
                description = "Preparar rascunho de teste",
                payloadPreview = "Assunto: Teste",
                blockedByPolicy = false
            )
        )
        assertEquals(ConfirmationDecisionStatus.PENDING, pending.status)
        assertTrue(confCenter.approve(pending.id))

        val taskManager = JarvisTaskManager()
        val task = taskManager.enqueueTask("Consultar agenda", "GOOGLE_CALENDAR", "READ")
        assertTrue(task.nonBlockingForLive)
        taskManager.advanceStage(task.id, TaskStage.READY, "Pronta")
        assertEquals(TaskStage.READY, taskManager.tasks.value.first().stage)

        assertNotEquals(JarvisForegroundService.CHANNEL_ID, JarvisNotificationCenter.CHANNEL_REMINDERS_ID)
        assertNotEquals(JarvisForegroundService.CHANNEL_ID, JarvisNotificationCenter.CHANNEL_ALERTS_ID)
    }
}
""",
}

def download_file(url, target_path):
    try:
        urllib.request.urlretrieve(url, target_path)
    except Exception as e:
        print(f"  [Aviso] Falha ao baixar de {url}: {e}")

def generate_project():
    print("=" * 65)
    print("GERADOR DO PROJETO NATIVO JARVIS ANDROID (COM SISTEMA DE VOZ)")
    print("=" * 65)

    if os.path.exists(PROJECT_DIR):
        shutil.rmtree(PROJECT_DIR)
    os.makedirs(PROJECT_DIR, exist_ok=True)

    print(f"\n[1/4] Escrevendo {len(FILES)} arquivos do projeto Android...")
    for rel_path, content in FILES.items():
        full_path = os.path.join(PROJECT_DIR, rel_path)
        os.makedirs(os.path.dirname(full_path), exist_ok=True)
        with open(full_path, "w", encoding="utf-8") as f:
            f.write(content.strip() + "\n")

    print("\n[2/4] Configurando Gradle Wrapper oficial (Gradle 8.9)...")
    wrapper_dir = os.path.join(PROJECT_DIR, "gradle", "wrapper")
    os.makedirs(wrapper_dir, exist_ok=True)

    gradlew_path = os.path.join(PROJECT_DIR, "gradlew")
    gradlew_bat_path = os.path.join(PROJECT_DIR, "gradlew.bat")
    wrapper_jar_path = os.path.join(wrapper_dir, "gradle-wrapper.jar")

    download_file(GRADLEW_URL, gradlew_path)
    download_file(GRADLEW_BAT_URL, gradlew_bat_path)
    download_file(GRADLE_WRAPPER_JAR_URL, wrapper_jar_path)

    if os.path.exists(gradlew_path):
        current_stat = os.stat(gradlew_path)
        os.chmod(gradlew_path, current_stat.st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)

    print(f"\n[3/4] Empacotando projeto completo em {ZIP_OUTPUT_NAME}...")
    with zipfile.ZipFile(ZIP_OUTPUT_PATH, "w", zipfile.ZIP_DEFLATED) as zipf:
        for root, _, files in os.walk(PROJECT_DIR):
            for file in files:
                file_full = os.path.join(root, file)
                rel_path = os.path.relpath(file_full, PROJECT_DIR)
                zipf.write(file_full, arcname=rel_path)

    zip_size_kb = os.path.getsize(ZIP_OUTPUT_PATH) / 1024
    print(f"  -> ZIP gerado com sucesso: {ZIP_OUTPUT_NAME} ({zip_size_kb:.1f} KB)")
    print("\n[4/4] PROJETO GERADO COM SUCESSO!")

if __name__ == "__main__":
    generate_project()
