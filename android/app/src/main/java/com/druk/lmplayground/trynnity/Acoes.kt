package com.druk.lmplayground.trynnity

import android.content.Context
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Executa os pedidos que a IA escreve no fim da resposta:
 * [[AGENDA_CRIAR: {...}]], [[AGENDA_MUDAR: {...}]], [[AGENDA_APAGAR: {...}]], [[ROTINA_CRIAR: {...}]].
 * O app confere tudo antes de mexer na agenda; a IA não acessa nada sozinha.
 */
object Acoes {
    private val marca = Regex("\\[\\[\\s*(AGENDA_CRIAR|AGENDA_MUDAR|AGENDA_APAGAR|ROTINA_CRIAR)\\s*:\\s*(\\{.*?\\})\\s*]]", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val BR = Locale("pt", "BR")

    data class Resultado(val texto: String, val avisos: List<String>, val falhas: List<String>)

    fun processar(context: Context, resposta: String): Resultado {
        val avisos = mutableListOf<String>()
        val falhas = mutableListOf<String>()
        marca.findAll(resposta).forEach { m ->
            val tipo = m.groupValues[1].uppercase()
            try {
                val o = JSONObject(m.groupValues[2])
                when (tipo) {
                    "AGENDA_CRIAR" -> avisos += criar(context, o)
                    "AGENDA_MUDAR" -> avisos += mudar(context, o)
                    "AGENDA_APAGAR" -> {
                        val id = o.optLong("id", -1)
                        val antes = Agenda.buscar(context, id)
                        Agenda.apagar(context, id)
                        avisos += "apaguei da agenda: ${antes?.titulo ?: "compromisso"}"
                        Atividades.registrar(context, TipoAtividade.AGENDA, "Apagou da agenda: ${antes?.titulo ?: id}")
                    }
                    "ROTINA_CRIAR" -> avisos += criarRotina(context, o)
                }
            } catch (e: ErroIa) {
                falhas += e.motivo
            } catch (e: Exception) {
                falhas += "não entendi o pedido de ${if (tipo.startsWith("ROTINA")) "rotina" else "agenda"}"
            }
        }
        val limpo = resposta.replace(marca, "").trim()
        return Resultado(limpo, avisos, falhas)
    }

    private fun lerDataHora(s: String): Pair<Long, Boolean>? {
        val t = s.trim().replace('T', ' ')
        runCatching { return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { isLenient = false }.parse(t)!!.time to false }
        runCatching { return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(t)!!.time to true }
        return null
    }

    private fun criar(context: Context, o: JSONObject): String {
        val titulo = o.optString("titulo").trim().ifBlank { throw ErroIa("faltou o nome do compromisso") }
        val (inicio, soData) = lerDataHora(o.optString("inicio")) ?: throw ErroIa("faltou a data ou a hora do compromisso")
        val diaInteiro = o.optBoolean("dia_inteiro", false)
        if (soData && !diaInteiro) throw ErroIa("faltou a hora do compromisso")
        val fim = lerDataHora(o.optString("fim"))?.first?.takeIf { it > inicio } ?: (inicio + 3600_000L)
        val lembrar = if (o.has("lembrar_min")) o.optInt("lembrar_min", 30) else 30
        val id = Agenda.criar(context, titulo, inicio, fim, diaInteiro, o.optString("local"), lembrar)
        val desc = Agenda.buscar(context, id)?.let { Agenda.descrever(it) } ?: titulo
        Atividades.registrar(context, TipoAtividade.AGENDA, "Agendou: $titulo")
        return "na agenda: $desc"
    }

    private fun mudar(context: Context, o: JSONObject): String {
        val id = o.optLong("id", -1)
        if (id <= 0) throw ErroIa("não sei qual compromisso mudar")
        val inicio = o.optString("inicio").takeIf { it.isNotBlank() }?.let { lerDataHora(it)?.first ?: throw ErroIa("data ou hora inválida") }
        val fim = o.optString("fim").takeIf { it.isNotBlank() }?.let { lerDataHora(it)?.first }
        val titulo = o.optString("titulo").takeIf { it.isNotBlank() }
        val local = if (o.has("local")) o.optString("local") else null
        Agenda.alterar(context, id, titulo, inicio, fim, local)
        val desc = Agenda.buscar(context, id)?.let { Agenda.descrever(it) } ?: "compromisso"
        Atividades.registrar(context, TipoAtividade.AGENDA, "Alterou: ${titulo ?: desc}")
        return "agenda alterada: $desc"
    }

    private fun criarRotina(context: Context, o: JSONObject): String {
        val hora = o.optString("hora").trim().let { h ->
            if (h.isBlank()) "" else {
                val p = h.split(":")
                val hh = p.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 } ?: throw ErroIa("hora da rotina inválida")
                val mm = p.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0
                "%02d:%02d".format(hh, mm)
            }
        }
        val aoAbrir = o.optBoolean("ao_abrir", false)
        if (hora.isBlank() && !aoAbrir) throw ErroIa("faltou o horário da rotina")
        val dias = when (o.optString("dias").lowercase()) {
            "seg-sex", "dias úteis", "dias uteis" -> setOf(2, 3, 4, 5, 6)
            "fds", "fim de semana" -> setOf(1, 7)
            else -> (1..7).toSet()
        }
        val itens = o.optJSONArray("itens")?.let { a ->
            (0 until a.length()).mapNotNull { runCatching { ItemRotina.valueOf(a.getString(it).uppercase()) }.getOrNull() }.toSet()
        }.orEmpty().ifEmpty { setOf(ItemRotina.SAUDACAO, ItemRotina.AGENDA, ItemRotina.TEMPO) }
        val r = Rotina(
            System.currentTimeMillis(), o.optString("nome").ifBlank { "Rotina" }, hora, dias, aoAbrir,
            itens, o.optString("spotify").takeIf { it.contains("spotify") }.orEmpty(), true,
        )
        Rotinas.salvar(context, r)
        Atividades.registrar(context, TipoAtividade.ROTINA, "Criou a rotina ${r.nome}")
        return "rotina criada: ${r.nome} (${Rotinas.descreverGatilho(r)})"
    }

    /** Data de hoje para o prompt, com amanhã e os próximos dias da semana (ajuda a IA a acertar "sexta que vem"). */
    fun calendarioParaIa(): String {
        val f = SimpleDateFormat("EEEE dd/MM/yyyy", BR)
        val iso = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val c = Calendar.getInstance()
        val sb = StringBuilder("\nPRÓXIMOS DIAS (para calcular datas): ")
        repeat(8) { i ->
            if (i > 0) sb.append("; ")
            sb.append(if (i == 0) "hoje" else if (i == 1) "amanhã" else "").append(" ").append(f.format(Date(c.timeInMillis))).append(" = ").append(iso.format(Date(c.timeInMillis)))
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        return sb.toString()
    }
}
