package com.stark.jarvis.core.security

/**
 * Pure Kotlin, fail-closed data protection shared by screen automation and local memory.
 * This is a conservative heuristic, not a substitute for Android's password-field metadata.
 */
object JarvisDataProtectionPolicy {
    private const val REDACTED = "[DADO SENSÍVEL OCULTADO]"

    private val cpf = Regex("""(?<!\d)\d{3}\.?\d{3}\.?\d{3}-?\d{2}(?!\d)""")
    private val cnpj = Regex("""(?<!\d)\d{2}\.?\d{3}\.?\d{3}/?\d{4}-?\d{2}(?!\d)""")
    private val email = Regex("""(?i)(?<![\w.+-])[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}(?![\w.-])""")
    private val phone = Regex("""(?<!\d)(?:\+?55[\s-]?)?(?:\(?\d{2}\)?[\s-]?)?(?:9?\d{4})[\s-]?\d{4}(?!\d)""")
    private val cardNumber = Regex("""(?<!\d)(?:\d[ -]?){13,19}(?!\d)""")
    private val bearer = Regex("""(?i)\bBearer\s+[A-Za-z0-9._~+/-]+=*""")
    private val secretAssignment = Regex(
        """(?i)\b(password|passwd|senha|token|api[_ -]?key|secret|chave privada|private key|cvv|cvc)\b\s*[:=]\s*["']?[^"'\s,;]+"""
    )

    private val protectedFieldLabel = Regex(
        """(?i)\b(senha|password|passwd|passcode|pin|puk|otp|2fa|mfa|código de (?:verificação|autenticação|segurança)|verification code|security code|token|api key|chave privada|private key|cvv|cvc|número do cartão|card number|validade do cartão|conta bancária|agência bancária|senha bancária|chave pix|código pix)\b"""
    )

    private val credentialContent = Regex(
        """(?i)\b(password|passwd|senha|bearer|api[_ -]?key|token de acesso|token|chave privada|private key|código 2fa|código de autenticação|cvv|cvc|recovery code|código de recuperação)\b"""
    )

    fun sanitizeVisibleText(value: String): String {
        if (value.isBlank()) return value
        var result = value
        result = bearer.replace(result, REDACTED)
        result = secretAssignment.replace(result, REDACTED)
        result = cnpj.replace(result, REDACTED)
        result = cpf.replace(result, REDACTED)
        result = email.replace(result, REDACTED)
        result = phone.replace(result, REDACTED)
        result = cardNumber.replace(result, REDACTED)
        return result.take(300)
    }

    fun isProtectedInput(packageName: String, fieldText: String?, contentDescription: String?): Boolean {
        val label = listOfNotNull(fieldText, contentDescription).joinToString(" ")
        return protectedFieldLabel.containsMatchIn(label)
    }

    fun containsSensitiveData(value: String): Boolean =
        bearer.containsMatchIn(value) ||
            secretAssignment.containsMatchIn(value) ||
            credentialContent.containsMatchIn(value) ||
            cpf.containsMatchIn(value) ||
            cnpj.containsMatchIn(value) ||
            email.containsMatchIn(value) ||
            phone.containsMatchIn(value) ||
            cardNumber.containsMatchIn(value)

    /**
     * The repository requires explicit user intent separately. This policy blocks
     * credentials and direct identifiers because there is no sensitive-memory review UI.
     */
    fun memoryRejectionReason(title: String, content: String, explicitUserRequest: Boolean): String? {
        if (!explicitUserRequest) return "A gravação exige solicitação explícita do usuário."
        if (title.isBlank() || content.isBlank()) return "Título e conteúdo não podem ficar vazios."
        if (title.length > 120 || content.length > 2000) return "A memória excede o limite permitido."
        if (containsSensitiveData(title) || containsSensitiveData(content)) {
            return "A memória contém credenciais ou dados pessoais identificáveis."
        }
        return null
    }
}
