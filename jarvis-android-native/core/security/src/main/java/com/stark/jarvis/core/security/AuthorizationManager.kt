package com.stark.jarvis.core.security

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
