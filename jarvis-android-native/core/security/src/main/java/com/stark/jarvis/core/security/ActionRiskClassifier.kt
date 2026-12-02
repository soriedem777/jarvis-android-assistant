package com.stark.jarvis.core.security

import java.text.Normalizer
import java.util.Locale

/**
 * Classificador determinístico e conservador. O modelo nunca define o risco.
 * Usa ação, alvo, rótulos próximos e, somente como fallback, pacote do app.
 * A classificação não executa nem autoriza ações: AuthorizationManager continua obrigatório.
 */
object ActionRiskClassifier {
    private val financial = listOf(
        "pagar", "pagamento", "pix", "transferir", "transferencia", "comprar", "compra",
        "assinar", "doar", "enviar dinheiro", "cartao", "banco", "bank", "boleto", "saque",
        "deposito", "investir", "saldo", "fatura", "cobrar", "checkout", "purchase",
        "pay now", "buy now", "send money", "wire transfer", "bank transfer"
    )
    private val destructive = listOf(
        "excluir", "apagar", "deletar", "remover", "formatar", "desinstalar",
        "limpar tudo", "restaurar padrao", "resetar", "esvaziar lixeira", "excluir conta",
        "delete", "uninstall", "format storage", "empty trash", "empty bin", "factory reset", "wipe data"
    )
    private val security = listOf(
        "senha", "password", "passcode", "codigo de acesso", "autenticacao",
        "verificacao em duas etapas", "2fa", "login", "log in", "sign in", "logout", "log out",
        "sign out", "permissao", "permission", "grant access", "conceder acesso",
        "administrador do dispositivo", "device admin"
    )
    private val communication = listOf(
        "enviar mensagem", "enviar sms", "mandar mensagem", "publicar", "postar",
        "enviar email", "enviar e-mail", "enviar", "send", "submit", "publish",
        "compartilhar", "share", "post", "ligar", "fazer chamada", "call", "make a call"
    )
    private val settings = listOf(
        "ativar", "desativar", "alterar configuracao", "mudar configuracao", "wifi", "bluetooth",
        "modo aviao", "localizacao", "change setting", "turn on", "turn off", "disable", "enable"
    )
    // Só entram em jogo se o controle e os rótulos próximos não tiverem texto útil.
    private val bankPackageHints = listOf(
        "bank", "banco", "wallet", "payment", "pagamento", "pix", "fintech",
        "nubank", "inter", "itau", "bradesco", "santander", "paypal"
    )

    fun classify(
        action: String,
        target: String = "",
        nearbyLabels: Collection<String> = emptyList(),
        packageName: String = ""
    ): ActionRiskLevel {
        val selectedText = normalize("$action $target")
        val nearbyText = normalize(nearbyLabels.joinToString(" "))
        val combined = normalize("$selectedText $nearbyText")
        return when {
            containsAny(combined, financial) || containsAny(combined, destructive) ->
                ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE
            containsAny(combined, security) -> ActionRiskLevel.SYSTEM_SETTING
            containsAny(combined, communication) -> ActionRiskLevel.COMMUNICATION
            containsAny(combined, settings) -> ActionRiskLevel.SYSTEM_SETTING
            target.isBlank() && nearbyText.isBlank() && containsAny(normalize(packageName), bankPackageHints) ->
                ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE
            else -> ActionRiskLevel.READ_ONLY
        }
    }

    /** Toda ferramenta que altera estado continua exigindo aprovação explícita. */
    fun requiresConfirmation(actionType: String, risk: ActionRiskLevel): Boolean =
        actionType !in setOf("read_screen", "get_screen") || risk != ActionRiskLevel.READ_ONLY

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    /** Correspondência por palavra inteira evita falsos positivos como "border" conter "order". */
    private fun containsAny(text: String, terms: List<String>): Boolean = terms.any { term ->
        val normalizedTerm = normalize(term)
        normalizedTerm.isNotBlank() && Regex("(^|\\s)${Regex.escape(normalizedTerm)}(\\s|$)").containsMatchIn(text)
    }
}
