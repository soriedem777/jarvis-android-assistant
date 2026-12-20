package com.druk.lmplayground.trynnity

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Uma coisa que o usuário pediu para a Trynnity lembrar. */
data class Lembranca(val texto: String, val criadaEm: Long)

/**
 * Memória da Trynnity, guardada só neste celular (arquivo privado do app).
 * Ela só guarda o que o usuário pede ("lembre que…", "sempre que…") e
 * o usuário vê, apaga um por um ou apaga tudo nas Configurações.
 */
object MemoriaTrynnity {
    private const val ARQUIVO = "trynnity_memoria.json"
    private const val MAXIMO = 60
    private var carregada = false
    val itens = mutableStateListOf<Lembranca>()

    private val tagLembrar = Regex("\\[\\[\\s*LEMBRAR\\s*:\\s*(.+?)\\s*]]", RegexOption.IGNORE_CASE)
    private val tagEsquecer = Regex("\\[\\[\\s*ESQUECER\\s*:\\s*(.+?)\\s*]]", RegexOption.IGNORE_CASE)
    // Números longos (cartão, conta, documento) nunca são guardados.
    private val numeroSensivel = Regex("\\d[\\d .\\-/]{7,}\\d")

    fun carregar(context: Context) {
        if (carregada) return
        carregada = true
        itens.clear()
        runCatching {
            val f = File(context.filesDir, ARQUIVO)
            if (f.exists()) {
                val arr = JSONArray(f.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    itens += Lembranca(o.optString("texto"), o.optLong("criadaEm"))
                }
            }
        }
    }

    private fun salvar(context: Context) {
        val arr = JSONArray()
        itens.forEach { arr.put(JSONObject().put("texto", it.texto).put("criadaEm", it.criadaEm)) }
        runCatching { File(context.filesDir, ARQUIVO).writeText(arr.toString()) }
    }

    fun adicionar(context: Context, texto: String): Boolean {
        carregar(context)
        val t = texto.trim().trimEnd('.').take(200)
        if (t.length < 3 || numeroSensivel.containsMatchIn(t)) return false
        if (itens.any { it.texto.equals(t, ignoreCase = true) }) return false
        itens += Lembranca(t, System.currentTimeMillis())
        while (itens.size > MAXIMO) itens.removeAt(0)
        salvar(context)
        return true
    }

    fun remover(context: Context, item: Lembranca) {
        itens.remove(item)
        salvar(context)
    }

    fun apagarTudo(context: Context) {
        itens.clear()
        salvar(context)
    }

    /** Trecho do prompt com a memória e a regra de como guardar algo novo. */
    fun paraPrompt(context: Context): String {
        if (!TrynnityConfig.usarMemoria.value) return ""
        carregar(context)
        val sb = StringBuilder("\n\nMEMÓRIA: ")
        if (itens.isEmpty()) {
            sb.append("ainda vazia.")
        } else {
            sb.append("o usuário pediu para você lembrar disto (use quando fizer sentido, sem repetir à toa):")
            itens.forEach { sb.append("\n- ").append(it.texto) }
        }
        sb.append("\nQuando o usuário pedir para você lembrar, guardar ou fazer algo sempre (ex.: 'lembre que…', 'sempre que…', 'meu time é…'), ")
            .append("confirme em uma frase e escreva no final, numa linha só, [[LEMBRAR: o fato em uma frase curta]]. ")
            .append("Quando ele pedir para esquecer, escreva [[ESQUECER: palavras do fato]]. ")
            .append("Nunca guarde senhas, chaves, números de cartão, conta ou documentos. ")
            .append("Rotinas automáticas (ex.: 'sempre que eu acordar') ficam guardadas, mas ainda não rodam sozinhas: diga isso com honestidade.")
        return sb.toString()
    }

    /**
     * Lê as marcas [[LEMBRAR: …]] e [[ESQUECER: …]] da resposta, aplica na memória
     * e devolve o texto limpo + um aviso curto para o rodapé.
     */
    fun processar(context: Context, resposta: String): Pair<String, String?> {
        val avisos = mutableListOf<String>()
        if (TrynnityConfig.usarMemoria.value) {
            tagLembrar.findAll(resposta).forEach { m ->
                if (adicionar(context, m.groupValues[1])) avisos += "guardei na memória"
            }
            tagEsquecer.findAll(resposta).forEach { m ->
                val chave = m.groupValues[1].trim().lowercase()
                val alvo = itens.filter { it.texto.lowercase().contains(chave) || chave.contains(it.texto.lowercase()) }
                if (alvo.isNotEmpty()) {
                    alvo.forEach { itens.remove(it) }
                    salvar(context)
                    avisos += "apaguei da memória"
                }
            }
        }
        val limpo = resposta.replace(tagLembrar, "").replace(tagEsquecer, "").trim()
        return limpo to avisos.distinct().joinToString(" · ").ifBlank { null }
    }
}
