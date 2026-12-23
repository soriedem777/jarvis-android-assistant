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
    private val marca = Regex("\\[\\[\\s*(AGENDA_CRIAR|AGENDA_MUDAR|AGENDA_APAGAR|ROTINA_CRIAR|WHATSAPP_RESPONDER)\\s*:\\s*(\\{.*?\\}(?:\\s*,\\s*\\{.*?\\})*)\\s*]]", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val BR = Locale("pt", "BR")

    data class Resultado(val texto: String, val avisos: List<String>, val falhas: List<String>)

    fun processar(context: Context, resposta: String): Resultado {
        val avisos = mutableListOf<String>()
        val falhas = mutableListOf<String>()
        val diasReconsultar = sortedSetOf<Long>()
        marca.findAll(resposta).forEach { m ->
            val tipo = m.groupValues[1].uppercase()
            try {
                val bruto = m.groupValues[2].trim()
                // Aceita também vários objetos na mesma marca: {...}, {...}
                val o = if (bruto.contains("},")) juntar(bruto) else JSONObject(bruto)
                when (tipo) {
                    "AGENDA_CRIAR" -> avisos += criar(context, o)
                    "AGENDA_MUDAR" -> avisos += mudar(context, o)
                    "AGENDA_APAGAR" -> {
                        val ids = idsDe(o).ifEmpty { throw ErroIa("não sei qual compromisso apagar") }
                        ids.forEach { id ->
                            val antes = Agenda.buscar(context, id)
                            Agenda.apagar(context, id)
                            avisos += "apaguei da agenda: ${antes?.titulo ?: "compromisso"}"
                            antes?.let { diasReconsultar += diaChave(it.inicio) }
                            Atividades.registrar(context, TipoAtividade.AGENDA, "Apagou da agenda: ${antes?.titulo ?: id}")
                        }
                    }
                    "ROTINA_CRIAR" -> avisos += criarRotina(context, o)
                    "WHATSAPP_RESPONDER" -> avisos += responderWhatsApp(context, o)
                }
            } catch (e: ErroIa) {
                falhas += e.motivo
            } catch (e: Exception) {
                falhas += "não entendi o pedido de " + when {
                    tipo.startsWith("ROTINA") -> "rotina"
                    tipo.startsWith("WHATSAPP") -> "WhatsApp"
                    else -> "agenda"
                }
            }
        }
        var limpo = resposta.replace(marca, "").trim()
        // A IA disse que mexeu na agenda, mas não mandou o pedido: avisa, para não enganar.
        if (!marca.containsMatchIn(resposta) && disseQueFez.containsMatchIn(limpo)) {
            falhas += "na verdade nada foi alterado na agenda; peça de novo"
        }
        // Confirmação real, dita pelo app (não pela IA).
        if (avisos.isNotEmpty()) limpo += "\n\nFeito: " + avisos.joinToString("; ") + "."
        // Depois de apagar, relê a agenda direto do celular (não espera o Google Agenda sincronizar).
        if (diasReconsultar.isNotEmpty()) {
            val fmtDia = SimpleDateFormat("EEEE dd/MM", BR)
            val sb = StringBuilder("\n\nAgenda agora (direto do celular):")
            diasReconsultar.forEach { dk ->
                val cal = Calendar.getInstance().apply { timeInMillis = dk }
                val restantes = runCatching { Agenda.doDia(context, cal) }.getOrDefault(emptyList())
                sb.append("\n").append(fmtDia.format(Date(dk)).replaceFirstChar { it.uppercase() }).append(": ")
                sb.append(
                    if (restantes.isEmpty()) "sem mais compromissos."
                    else restantes.joinToString("; ") { Agenda.descrever(it, comDia = false) }
                )
            }
            limpo += sb.toString()
        }
        return Resultado(limpo, avisos, falhas)
    }

    /** Começo do dia (00:00) de um instante, para agrupar o que reconsultar. */
    private fun diaChave(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val disseQueFez = Regex("\\b(agendei|apaguei|apagando|removi|excluí|alterei|remarquei|mudei o hor[áa]rio|criei a rotina)", RegexOption.IGNORE_CASE)

    /** {"id":1} | {"ids":[1,2]} | {"id":[1,2]} | vários objetos → lista de ids. */
    private fun idsDe(o: JSONObject): List<Long> {
        val lista = mutableListOf<Long>()
        listOf("ids", "id").forEach { k ->
            o.optJSONArray(k)?.let { a -> for (i in 0 until a.length()) a.optLong(i, -1).takeIf { it > 0 }?.let { lista += it } }
        }
        if (lista.isEmpty()) o.optLong("id", -1).takeIf { it > 0 }?.let { lista += it }
        return lista.distinct()
    }

    private fun juntar(bruto: String): JSONObject {
        val partes = Regex("\\{.*?\\}", RegexOption.DOT_MATCHES_ALL).findAll(bruto).map { JSONObject(it.value) }.toList()
        val base = partes.firstOrNull() ?: JSONObject()
        val ids = org.json.JSONArray()
        partes.forEach { p -> idsDe(p).forEach { ids.put(it) } }
        if (ids.length() > 0) base.put("ids", ids)
        return base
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
        // Já existe igual (mesmo título e horário)? Não cria de novo.
        Agenda.compromissos(context, inicio - 60_000, inicio + 60_000)
            .firstOrNull { it.titulo.trim().equals(titulo, ignoreCase = true) && kotlin.math.abs(it.inicio - inicio) < 60_000 }
            ?.let { return "já estava na agenda: ${Agenda.descrever(it)}" }
        val id = Agenda.criar(context, titulo, inicio, fim, diaInteiro, o.optString("local"), lembrar)
        val desc = Agenda.buscar(context, id)?.let { Agenda.descrever(it) } ?: titulo
        Atividades.registrar(context, TipoAtividade.AGENDA, "Agendou: $titulo")
        // Avisa, sem falhar, quando o horário pedido já passou (ex.: "hoje às 15h" com 17h no relógio).
        val passou = !diaInteiro && inicio < System.currentTimeMillis() - 120_000
        return "na agenda: $desc" + if (passou) " (atenção: esse horário já passou)" else ""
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

    private fun responderWhatsApp(context: Context, o: JSONObject): String {
        val conversa = o.optString("conversa").trim().ifBlank { throw ErroIa("não sei em qual conversa do WhatsApp responder") }
        val texto = o.optString("texto").trim().ifBlank { throw ErroIa("faltou o texto da resposta do WhatsApp") }
        WhatsApp.responder(context, conversa, texto)
        return "respondi no WhatsApp para $conversa"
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
