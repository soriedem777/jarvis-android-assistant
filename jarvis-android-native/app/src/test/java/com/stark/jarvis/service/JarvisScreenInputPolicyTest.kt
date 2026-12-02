package com.stark.jarvis.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisScreenInputPolicyTest {
    @Test fun rejectsPasswordAndOtpFields() {
        assertFalse(JarvisScreenInputPolicy.isAllowed(true, "", "", "example"))
        assertFalse(JarvisScreenInputPolicy.isAllowed(false, "", "Código de verificação", "123456"))
        assertFalse(JarvisScreenInputPolicy.isAllowed(false, "", "Senha", "qualquer valor"))
    }

    @Test fun rejectsSecretPayloadsEvenOnOrdinaryFields() {
        assertFalse(JarvisScreenInputPolicy.isAllowed(false, "Observação", "", "Bearer abcdefghijklmnop"))
        assertFalse(JarvisScreenInputPolicy.isAllowed(false, "Observação", "", "api_key=abcdef1234567890"))
    }

    @Test fun rejectsPaymentFields() {
        assertFalse(JarvisScreenInputPolicy.isAllowed(false, "", "Número do cartão", "4111111111111111"))
        assertFalse(JarvisScreenInputPolicy.isAllowed(false, "", "Chave PIX", "123456789"))
    }

    @Test fun allowsOrdinaryTextInOrdinaryFields() {
        assertTrue(JarvisScreenInputPolicy.isAllowed(false, "Nome", "Seu nome", "Jeff"))
    }
}
