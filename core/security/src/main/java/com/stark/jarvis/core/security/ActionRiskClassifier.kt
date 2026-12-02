package com.stark.jarvis.core.security

import java.text.Normalizer
import java.util.Locale

/** Deterministic safety layer; model-provided risk labels are never accepted as authoritative. */
object ActionRiskClassifier {
    private val financial = listOf(
        "pagar", "pagamento", "pix", "transferir", "transferencia", "comprar", "compra",
        "assinar", "doar", "enviar dinheiro", "cartao", "banco", "bank", "nubank",
        "inter", "itau", "bradesco", "santander", "paypal", "wallet", "boleto",
        "saque", "deposito", "investir", "saldo", "fatura", "cobrar"
    )
    private val destructive = listOf(
        "excluir", "apagar", "deletar", "formatar", "desinstalar", "limpar tudo",
        "restaurar padrao", "resetar", "esvaziar lixeira", "excluir conta"
    )
    private val communication = listOf(
        "enviar mensagem", "enviar sms", "mandar mensagem", "publicar", "postar",
        "enviar email", "enviar e-mail", "ligar", "fazer chamada", "whatsapp",
        "telegram", "signal", "gmail", "outlook", "sms"
    )
    private val settings = listOf(
        "ativar", "desativar", "alterar configuracao", "mudar senha", "permissao",
        "wifi", "bluetooth", "modo aviao", "localizacao"
    )

    fun classify(action: String, target: String = ""): ActionRiskLevel {
        val text = normalize("$action $target")
        return when {
            containsAny(text, financial) || containsAny(text, destructive) ->
                ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE
            containsAny(text, communication) -> ActionRiskLevel.COMMUNICATION
            containsAny(text, settings) -> ActionRiskLevel.SYSTEM_SETTING
            else -> ActionRiskLevel.READ_ONLY
        }
    }

    /** Until the policy is mature, every tool that changes state requires confirmation. */
    fun requiresConfirmation(actionType: String, risk: ActionRiskLevel): Boolean =
        actionType !in setOf("read_screen", "get_screen") || risk != ActionRiskLevel.READ_ONLY

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)

    private fun containsAny(text: String, terms: List<String>): Boolean = terms.any { term ->
        Regex("(^|[^a-z0-9])${Regex.escape(term)}([^a-z0-9]|$)").containsMatchIn(text)
    }
}
