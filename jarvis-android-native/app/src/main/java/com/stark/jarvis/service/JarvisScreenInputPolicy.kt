package com.stark.jarvis.service

/** Fail-closed policy for credential and payment fields, independent of model output. */
object JarvisScreenInputPolicy {
    private val protectedFieldLabels = Regex(
        "(?i)\\b(password|passcode|senha|pin|otp|cvv|cvc|c[oó]digo de acesso|c[oó]digo de verifica[cç][aã]o|c[oó]digo de seguran[cç]a|verification code|security code|access code|token|api key|chave privada|secret key|n[uú]mero do cart[aã]o|card number|dados do cart[aã]o|validade do cart[aã]o|card expiry|chave pix|pix|conta banc[aá]ria|ag[eê]ncia banc[aá]ria|dados banc[aá]rios|bank account|payment details)\\b"
    )
    private val secretPayloadPatterns = listOf(
        Regex("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{12,}"),
        Regex("(?i)\\b(api[_ -]?key|access[_ -]?token|refresh[_ -]?token|secret)\\s*[:=]\\s*\\S+")
    )

    fun isAllowed(targetIsPassword: Boolean, targetText: String, targetDescription: String, value: String): Boolean {
        if (targetIsPassword || value.isBlank() || value.length > 4000) return false
        val label = "$targetText $targetDescription"
        if (protectedFieldLabels.containsMatchIn(label)) return false
        if (secretPayloadPatterns.any { it.containsMatchIn(value) }) return false
        return true
    }
}
