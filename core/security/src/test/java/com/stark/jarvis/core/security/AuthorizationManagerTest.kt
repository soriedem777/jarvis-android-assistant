package com.stark.jarvis.core.security

import org.junit.Assert.*
import org.junit.Test

class AuthorizationManagerTest {
    private fun request(id: String, timestamp: Long) = ActionAuthorizationRequest(
        id = id,
        title = "Teste",
        description = "Ação de teste",
        reason = "Teste de autorização",
        targetApp = "com.example.app",
        usedData = "",
        proposedAction = "Tocar em botão",
        riskLevel = ActionRiskLevel.LOCAL_CHANGE,
        timestamp = timestamp,
        actionType = "tap",
        actionPayload = "{}"
    )

    @Test fun approvalIsConsumedOnlyOnce() {
        var now = 10_000L
        val manager = AuthorizationManager(requestTtlMs = 60_000L, clock = { now })
        manager.submitRequest(request("one", now))
        assertNotNull(manager.approveAndConsume("one"))
        assertNull(manager.approveAndConsume("one"))
    }

    @Test fun expiredRequestCannotBeApproved() {
        var now = 10_000L
        val manager = AuthorizationManager(requestTtlMs = 60_000L, clock = { now })
        manager.submitRequest(request("expired", now))
        now += 60_001L
        assertNull(manager.approveAndConsume("expired"))
        assertTrue(manager.getPendingRequests().isEmpty())
    }

    @Test fun futureDatedRequestIsNotApproved() {
        val now = 10_000L
        val manager = AuthorizationManager(requestTtlMs = 60_000L, clock = { now })
        manager.submitRequest(request("future", now + 1L))
        assertNull(manager.approveAndConsume("future"))
    }

    @Test fun modifiedActionCannotUseCompatibilityApproval() {
        val manager = AuthorizationManager(clock = { 10_000L })
        manager.submitRequest(request("safe", 10_000L))
        assertFalse(manager.authorizeAction("safe", "different arguments"))
        assertNotNull(manager.approveAndConsume("safe"))
    }
}
