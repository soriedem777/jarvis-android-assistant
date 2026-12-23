package com.druk.lmplayground.trynnity

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class TipoAtividade { NUVEM, CELULAR, MEMORIA, FALHA, NOTICIAS, MAPA, AGENDA, ROTINA, WHATSAPP }

data class Atividade(val tipo: TipoAtividade, val texto: String, val quando: Long)

/** Registro do que a Trynnity fez de verdade (só neste celular, últimas 30). */
object Atividades {
    private const val ARQUIVO = "trynnity_atividades.json"
    private const val MAXIMO = 30
    private var carregado = false
    val itens = mutableStateListOf<Atividade>()

    fun carregar(context: Context) {
        if (carregado) return
        carregado = true
        runCatching {
            val f = File(context.filesDir, ARQUIVO)
            if (f.exists()) {
                val a = JSONArray(f.readText())
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    val tipo = runCatching { TipoAtividade.valueOf(o.getString("tipo")) }.getOrNull() ?: continue
                    itens += Atividade(tipo, o.optString("texto"), o.optLong("quando"))
                }
            }
        }
    }

    fun registrar(context: Context, tipo: TipoAtividade, texto: String) {
        carregar(context)
        val nova = Atividade(tipo, texto, System.currentTimeMillis())
        val salvar = {
            itens.add(0, nova)
            while (itens.size > MAXIMO) itens.removeAt(itens.lastIndex)
            val a = JSONArray()
            itens.forEach { a.put(JSONObject().put("tipo", it.tipo.name).put("texto", it.texto).put("quando", it.quando)) }
            runCatching { File(context.filesDir, ARQUIVO).writeText(a.toString()) }
        }
        // A lista é estado do Compose: altera na thread principal.
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) salvar()
        else android.os.Handler(android.os.Looper.getMainLooper()).post { salvar() }
    }

    fun haQuanto(quando: Long): String {
        val min = (System.currentTimeMillis() - quando) / 60_000
        return when {
            min < 1 -> "agora"
            min < 60 -> "há $min min"
            min < 1440 -> "há ${min / 60} h"
            else -> "há ${min / 1440} dia(s)"
        }
    }
}
