package com.stark.jarvis.core.ai

import java.text.Normalizer
import java.util.Locale

/**
 * Conversational support cue for moments when the user explicitly says they are unwell.
 * It is evaluated only against the current message passed to GemmaContextManager.
 * It does not monitor the user, inspect sensors, create memories, or trigger actions.
 * This is a newly reconstructed protocol, not a recovered copy of the original wording.
 */
object CalmariaCareProtocol {
    enum class Level { SUPPORT, URGENT }

    private val supportPatterns = listOf(
        Regex("\\bestou mal\\b"), Regex("\\bto mal\\b"), Regex("\\bto ruim\\b"),
        Regex("\\bestou ruim\\b"), Regex("\\bnao estou bem\\b"), Regex("\\bnao to bem\\b"),
        Regex("\\bme sinto mal\\b"), Regex("\\bme sinto triste\\b"),
        Regex("\\btriste\\b"), Regex("\\bansioso(?:a)?\\b"), Regex("\\bansiedade\\b"),
        Regex("\\bangustiad[oa]\\b"), Regex("\\bsobrecarregad[oa]\\b"),
        Regex("\\bdesanimad[oa]\\b"), Regex("\\bsem forcas\\b"),
        Regex("\\bestou pra baixo\\b"), Regex("\\babatid[oa]\\b"),
        Regex("\\bpes sim[oa]\\b"), Regex("\\bme sinto sozinh[oa]\\b"),
        Regex("\\bdia esta pesado\\b"), Regex("\\bpreciso de ajuda\\b"),
        Regex("\\bpreciso de apoio\\b"), Regex("\\bpreciso conversar\\b"),
        Regex("\\bnao estou conseguindo lidar\\b"), Regex("\\bno meu limite\\b")
    )

    private val urgentPatterns = listOf(
        Regex("\\bquero me matar\\b"), Regex("\\bquero morrer\\b"),
        Regex("\\bnao quero mais viver\\b"), Regex("\\bpensando em suicid\\w*\\b"),
        Regex("\\bme machucar\\b"), Regex("\\bme ferir\\b"),
        Regex("\\bme cortar\\b"), Regex("\\bnao aguento mais viver\\b"),
        Regex("\\bposso fazer mal a mim mesmo\\b")
    )

    private val SUPPORT_GUIDANCE = """
PROTOCOLO CALMARIA — ACOLHIMENTO (reconstrução nova, não transcrição do código histórico):
O usuário sinalizou que pode estar passando por um momento difícil. Responda primeiro com presença verbal calma e respeito, sem dramatizar, minimizar, julgar, diagnosticar ou despejar conselhos. Não force a metáfora da fogueira; use-a somente se o usuário a trouxer ou se ela parecer claramente bem-vinda.
1. Reconheça o que ele disse em linguagem simples: “Sinto muito que esteja pesado agora. Podemos ir por partes.” Não afirme sentir emoções humanas.
2. Diminua a exigência: proponha apenas o próximo minuto. Se for confortável, convide-o a apoiar os pés no chão, soltar os ombros e fazer uma respiração natural, sem prender o ar nem forçar ritmo. Ele pode ignorar o exercício.
3. Ofereça um aterramento simples: notar três coisas que vê, duas sensações físicas e um som; não exigir que complete se não quiser.
4. Faça uma pergunta por vez, preferindo: “O que está pesando mais neste momento?” Escute antes de aconselhar. Se não quiser explicar, ajude a escolher uma ação pequena e concreta para os próximos dez minutos (água, sentar num lugar seguro, chamar alguém de confiança ou descansar).
5. Não transforme a conversa em dependência: incentive apoio de pessoas de confiança e ajuda profissional quando o sofrimento persistir ou atrapalhar a vida. Não prometa disponibilidade contínua.
6. Não salve automaticamente o conteúdo como memória, não notifique terceiros e não acione microfone, câmera, localização, acessibilidade ou qualquer ferramenta. Tudo permanece uma conversa iniciada pelo usuário.
""".trimIndent()

    private val URGENT_GUIDANCE = """
PROTOCOLO CALMARIA — SINAL DE RISCO IMEDIATO:
Trate a fala com seriedade, empatia e objetividade. Pergunte diretamente, sem julgamento, se a pessoa está em perigo agora, se já se feriu ou se tem um plano/meios para se ferir. Não deixe a resposta virar apenas um exercício de respiração.
Oriente a não ficar sozinho: aproximar-se agora de alguém de confiança, afastar-se de objetos ou meios que possam causar ferimento e procurar atendimento presencial urgente. No Brasil, em risco imediato, ligar para o SAMU 192 ou ir a uma UPA/pronto-socorro; o CVV atende pelo 188 para apoio emocional. Se estiver em outro país, usar o serviço local de emergência/crise. Se já houve ferimento ou ingestão de algo perigoso, buscar emergência imediatamente.
Não prometa sigilo absoluto, não tente resolver sozinho, não diagnostique e não acione contatos ou serviços automaticamente. Peça que a pessoa responda apenas se está em segurança neste momento.
""".trimIndent()

    fun levelFor(userMessage: String): Level? {
        val normalized = normalize(userMessage)
        return when {
            urgentPatterns.any { it.containsMatchIn(normalized) } -> Level.URGENT
            supportPatterns.any { it.containsMatchIn(normalized) } -> Level.SUPPORT
            else -> null
        }
    }

    fun reminderFor(userMessage: String): String? = when (levelFor(userMessage)) {
        Level.SUPPORT -> SUPPORT_GUIDANCE
        Level.URGENT -> URGENT_GUIDANCE
        null -> null
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
}
