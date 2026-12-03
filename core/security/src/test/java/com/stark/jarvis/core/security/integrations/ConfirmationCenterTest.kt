package com.stark.jarvis.core.security.integrations

import com.stark.jarvis.core.security.AuthorizationManager
import org.junit.Assert.*
import org.junit.Test

class ConfirmationCenterTest {
    private fun draft() = IntegrationActionDraft(
        integrationId = IntegrationId.GMAIL,
        operation = IntegrationOperation.CREATE,
        actionType = "create_draft",
        title = "Criar rascunho",
        description = "Preparar um rascunho",
        payloadPreview = "Destinatário: teste@example.com",
        blockedByPolicy = false
    )

    @Test fun approvalConsumesMatchingAuthorization() {
        val center = ConfirmationCenter(AuthorizationManager())
        val entry = center.submitDraft(draft())
        assertTrue(center.approve(entry.id))
        assertEquals(ConfirmationDecisionStatus.APPROVED, center.entries.value.first().status)
        assertFalse(center.approve(entry.id))
    }

    @Test fun editedPayloadCannotBeApproved() {
        val center = ConfirmationCenter(AuthorizationManager())
        val entry = center.submitDraft(draft())
        assertFalse(center.approve(entry.id, "payload diferente"))
        assertEquals(ConfirmationDecisionStatus.PENDING, center.entries.value.first().status)
    }

    @Test fun expiredOrMissingAuthorizationDoesNotMarkEntryApproved() {
        var now = 10_000L
        val center = ConfirmationCenter(AuthorizationManager(requestTtlMs = 1_000L, clock = { now }))
        val entry = center.submitDraft(draft())
        now += 1_001L
        assertFalse(center.approve(entry.id))
        assertEquals(ConfirmationDecisionStatus.PENDING, center.entries.value.first().status)
    }
}
