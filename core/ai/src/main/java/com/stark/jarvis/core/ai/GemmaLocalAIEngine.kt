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
        val file = getModelFile()
        currentStatus = when {
            !file.exists() -> ModelStatus.NotInstalled
            !file.isFile -> ModelStatus.Error("O caminho do modelo existe, mas não é um arquivo regular: ${file.absolutePath}")
            file.length() <= MIN_MODEL_BYTES -> ModelStatus.Error("O arquivo existe, mas é pequeno demais (${file.length()} bytes). Esperado: um modelo maior que 1 MiB.")
            else -> ModelStatus.Ready
        }
    }

    /** Informações locais para diagnóstico; não expõe conteúdo do modelo. */
    fun getModelFileDiagnostics(): String {
        val file = getModelFile()
        return "Caminho: ${file.absolutePath}\n" +
            "Existe: ${file.exists()}\n" +
            "É arquivo: ${file.isFile}\n" +
            "Tamanho: ${if (file.exists()) file.length() else 0L} bytes\n" +
            "Carregado na RAM: ${llmInference != null}\n" +
            "Status: ${statusDescription(currentStatus)}"
    }

    private fun statusDescription(status: ModelStatus): String = when (status) {
        ModelStatus.Ready -> "Arquivo presente; carregamento ainda não necessariamente testado"
        ModelStatus.Loading -> "Carregando"
        ModelStatus.NotInstalled -> "Arquivo ausente"
        is ModelStatus.Error -> "Erro: ${status.message}"
    }
    fun getModelFile(): File {
        val dir = File(context.filesDir, "models/gemma")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, config.modelType.fileName)
    }

    @Synchronized override fun loadIntoRam(): Boolean {
        if (llmInference != null) {
            currentStatus = ModelStatus.Ready
            return true
        }
        val file = getModelFile()
        if (!file.exists()) {
            currentStatus = ModelStatus.NotInstalled
            return false
        }
        if (!file.isFile || file.length() <= MIN_MODEL_BYTES) {
            currentStatus = ModelStatus.Error(
                "Arquivo Gemma inválido ou incompleto. caminho=${file.absolutePath}; " +
                    "isFile=${file.isFile}; tamanho=${file.length()} bytes"
            )
            return false
        }
        currentStatus = ModelStatus.Loading
        return try {
            // CPU backend avoids the Qualcomm OpenCL loader that failed on this device
            // (undefined symbol: clSetPerfHintQCOM). GPU can be re-enabled only after
            // validating the device driver and a GPU-compatible model build.
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTokens(config.maxTokens)
                .setPreferredBackend(LlmInference.Backend.CPU)
                .setResultListener { _, _ -> }
                .build()
            llmInference = LlmInference.createFromOptions(context, options)
            currentStatus = ModelStatus.Ready
            true
        } catch (oom: OutOfMemoryError) {
            currentStatus = ModelStatus.Error(
                "Memória insuficiente para carregar o Gemma (${file.length()} bytes). " +
                    "Feche outros aplicativos e tente novamente. Detalhe: ${oom.message ?: "OutOfMemoryError"}"
            )
            false
        } catch (e: Exception) {
            currentStatus = ModelStatus.Error(
                "MediaPipe não conseguiu inicializar o modelo. " +
                    "Tipo=${e.javaClass.simpleName}; arquivo=${file.name}; " +
                    "tamanho=${file.length()} bytes; detalhe=${e.message ?: "sem mensagem"}"
            )
            false
        }
    }

    @Synchronized override fun unloadFromRam() {
        runCatching { llmInference?.close() }
        llmInference = null
        checkModelInstallation()
    }

    override suspend fun processIntent(userPrompt: String, screenContext: String?, persistentMemories: List<String>): IntentResponse =
        inferenceMutex.withLock {
          withContext(Dispatchers.Default) {
            val start = System.currentTimeMillis()
            if (llmInference == null && !loadIntoRam()) {
                val explanation = when (val status = currentStatus) {
                    ModelStatus.NotInstalled -> "O arquivo ${config.modelType.fileName} não foi encontrado no armazenamento privado do JARVIS. Importe-o pela Central de Permissões."
                    ModelStatus.Loading -> "O Gemma ainda está sendo carregado. Tente novamente em instantes."
                    ModelStatus.Ready -> "O arquivo Gemma existe, mas não foi possível concluir a inicialização. Consulte o diagnóstico do modelo."
                    is ModelStatus.Error -> "O arquivo Gemma foi encontrado, mas falhou ao carregar. ${status.message}"
                }
                return@withContext IntentResponse(
                    replyText = explanation,
                    confidence = 0f,
                    executionTimeMs = System.currentTimeMillis() - start
                )
            }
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
