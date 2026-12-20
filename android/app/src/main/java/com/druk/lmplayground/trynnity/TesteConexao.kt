package com.druk.lmplayground.trynnity

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Testa se a chave de API funciona, pedindo a lista de modelos ao provedor. Não gasta créditos. */
object TesteConexao {
    private val cliente = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun testar(provedor: ProvedorIa, chave: String): String = withContext(Dispatchers.IO) {
        val pedido = when (provedor) {
            ProvedorIa.OPENAI -> Request.Builder()
                .url("https://api.openai.com/v1/models")
                .header("Authorization", "Bearer ${chave.trim()}")
                .build()
            ProvedorIa.GEMINI -> Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models")
                .header("x-goog-api-key", chave.trim())
                .build()
        }
        try {
            cliente.newCall(pedido).execute().use { resposta ->
                when (resposta.code) {
                    200 -> "Conectado. A chave funciona."
                    400, 401, 403 -> "A chave foi recusada pelo provedor. Confira se copiou certo."
                    429 -> "A chave funciona, mas o limite de uso foi atingido agora."
                    else -> "O provedor respondeu com erro ${resposta.code}. Tente de novo mais tarde."
                }
            }
        } catch (e: IOException) {
            "Sem conexão com o provedor. Verifique a internet."
        }
    }
}
