package com.stark.jarvis.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalmariaCareProtocolTest {
    @Test fun recognizesExplicitLowMoodMessages() {
        listOf("Estou mal hoje", "Não estou bem", "Tô ansioso", "Estou sobrecarregado", "Estou pra baixo", "Preciso conversar")
            .forEach { assertEquals(it, CalmariaCareProtocol.Level.SUPPORT, CalmariaCareProtocol.levelFor(it)) }
    }

    @Test fun urgentLanguageGetsUrgentGuidance() {
        val message = "Estou pensando em suicídio"
        assertEquals(CalmariaCareProtocol.Level.URGENT, CalmariaCareProtocol.levelFor(message))
        val prompt = CalmariaCareProtocol.reminderFor(message)
        assertNotNull(prompt)
        assertTrue(prompt!!.contains("SAMU 192"))
        assertTrue(prompt.contains("CVV atende pelo 188"))
    }

    @Test fun doesNotActivateForUnrelatedMessagesOrSubstringMatches() {
        assertNull(CalmariaCareProtocol.levelFor("O clima está ruim para viajar"))
        assertNull(CalmariaCareProtocol.levelFor("Estou estudando Kotlin"))
    }

    @Test fun supportDoesNotPretendToBeTherapyOrTriggerMonitoring() {
        val prompt = CalmariaCareProtocol.reminderFor("Estou triste")
        assertNotNull(prompt)
        assertTrue(prompt!!.contains("não force a metáfora da fogueira", ignoreCase = true))
        assertTrue(prompt.contains("Não salve automaticamente", ignoreCase = true))
        assertFalse(prompt.contains("diagnostique o usuário"))
    }

    @Test fun contextManagerAddsCareProtocolOnlyForExplicitCurrentMessage() {
        val manager = GemmaContextManager(GemmaModelConfig())
        val distressed = manager.buildGemmaPrompt("Estou mal hoje", null, emptyList())
        assertTrue(distressed.contains("PROTOCOLO_CALMARIA_ACOLHIMENTO"))
        val neutral = manager.buildGemmaPrompt("Qual a previsão do tempo?", null, emptyList())
        assertFalse(neutral.contains("PROTOCOLO_CALMARIA_ACOLHIMENTO"))
    }

    @Test fun normalizedAccentsAreRecognized() {
        assertEquals(CalmariaCareProtocol.Level.SUPPORT, CalmariaCareProtocol.levelFor("Estou muito ansioso"))
    }
}
