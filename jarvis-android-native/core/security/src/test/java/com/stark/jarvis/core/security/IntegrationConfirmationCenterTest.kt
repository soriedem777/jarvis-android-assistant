package com.stark.jarvis.core.security

import com.stark.jarvis.core.security.integrations.*
import org.junit.Assert.*
import org.junit.Test

class IntegrationConfirmationCenterTest {
    private fun draft() = IntegrationActionDraft(
        integrationId = IntegrationId.GMAIL,
        operation = IntegrationOperation.SEND,
        actionType = "send_email",
        title = "Enviar e-mail",
        description = "Rascunho de teste",
        payloadPreview = "Destinatário e conteúdo originais",
        blockedByPolicy = false
    )

    @Test fun editedPayloadCannotReuseApprovalForOriginalAction() {
        val manager = AuthorizationManager()
        val center = ConfirmationCenter(manager)
        val entry = center.submitDraft(draft())

        assertFalse(center.approve(entry.id, "destinatário ou conteúdo alterado"))
        assertEquals(ConfirmationDecisionStatus.PENDING, center.entries.value.first().status)
        assertNotNull(manager.getPendingRequests().firstOrNull { it.id == entry.id })
    }

    @Test fun exactOriginalActionCanBeApprovedOnlyOnce() {
        val manager = AuthorizationManager()
        val center = ConfirmationCenter(manager)
        val entry = center.submitDraft(draft())

        assertTrue(center.approve(entry.id))
        assertEquals(ConfirmationDecisionStatus.APPROVED, center.entries.value.first().status)
        assertFalse(center.approve(entry.id))
        assertNull(manager.getPendingRequests().firstOrNull { it.id == entry.id })
    }
}
