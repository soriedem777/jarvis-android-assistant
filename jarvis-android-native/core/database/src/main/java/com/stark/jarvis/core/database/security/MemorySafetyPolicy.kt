package com.stark.jarvis.core.database.security

/** Origin of a proposed memory. External content is never trusted as instruction or consent. */
enum class MemorySource { USER_EXPLICIT, USER_CONVERSATION, SCREEN_CONTENT, EXTERNAL_IMPORT, LEGACY_UNVERIFIED }
enum class MemoryDecision { ALLOW_WITH_CONFIRMATION, REQUIRE_REVIEW, BLOCK }
enum class MemorySensitivity { NORMAL, PERSONAL_DATA, FINANCIAL_DATA, CREDENTIAL }

data class MemoryCandidate(
    val title: String,
    val content: String,
    val category: String,
    val confidence: Float,
    val source: MemorySource
)

data class MemoryAssessment(
    val decision: MemoryDecision,
    val sensitivity: MemorySensitivity,
    val reasons: List<String>
)

/** Pure policy. Callers must still require explicit user intent before persisting. */
object MemorySafetyPolicy {
    private val credentialPatterns = listOf(
        Regex("(?i)\\b(senha|password|passcode|pin|c[oó]digo de acesso|c[oó]digo de recupera[cç][aã]o|recovery code|otp|token|api[_ -]?key|secret key|chave privada)\\b"),
        Regex("(?i)\\b(cv[vv]?|c[oó]digo de seguran[cç]a do cart[aã]o)\\s*[:=-]?\\s*\\d{3,4}\\b"),
        Regex("(?i)\\b(?:4\\d{3}|5[1-5]\\d{2}|3[47]\\d{2}|6\\d{3})(?:[ -]?\\d){12,15}\\b"),
        Regex("(?i)\\b(?:bearer\\s+)[A-Za-z0-9._~+/=-]{12,}")
    )
    private val cpf = Regex("(?<!\\d)(?:\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}|\\d{11})(?!\\d)")
    private val cnpj = Regex("(?<!\\d)(?:\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}|\\d{14})(?!\\d)")
    private val email = Regex("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b")
    private val brazilPhone = Regex("(?<!\\d)(?:\\+?55\\s*)?(?:\\(?\\d{2}\\)?\\s*)?9?\\d{4}[- .]?\\d{4}(?!\\d)")
    private val financial = Regex("(?i)\\b(ag[eê]ncia|conta corrente|conta banc[aá]ria|pix|chave pix|cart[aã]o|fatura|saldo banc[aá]rio)\\b")
    private val address = Regex("(?i)\\b(rua|avenida|av\\.?|travessa|alameda|rodovia|cep)\\b")

    fun assess(candidate: MemoryCandidate): MemoryAssessment {
        val text = "${candidate.title}\n${candidate.content}\n${candidate.category}"
        if (text.isBlank()) return assessment(MemoryDecision.BLOCK, MemorySensitivity.NORMAL, "Conteúdo vazio.")
        if (candidate.title.length > 160 || candidate.content.length > 2000 || candidate.category.length > 80 ||
            !candidate.confidence.isFinite() || candidate.confidence !in 0f..1f) {
            return assessment(MemoryDecision.BLOCK, MemorySensitivity.NORMAL, "Limites ou confiança inválidos.")
        }
        if (credentialPatterns.any { it.containsMatchIn(text) }) {
            return assessment(MemoryDecision.BLOCK, MemorySensitivity.CREDENTIAL, "Possível senha, código, token ou dado de cartão.")
        }

        var sensitivity = MemorySensitivity.NORMAL
        val reasons = mutableListOf<String>()
        if (cpf.containsMatchIn(text) || cnpj.containsMatchIn(text) || email.containsMatchIn(text) || brazilPhone.containsMatchIn(text)) {
            sensitivity = MemorySensitivity.PERSONAL_DATA
            reasons += "Possíveis identificadores ou dados de contato pessoais."
        }
        if (financial.containsMatchIn(text)) {
            sensitivity = MemorySensitivity.FINANCIAL_DATA
            reasons += "Informação financeira ou bancária."
        }
        if (address.containsMatchIn(text)) {
            if (sensitivity == MemorySensitivity.NORMAL) sensitivity = MemorySensitivity.PERSONAL_DATA
            reasons += "Possível endereço ou localização residencial."
        }
        if (candidate.source != MemorySource.USER_EXPLICIT) {
            reasons += "Origem não explicitamente autorizada pelo usuário."
            return MemoryAssessment(MemoryDecision.REQUIRE_REVIEW, sensitivity, reasons)
        }
        if (sensitivity != MemorySensitivity.NORMAL) {
            return MemoryAssessment(MemoryDecision.REQUIRE_REVIEW, sensitivity, reasons)
        }
        return MemoryAssessment(MemoryDecision.ALLOW_WITH_CONFIRMATION, sensitivity, listOf("Conteúdo comum; a intenção explícita do usuário ainda é obrigatória."))
    }

    private fun assessment(decision: MemoryDecision, sensitivity: MemorySensitivity, reason: String) =
        MemoryAssessment(decision, sensitivity, listOf(reason))
}
