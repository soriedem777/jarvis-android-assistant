package com.stark.jarvis.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisScreenSanitizerTest {
    @Test fun redactsCpfEmailAndPhone() {
        val (safe, changed) = JarvisScreenSanitizer.redactSensitiveText(
            "CPF 123.456.789-00, email teste@example.com, telefone (34) 99999-1234"
        )
        assertTrue(changed)
        assertFalse(safe.contains("123.456.789-00"))
        assertFalse(safe.contains("teste@example.com"))
        assertFalse(safe.contains("99999-1234"))
    }

    @Test fun blocksKnownFinancialAppsButNotSimilarPackageNames() {
        assertTrue(JarvisScreenSanitizer.isBlockedPackage("com.nubank"))
        assertTrue(JarvisScreenSanitizer.isBlockedPackage("com.nubank.feature"))
        assertTrue(JarvisScreenSanitizer.isBlockedPackage("br.com.intermedium"))
        assertFalse(JarvisScreenSanitizer.isBlockedPackage("com.nubankish.demo"))
    }

    @Test fun redactsCnpjAndLongCardLikeNumbers() {
        val (safe, changed) = JarvisScreenSanitizer.redactSensitiveText("CNPJ 12.345.678/0001-90 cartão 4111 1111 1111 1111")
        assertTrue(changed)
        assertFalse(safe.contains("12.345.678/0001-90"))
        assertFalse(safe.contains("4111 1111 1111 1111"))
    }

    @Test fun leavesOrdinaryTextUntouched() {
        val original = "Abrir configurações do aplicativo"
        val (safe, changed) = JarvisScreenSanitizer.redactSensitiveText(original)
        assertEquals(original, safe)
        assertFalse(changed)
    }
}
