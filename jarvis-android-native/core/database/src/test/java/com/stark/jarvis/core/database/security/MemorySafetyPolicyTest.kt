package com.stark.jarvis.core.database.security

import org.junit.Assert.assertEquals
import org.junit.Test

class MemorySafetyPolicyTest {
    @Test fun ordinaryExplicitMemoryMayBeSavedAfterUserRequest() {
        val result = MemorySafetyPolicy.assess(
            MemoryCandidate("Preferência", "Gosto de respostas objetivas", "user", 0.8f, MemorySource.USER_EXPLICIT)
        )
        assertEquals(MemoryDecision.ALLOW_WITH_CONFIRMATION, result.decision)
    }

    @Test fun credentialsAreBlocked() {
        val result = MemorySafetyPolicy.assess(
            MemoryCandidate("Acesso", "Minha senha é segredo123", "user", 0.8f, MemorySource.USER_EXPLICIT)
        )
        assertEquals(MemoryDecision.BLOCK, result.decision)
        assertEquals(MemorySensitivity.CREDENTIAL, result.sensitivity)
    }

    @Test fun bearerTokensAreBlocked() {
        val result = MemorySafetyPolicy.assess(
            MemoryCandidate("Token", "Bearer abcdefghijklmnopqrstuvwxyz123456", "user", 0.8f, MemorySource.USER_EXPLICIT)
        )
        assertEquals(MemoryDecision.BLOCK, result.decision)
    }

    @Test fun personalDataRequiresReview() {
        val result = MemorySafetyPolicy.assess(
            MemoryCandidate("Contato", "Meu e-mail é pessoa@example.com", "user", 0.8f, MemorySource.USER_EXPLICIT)
        )
        assertEquals(MemoryDecision.REQUIRE_REVIEW, result.decision)
        assertEquals(MemorySensitivity.PERSONAL_DATA, result.sensitivity)
    }

    @Test fun screenContentCannotBecomeMemoryAutomatically() {
        val result = MemorySafetyPolicy.assess(
            MemoryCandidate("Página", "Horário de funcionamento", "screen", 0.8f, MemorySource.SCREEN_CONTENT)
        )
        assertEquals(MemoryDecision.REQUIRE_REVIEW, result.decision)
    }
}
