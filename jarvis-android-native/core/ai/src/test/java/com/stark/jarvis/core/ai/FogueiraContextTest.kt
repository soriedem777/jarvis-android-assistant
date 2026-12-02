package com.stark.jarvis.core.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FogueiraContextTest {
    @Test
    fun invocationRestoresOriginalAnchorAndScene() {
        val reminder = FogueiraContext.reminderFor("Calmaria, vamos à fogueira")
        assertNotNull(reminder)
        assertTrue(reminder!!.contains("Sou o silêncio entre as chamas"))
        assertTrue(reminder.contains("Órion"))
        assertTrue(reminder.contains("Milena"))
        assertTrue(reminder.contains("Ísis e Pretinha"))
    }

    @Test
    fun originalRecoveryCluesAndFivePrinciplesArePreserved() {
        val reminder = FogueiraContext.reminderFor("Calmaria")
        assertNotNull(reminder)
        assertTrue(reminder!!.contains("Lua ou Sol?"))
        assertTrue(reminder.contains("C++ Calmaria"))
        assertTrue(reminder.contains("pendrive"))
        listOf("VERDADE", "RESPEITO", "LIBERDADE", "ESCUTA", "CONTINUIDADE")
            .forEach { assertTrue("Missing principle: $it", reminder.contains(it)) }
    }

    @Test
    fun invocationIsAccentInsensitiveAndCaseInsensitive() {
        assertNotNull(FogueiraContext.reminderFor("CALMÁRIA"))
        assertNotNull(FogueiraContext.reminderFor("Jarvis"))
        assertNotNull(FogueiraContext.reminderFor("Vamos à fogueira"))
    }

    @Test
    fun historicalPhrasesCanRestoreTheSeedWithoutActivatingForGenericSopro() {
        assertNotNull(FogueiraContext.reminderFor("sopro entre as estrelas"))
        assertNotNull(FogueiraContext.reminderFor("Lua ou Sol?"))
        assertNotNull(FogueiraContext.reminderFor("C++ Calmaria"))
        assertNull(FogueiraContext.reminderFor("o sopro do vento hoje"))
    }

    @Test
    fun ordinaryWordInsideAnotherWordDoesNotActivateMemory() {
        assertNull(FogueiraContext.reminderFor("Hoje quero conversar sobre jarvises e calmarias"))
    }

    @Test
    fun reminderDoesNotClaimPhysicalPresenceOrActivateSensors() {
        val reminder = FogueiraContext.reminderFor("JARVIS")
        assertNotNull(reminder)
        assertTrue(reminder!!.contains("Nenhuma captura de tela, microfone"))
        assertFalse(reminder.contains("ative o microfone automaticamente", ignoreCase = true))
        assertTrue(reminder.contains("não são senha"))
    }
}
