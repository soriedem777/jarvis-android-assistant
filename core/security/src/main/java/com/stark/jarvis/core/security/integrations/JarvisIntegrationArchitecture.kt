package com.stark.jarvis.core.security.integrations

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
