package com.stark.jarvis.core.security

import org.junit.Assert.*
import org.junit.Test

class JarvisDataProtectionPolicyTest {
    @Test fun redactsCpfEmailAndPhoneFromScreenText() {
        val result = JarvisDataProtectionPolicy.sanitizeVisibleText(
            "CPF 123.456.789-00 email teste@example.com telefone (34) 99999-1234"
        )
        assertFalse(result.contains("123.456.789-00"))
        assertFalse(result.contains("teste@example.com"))
        assertFalse(result.contains("99999-1234"))
        assertTrue(result.contains("[DADO SENSÍVEL OCULTADO]"))
    }

    @Test fun redactsBearerAndSecretAssignments() {
        val result = JarvisDataProtectionPolicy.sanitizeVisibleText(
            "Authorization: Bearer abc.def.ghi api_key=super-secret"
        )
        assertFalse(result.contains("abc.def.ghi"))
        assertFalse(result.contains("super-secret"))
    }

    @Test fun blocksProtectedFieldLabels() {
        assertTrue(JarvisDataProtectionPolicy.isProtectedInput("com.example", "Senha", null))
        assertTrue(JarvisDataProtectionPolicy.isProtectedInput("com.example", null, "Código de verificação"))
        assertFalse(JarvisDataProtectionPolicy.isProtectedInput("com.example", "Nome completo", null))
    }

    @Test fun memoryRequiresExplicitIntent() {
        assertNotNull(JarvisDataProtectionPolicy.memoryRejectionReason("Preferência", "Gosta de respostas curtas", false))
        assertNull(JarvisDataProtectionPolicy.memoryRejectionReason("Preferência", "Gosta de respostas curtas", true))
    }

    @Test fun memoryRejectsCredentialsAndIdentifiers() {
        assertNotNull(JarvisDataProtectionPolicy.memoryRejectionReason("Conta", "CPF 123.456.789-00", true))
        assertNotNull(JarvisDataProtectionPolicy.memoryRejectionReason("Acesso", "senha=abc123", true))
        assertNotNull(JarvisDataProtectionPolicy.memoryRejectionReason("Contato", "teste@example.com", true))
    }
}
