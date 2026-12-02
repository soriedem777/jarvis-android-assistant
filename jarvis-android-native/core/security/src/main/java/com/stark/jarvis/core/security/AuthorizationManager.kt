package com.stark.jarvis.core.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** Risk levels are deliberately conservative. Every device-changing action needs a fresh approval. */
enum class ActionRiskLevel { READ_ONLY, LOCAL_CHANGE, COMMUNICATION, SYSTEM_SETTING, FINANCIAL_OR_DESTRUCTIVE }

data class ActionAuthorizationRequest(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val reason: String,
    val targetApp: String,
    val usedData: String,
    val proposedAction: String,
    val riskLevel: ActionRiskLevel,
    val timestamp: Long = System.currentTimeMillis(),
    /** Opaque action payload; never trusted until revalidated by the executor. */
    val actionType: String = "",
    val actionPayload: String = ""
)

class AuthorizationManager(
    private val requestTtlMs: Long = 60_000L,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _pendingRequests = MutableStateFlow<List<ActionAuthorizationRequest>>(emptyList())
    val pendingRequests: StateFlow<List<ActionAuthorizationRequest>> = _pendingRequests.asStateFlow()

    @Synchronized
    fun submitRequest(request: ActionAuthorizationRequest) {
        pruneExpired()
        // A duplicate request ID must never replace an existing pending request.
        if (_pendingRequests.value.none { it.id == request.id }) {
            _pendingRequests.value = _pendingRequests.value + request
        }
    }

    /** Returns the exact approved request once. The caller must still validate and execute it. */
    @Synchronized
    fun approveAndConsume(requestId: String): ActionAuthorizationRequest? {
        pruneExpired()
        val request = _pendingRequests.value.firstOrNull { it.id == requestId } ?: return null
        _pendingRequests.value = _pendingRequests.value.filterNot { it.id == requestId }
        return request
    }

    @Synchronized
    fun authorizeAction(requestId: String, modifiedAction: String? = null): Boolean {
        // Compatibility API: approval is not an execution signal and cannot authorize modified args.
        if (!modifiedAction.isNullOrBlank()) return false
        return approveAndConsume(requestId) != null
    }

    @Synchronized
    fun rejectAction(requestId: String) {
        _pendingRequests.value = _pendingRequests.value.filterNot { it.id == requestId }
    }

    @Synchronized
    fun refreshPendingRequests() { pruneExpired() }

    @Synchronized
    fun getPendingRequests(): List<ActionAuthorizationRequest> {
        pruneExpired()
        return _pendingRequests.value
    }

    @Synchronized
    private fun pruneExpired() {
        val now = clock()
        _pendingRequests.value = _pendingRequests.value.filter { now - it.timestamp in 0..requestTtlMs }
    }
}
