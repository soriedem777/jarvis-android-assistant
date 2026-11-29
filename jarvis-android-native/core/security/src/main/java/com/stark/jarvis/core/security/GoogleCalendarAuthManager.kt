package com.stark.jarvis.core.security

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
