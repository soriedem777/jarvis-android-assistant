package com.stark.jarvis.core.ai

import android.content.Context
import android.net.Uri
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream

class GemmaLocalAIEngine(private val context: Context, val config: GemmaModelConfig = GemmaModelConfig()) : AIEngine {
    override val engineName = "Gemma 2B Local On-Device (MediaPipe GenAI)"
    override val isLocalExecution = true
    @Volatile private var llmInference: LlmInference? = null
    private val contextManager = GemmaContextManager(config)
    @Volatile override var currentStatus: ModelStatus = ModelStatus.NotInstalled
        private set
    override val isQuantizedModelLoaded: Boolean get() = llmInference != null
    @Volatile private var lastLatencyMs = 0L
    private val inferenceMutex = Mutex()

    init { checkModelInstallation() }
    private fun checkModelInstallation() {
        val f = getModelFile()
        currentStatus = if (f.isFile && f.length() > 1024 * 1024) ModelStatus.Ready else ModelStatus.NotInstalled
    }
    fun getModelFile(): File {
        val dir = File(context.filesDir, "models/gemma")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, config.modelType.fileName)
    }

    @Synchronized override fun loadIntoRam(): Boolean {
        if (llmInference != null) return true
        val file = getModelFile()
        if (!file.isFile || file.length() <= 1024 * 1024) { currentStatus = ModelStatus.NotInstalled; return false }
        currentStatus = ModelStatus.Loading
        return try {
            val options = LlmInference.LlmInferenceOptions.builder().setModelPath(file.absolutePath)
                .setMaxTokens(config.maxTokens).setResultListener { _, _ -> }.build()
            llmInference = LlmInference.createFromOptions(context, options)
            currentStatus = ModelStatus.Ready
            true
        } catch (e: Exception) {
            currentStatus = ModelStatus.Error(e.message ?: "Erro ao carregar Gemma")
            false
        }
    }

    @Synchronized override fun unloadFromRam() {
        runCatching { llmInference?.close() }
        llmInference = null
        currentStatus = if (getModelFile().isFile) ModelStatus.Ready else ModelStatus.NotInstalled
    }

    override suspend fun processIntent(userPrompt: String, screenContext: String?, persistentMemories: List<String>): IntentResponse =
        inferenceMutex.withLock {
          withContext(Dispatchers.Default) {
            val start = System.currentTimeMillis()
            if (llmInference == null && !loadIntoRam()) return@withContext IntentResponse(
                replyText = "O modelo Gemma 2B ainda não está instalado. Coloque ${config.modelType.fileName} na pasta privada de modelos do JARVIS para habilitar a inteligência local.",
                confidence = 0f, executionTimeMs = System.currentTimeMillis() - start)
            val safeScreen = screenContext?.take(12_000)
            val prompt = contextManager.buildGemmaPrompt(userPrompt, safeScreen, persistentMemories.take(8))
            val response = try {
                synchronized(this@GemmaLocalAIEngine) {
                    llmInference?.generateResponse(prompt)?.take(12_000)
                        ?: "Não foi possível obter resposta do Gemma."
                }
            } catch (e: Exception) {
                currentStatus = ModelStatus.Error(e.message ?: "Falha de inferência")
                "O processamento local encontrou uma falha: ${e.message ?: "erro desconhecido"}."
            }
            val elapsed = System.currentTimeMillis() - start
            lastLatencyMs = elapsed
            contextManager.recordTurn(userPrompt, response)
            IntentResponse(replyText = response, executionTimeMs = elapsed)
          }
        }

    override fun streamReply(prompt: String): Flow<String> = flow {
        val result = processIntent(prompt)
        // MediaPipe's current API in this project exposes complete responses, not token streaming.
        emit(result.replyText)
    }


    /**
     * Imports a user-selected .bin model into the app-private directory.
     * The source is selected through Android's document picker; no broad storage permission is used.
     */
    suspend fun importModel(uri: Uri): Result<Long> = inferenceMutex.withLock {
        withContext(Dispatchers.IO) {
            val target = getModelFile()
            val temp = File(target.parentFile, target.name + ".importing")
            val backup = File(target.parentFile, target.name + ".previous")
            try {
                synchronized(this@GemmaLocalAIEngine) {
                    runCatching { llmInference?.close() }
                    llmInference = null
                    currentStatus = ModelStatus.Loading
                }
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("O Android não conseguiu abrir o arquivo selecionado.")
                var total = 0L
                input.use { source ->
                    FileOutputStream(temp).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = source.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            total += count
                            if (total > MAX_MODEL_BYTES) {
                                throw IllegalArgumentException("O arquivo excede o limite de 4 GB.")
                            }
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                }
                if (total <= MIN_MODEL_BYTES) {
                    throw IllegalArgumentException("O arquivo selecionado está vazio ou é pequeno demais para um modelo Gemma.")
                }
                if (backup.exists()) backup.delete()
                if (target.exists() && !target.renameTo(backup)) {
                    throw IllegalStateException("Não foi possível preservar a versão anterior do modelo.")
                }
                if (!temp.renameTo(target)) {
                    if (backup.exists()) backup.renameTo(target)
                    throw IllegalStateException("Não foi possível instalar o arquivo na pasta privada do JARVIS.")
                }
                backup.delete()
                currentStatus = ModelStatus.Ready
                Result.success(total)
            } catch (error: Exception) {
                temp.delete()
                if (!target.exists() && backup.exists()) backup.renameTo(target)
                currentStatus = if (target.isFile && target.length() > MIN_MODEL_BYTES) ModelStatus.Ready
                    else ModelStatus.Error(error.message ?: "Falha ao importar Gemma")
                Result.failure(error)
            }
        }
    }

    companion object {
        private const val MIN_MODEL_BYTES = 1L * 1024L * 1024L
        private const val MAX_MODEL_BYTES = 4L * 1024L * 1024L * 1024L
    }

    override fun getDiagnostics(): EngineDiagnostics {
        val runtime = Runtime.getRuntime()
        val usedKb = (runtime.totalMemory() - runtime.freeMemory()) / 1024
        return EngineDiagnostics(engineName, true, false, usedKb, lastLatencyMs,
            "Gemma 2B Int4 via MediaPipe; aceleração não confirmada; memória estimada é do processo inteiro")
    }
}
