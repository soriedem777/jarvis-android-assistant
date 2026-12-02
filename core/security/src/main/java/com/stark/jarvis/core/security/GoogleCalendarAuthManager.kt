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
    val missingRequirements: List<String> = emptyList(),
    val diagnosticMessage: String? = null,
    val networkError: String? = null
)

/**
 * Gerenciador oficial Google OAuth 2.0 nativo (Play Services AuthorizationClient) — Fase 1 (Somente Leitura).
 *
 * Segurança:
 * - Solicita EXCLUSIVAMENTE https://www.googleapis.com/auth/calendar.events.readonly.
 * - Não utiliza WebView.
 * - Client Secret e tokens access/refresh ficam protegidos exclusivamente no backend.
 * - O aplicativo armazena apenas o sessionId opaco em EncryptedSharedPreferences.
 */
class GoogleCalendarAuthManager(
    context: Context,
    private val serverBaseUrlProvider: () -> String
) {
    companion object {
        private const val TAG = "JARVIS-CALENDAR-AUTH"
        const val CALENDAR_READONLY_SCOPE = "https://www.googleapis.com/auth/calendar.events.readonly"
        private const val PREFS_NAME = "jarvis_calendar_secure_prefs"
        private const val KEY_SESSION_ID = "calendar_session_id"
        private const val KEY_SESSION_SERVER_URL = "calendar_session_server_url"
        private const val KEY_CALENDAR_LABEL = "calendar_label"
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
            Log.e(TAG, "Falha ao inicializar EncryptedSharedPreferences", err)
        }.getOrNull()
    }

    private val _state = MutableStateFlow(
        CalendarConnectionState(
            connected = !getSessionId().isNullOrBlank(),
            calendarLabel = getStoredCalendarLabel() ?: "Calendário Principal"
        )
    )
    val state: StateFlow<CalendarConnectionState> = _state.asStateFlow()

    var onSessionChanged: (() -> Unit)? = null

    private fun sessionBelongsToCurrentServer(): Boolean {
        val prefs = encryptedPrefs ?: return false
        val storedServer = prefs.getString(KEY_SESSION_SERVER_URL, null)?.trimEnd()
        val currentServer = serverBaseUrlProvider().trim().trimEnd('/')
        val belongs = !storedServer.isNullOrBlank() &&
            storedServer.trimEnd('/') == currentServer &&
            isSecureBaseUrl(currentServer)
        if (!belongs && !prefs.getString(KEY_SESSION_ID, null).isNullOrBlank()) {
            // Legacy/unbound or previous-host sessions are discarded locally, never forwarded.
            prefs.edit()
                .remove(KEY_SESSION_ID)
                .remove(KEY_SESSION_SERVER_URL)
                .remove(KEY_CALENDAR_LABEL)
                .apply()
        }
        return belongs
    }

    fun getSessionId(): String? {
        if (!sessionBelongsToCurrentServer()) return null
        return encryptedPrefs?.getString(KEY_SESSION_ID, null)?.takeIf { it.isNotBlank() }
    }

    private fun getStoredCalendarLabel(): String? =
        if (sessionBelongsToCurrentServer()) {
            encryptedPrefs?.getString(KEY_CALENDAR_LABEL, null)?.takeIf { it.isNotBlank() }
        } else null

    private fun saveSessionLocally(sessionId: String, calendarLabel: String, serverBaseUrl: String) {
        val safeBaseUrl = serverBaseUrl.trim().trimEnd('/')
        if (!isSecureBaseUrl(safeBaseUrl)) throw IllegalArgumentException("Servidor OAuth não seguro.")
        encryptedPrefs?.edit()
            ?.putString(KEY_SESSION_ID, sessionId)
            ?.putString(KEY_SESSION_SERVER_URL, safeBaseUrl)
            ?.putString(KEY_CALENDAR_LABEL, calendarLabel)
            ?.apply()
        onSessionChanged?.invoke()
    }

    private fun clearLocalSession() {
        encryptedPrefs?.edit()
            ?.remove(KEY_SESSION_ID)
            ?.remove(KEY_SESSION_SERVER_URL)
            ?.remove(KEY_CALENDAR_LABEL)
            ?.apply()
        onSessionChanged?.invoke()
    }

    private fun isSecureBaseUrl(baseUrl: String): Boolean = runCatching {
        val uri = java.net.URI(baseUrl.trim())
        uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null
    }.getOrDefault(false)

    fun checkServerSessionStatus() {
        val currentSessionId = getSessionId()
        if (currentSessionId.isNullOrBlank()) {
            _state.value = _state.value.copy(
                connected = false,
                calendarLabel = "Calendário Principal",
                events = emptyList(),
                expired = false,
                errorMessage = null
            )
            return
        }
        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            if (!isSecureBaseUrl(baseUrl)) {
                _state.value = _state.value.copy(connected = false, errorMessage = "Conexão com o servidor recusada: HTTPS é obrigatório.")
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
                            errorMessage = "Sessão do Google Agenda não ativa no servidor (armazenamento em memória). Toque em 'Conectar Google Agenda' para autorizar."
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
     * Valida previamente Google Play Services e /api/calendar/oauth/config antes de abrir o fluxo OAuth.
     */
    fun validateOAuthPrerequisites(onResult: ((Boolean) -> Unit)? = null) {
        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            val ok = runPreflightCheck(baseUrl) != null
            onResult?.invoke(ok)
        }
    }

    private fun runPreflightCheck(baseUrl: String): String? {
        if (!isSecureBaseUrl(baseUrl)) {
            _state.value = _state.value.copy(oauthReady = false, missingOAuthItems = listOf("Endpoint HTTPS válido"), oauthDiagnosticMessage = "Conexão recusada: HTTPS é obrigatório e credenciais não podem ficar na URL.")
            return null
        }
        val gmsStatus = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext)
        if (gmsStatus != ConnectionResult.SUCCESS) {
            val msg = "Google Play Services indisponível ou desatualizado neste aparelho (código $gmsStatus)."
            _state.value = _state.value.copy(
                oauthReady = false,
                missingOAuthItems = listOf("Google Play Services ativo"),
                oauthDiagnosticMessage = msg
            )
            return null
        }

        val remote = fetchPublicOAuthConfig(baseUrl)
        if (!remote.reachable) {
            val msg = remote.networkError ?: "Servidor JARVIS inacessível em $baseUrl para validar OAuth."
            _state.value = _state.value.copy(
                oauthReady = false,
                missingOAuthItems = listOf("Conexão com $baseUrl/api/calendar/oauth/config"),
                oauthDiagnosticMessage = msg
            )
            return null
        }

        val effectiveWebClientId = remote.webClientId.ifBlank { BuildConfig.GOOGLE_WEB_CLIENT_ID }.trim()
        val missing = remote.missingRequirements.toMutableList()
        if (effectiveWebClientId.isBlank() && missing.none { it.contains("GOOGLE_OAUTH_CLIENT_ID") }) {
            missing += "GOOGLE_OAUTH_CLIENT_ID (Web Client ID de pivotal-myth-399017)"
        }
        if (!remote.clientSecretConfigured && missing.none { it.contains("GOOGLE_OAUTH_CLIENT_SECRET") }) {
            missing += "GOOGLE_OAUTH_CLIENT_SECRET"
        }

        val isReady = remote.offlineAccessConfigured && effectiveWebClientId.isNotBlank() && missing.isEmpty()
        if (!isReady) {
            val diag = remote.diagnosticMessage?.takeIf { it.isNotBlank() }
                ?: "Configuração OAuth pendente: ${missing.joinToString(", ")}"
            _state.value = _state.value.copy(
                oauthReady = false,
                missingOAuthItems = missing,
                oauthDiagnosticMessage = diag
            )
            return null
        }

        _state.value = _state.value.copy(
            oauthReady = true,
            missingOAuthItems = emptyList(),
            oauthDiagnosticMessage = null
        )
        return effectiveWebClientId
    }

    /**
     * Inicia o fluxo oficial Google Play Services AuthorizationClient (sem WebView)
     * somente após aprovação da validação prévia OAuth.
     */
    fun startConnectFlow(onNeedsResolution: (PendingIntent) -> Unit) {
        _state.value = _state.value.copy(isLoading = true, errorMessage = null, expired = false)
        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            val webClientId = runPreflightCheck(baseUrl)
            if (webClientId.isNullOrBlank()) {
                val diagMsg = _state.value.oauthDiagnosticMessage
                    ?: "Configuração OAuth incompleta no servidor para o projeto pivotal-myth-399017."
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = diagMsg
                )
                return@launch
            }

            val authRequest = AuthorizationRequest.Builder()
                .setRequestedScopes(listOf(Scope(CALENDAR_READONLY_SCOPE)))
                .requestOfflineAccess(webClientId)
                .build()

            runCatching {
                Identity.getAuthorizationClient(appContext).authorize(authRequest).await()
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
                    val code = result.serverAuthCode
                    if (!code.isNullOrBlank()) {
                        exchangeAuthCodeWithBackend(baseUrl, code)
                    } else {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            errorMessage = "Código de autorização não recebido do Google Play Services."
                        )
                    }
                }
            }.onFailure { err ->
                Log.e(TAG, "Erro ao iniciar AuthorizationClient", err)
                val userMsg = if (err is ApiException) {
                    "Falha na autorização Google (código ${err.statusCode}). Verifique Client ID Android (com.stark.jarvis + SHA-1) no projeto pivotal-myth-399017."
                } else {
                    "Não foi possível iniciar autorização Google: ${err.message}"
                }
                _state.value = _state.value.copy(isLoading = false, errorMessage = userMsg)
            }
        }
    }

    /**
     * Recebe o resultado da tela oficial de consentimento do Google e troca o serverAuthCode
     * pelo sessionId opaco no backend (onde access_token/refresh_token ficam cifrados).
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
                val code = authResult.serverAuthCode
                if (code.isNullOrBlank()) {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = "O Google não retornou código de acesso offline para leitura do calendário."
                    )
                    return@onSuccess
                }
                val baseUrl = serverBaseUrlProvider().trimEnd('/')
                exchangeAuthCodeWithBackend(baseUrl, code)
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
                        networkError = "Servidor retornou HTTP ${resp.code} ao validar configuração OAuth."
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
                    missingRequirements = missing,
                    diagnosticMessage = json.optString("diagnosticMessage", "").takeIf { it.isNotBlank() }
                )
            }
        }.getOrElse { err ->
            RemoteOAuthConfig(
                reachable = false,
                networkError = "Não foi possível conectar a $baseUrl para validar OAuth (${err.message})."
            )
        }
    }

    private fun exchangeAuthCodeWithBackend(baseUrl: String, authCode: String) {
        if (!isSecureBaseUrl(baseUrl)) {
            _state.value = _state.value.copy(connected = false, isLoading = false, errorMessage = "Troca OAuth recusada: HTTPS é obrigatório.")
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
                saveSessionLocally(sessionId, label, baseUrl)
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
            Log.e(TAG, "Erro na troca do código OAuth com o servidor", err)
            _state.value = _state.value.copy(
                connected = false,
                isLoading = false,
                errorMessage = err.message ?: "Erro ao concluir conexão com o Google Agenda."
            )
        }
    }

    fun fetchEvents(dateQuery: String = "hoje") {
        val sessionId = getSessionId()
        if (sessionId.isNullOrBlank()) {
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
            if (!isSecureBaseUrl(baseUrl)) {
                _state.value = _state.value.copy(isLoading = false, errorMessage = "Consulta ao Google Agenda recusada: HTTPS é obrigatório.")
                return@launch
            }
            val tz = TimeZone.getDefault().id
            val encodedQ = java.net.URLEncoder.encode(dateQuery, "UTF-8")
            val encodedTz = java.net.URLEncoder.encode(tz, "UTF-8")
            val url = "$baseUrl/api/calendar/events?dateQuery=$encodedQ&timeZone=$encodedTz"

            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("X-Calendar-Session-Id", sessionId)
                    .header("X-Time-Zone", tz)
                    .get()
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = JSONObject(raw)
                    if (!resp.isSuccessful) {
                        val code = json.optString("code")
                        val errMsg = json.optString("error", "Erro ao consultar agenda (HTTP ${resp.code}).")
                        if (resp.code == 401 || code == "AUTH_EXPIRED" || code == "NOT_CONNECTED") {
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
                        return@use
                    }

                    val items = parseEventsArray(json.optJSONArray("events"))
                    _state.value = _state.value.copy(
                        connected = true,
                        isLoading = false,
                        calendarLabel = json.optString("calendarLabel", _state.value.calendarLabel),
                        rangeLabel = json.optString("rangeLabel", dateQuery),
                        events = items,
                        lastSyncedAt = json.optString("fetchedAt", ""),
                        expired = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Erro ao consultar /api/calendar/events", err)
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "Sem conexão com o servidor para ler compromissos do Google Agenda."
                )
            }
        }
    }

    fun handleServerAuthError(code: String, message: String) {
        if (code == "NOT_CONNECTED" || code == "AUTH_EXPIRED" || code == "PERMISSION_DENIED") {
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
        clearLocalSession()
        _state.value = CalendarConnectionState(connected = false)

        ioScope.launch {
            val baseUrl = serverBaseUrlProvider().trimEnd('/')
            if (isSecureBaseUrl(baseUrl) && !currentSessionId.isNullOrBlank()) {
                runCatching {
                    val req = Request.Builder()
                        .url("$baseUrl/api/calendar/oauth/revoke")
                        .header("X-Calendar-Session-Id", currentSessionId)
                        .post("{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().close()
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
