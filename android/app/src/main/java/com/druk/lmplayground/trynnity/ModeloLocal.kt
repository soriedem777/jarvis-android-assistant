package com.druk.lmplayground.trynnity

import android.content.Context
import android.util.Log
import com.druk.llamacpp.LlamaGenerationCallback
import com.druk.llamacpp.LlamaModel
import com.druk.llamacpp.LlamaProgressCallback
import com.druk.lmplayground.App
import com.druk.lmplayground.models.ChatTemplateOverrides
import com.druk.lmplayground.storage.ModelFile
import com.druk.lmplayground.storage.StoragePreferences
import com.druk.lmplayground.storage.StorageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Modelo local (offline) usado pela própria Trynnity: mesma conversa, mesmas
 * instruções em português e mesma voz do Modo Live.
 *
 * O modelo fica carregado enquanto está sendo usado e é liberado da memória
 * depois de alguns minutos parado, para não pesar no celular.
 */
object ModeloLocal {
    private const val TAG = "TrynnityLocal"
    private const val CONTEXTO = 2048
    private const val MAX_MENSAGENS = 6
    private const val LIBERAR_APOS_MS = 3 * 60_000L
    private const val LIMITE_MS = 150_000L

    private val trava = Mutex()
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var modelo: LlamaModel? = null
    private var arquivoCarregado: String? = null
    private var handle: StorageRepository.ModelFileHandle? = null
    private var liberar: Job? = null

    /** Arquivos .gguf de conversa (sem projetores de visão, voz ou embeddings). */
    fun modelosDeConversa(context: Context): List<ModelFile> {
        val repo = StorageRepository(context.applicationContext, StoragePreferences(context.applicationContext))
        return runCatching { repo.getModelFiles() }.getOrDefault(emptyList())
            .filter { f ->
                val n = f.name.lowercase()
                listOf("mmproj", "nemotron", "parakeet", "asr", "embed", "whisper").none { it in n }
            }
            .sortedBy { it.sizeBytes }
    }

    /** O escolhido nas configurações ou, se nenhum, o menor (mais rápido). */
    fun escolhido(context: Context): ModelFile? {
        TrynnityConfig.garantirCarregado(context)
        val lista = modelosDeConversa(context)
        val nome = TrynnityConfig.modeloLocal.value
        return lista.firstOrNull { it.name == nome } ?: lista.firstOrNull()
    }

    /** Responde com o modelo do celular. Lança ErroIa com o motivo em português. */
    suspend fun responder(context: Context, sistema: String, historico: List<MensagemIa>): Pair<String, String> {
        val app = context.applicationContext as? App ?: throw ErroIa("motor local indisponível")
        val arquivo = escolhido(context) ?: throw ErroIa("nenhum modelo baixado no celular")
        val ultima = historico.lastOrNull { it.papel == "user" }?.texto
            ?: throw ErroIa("nada para responder")
        liberar?.cancel()
        return try {
            withTimeout(LIMITE_MS) {
                trava.withLock {
                    withContext(Dispatchers.Default) {
                        val m = carregar(app, arquivo)
                        val sessao = m.createSession(CONTEXTO, 0.7f, 0.95f, 1.1f, 40, 0.05f, -1, 0, sistema)
                            ?: throw ErroIa("não consegui iniciar o modelo local")
                        try {
                            val (usuarios, respostas) = pares(historico.dropLast(1).takeLast(MAX_MENSAGENS))
                            if (usuarios.isNotEmpty()) {
                                sessao.replayHistory(usuarios.toTypedArray(), respostas.toTypedArray())
                            }
                            sessao.addMessage(ultima, false)
                            var texto = ""
                            sessao.generateAll(object : LlamaGenerationCallback {
                                override fun onFullResponse(response: String) { texto = response }
                            })
                            val limpo = limpar(texto)
                            if (limpo.isBlank()) throw ErroIa("o modelo local não respondeu")
                            limpo to arquivo.displayName
                        } finally {
                            runCatching { sessao.destroy() }
                        }
                    }
                }
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw ErroIa("o modelo local demorou demais")
        } finally {
            agendarLiberacao()
        }
    }

    private fun carregar(app: App, arquivo: ModelFile): LlamaModel {
        modelo?.let { if (arquivoCarregado == arquivo.name) return it }
        descarregar()
        val repo = StorageRepository(app, StoragePreferences(app))
        val h = repo.openModelFile(arquivo.name) ?: throw ErroIa("não consegui abrir ${arquivo.displayName}")
        try {
            val m = app.llamaCpp.loadModel(
                h.pfd,
                object : LlamaProgressCallback { override fun onProgress(progress: Float) {} },
                disableRepack = false,
                chatTemplateOverride = ChatTemplateOverrides.forModel(app, arquivo.name),
            )
            modelo = m
            arquivoCarregado = arquivo.name
            handle = h
            return m
        } catch (e: ErroIa) {
            h.close(); throw e
        } catch (e: Throwable) {
            h.close()
            Log.w(TAG, "Falha ao carregar ${arquivo.name}", e)
            throw ErroIa("não consegui carregar ${arquivo.displayName}")
        }
    }

    private fun descarregar() {
        runCatching { modelo?.unloadModel() }
        handle?.close()
        modelo = null
        handle = null
        arquivoCarregado = null
    }

    private fun agendarLiberacao() {
        liberar?.cancel()
        liberar = escopo.launch {
            delay(LIBERAR_APOS_MS)
            trava.withLock { descarregar() }
        }
    }

    /** Junta o histórico em pares pergunta/resposta, como o motor exige. */
    private fun pares(msgs: List<MensagemIa>): Pair<List<String>, List<String>> {
        val u = mutableListOf<String>()
        val a = mutableListOf<String>()
        var pendente: String? = null
        for (m in msgs) {
            if (m.papel == "user") {
                pendente = if (pendente == null) m.texto else pendente + "\n" + m.texto
            } else if (pendente != null) {
                u += pendente; a += m.texto; pendente = null
            }
        }
        return u to a
    }

    private fun limpar(bruto: String): String =
        bruto.replace(Regex("(?s)<think>.*?</think>"), "")
            .replace(Regex("(?s)<think>.*"), "")
            .trim()
}
