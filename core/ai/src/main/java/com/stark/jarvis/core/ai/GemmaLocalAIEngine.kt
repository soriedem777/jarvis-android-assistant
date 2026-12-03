package com.stark.jarvis.core.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
    @Volatile private var importInProgress = false
    private val inferenceMutex = Mutex()

    init { refreshModelStatus() }

    /** Reavalia o arquivo no caminho canônico usado pelo importador e pelo MediaPipe. */
    @Synchronized
    fun refreshModelStatus(): ModelStatus {
        val file = getModelFile()
        currentStatus = when {
            !file.exists() -> ModelStatus.NotInstalled
            !file.isFile -> ModelStatus.Error("O destino existe, mas não é um arquivo regular: ${file.absolutePath}")
            file.length() <= MIN_MODEL_BYTES -> ModelStatus.Error("O arquivo existe, mas está incompleto (${file.length()} bytes).")
            else -> ModelStatus.Ready
        }
        return currentStatus
    }

    /** Diagnóstico local: mostra o caminho exato e o estado real da cópia, sem ler o conteúdo do modelo. */
    fun getModelFileDiagnostics(): String {
        val file = getModelFile()
        val parent = file.parentFile
        val temp = File(parent, file.name + ".importing")
        val backup = File(parent, file.name + ".previous")
        return "Destino esperado: ${file.absolutePath}\\n" +
            "Diretório existe: ${parent?.isDirectory == true}\\n" +
            "Diretório gravável: ${parent?.canWrite() == true}\\n" +
            "Arquivo existe: ${file.exists()}\\n" +
            "É arquivo regular: ${file.isFile}\\n" +
            "Tamanho final: ${if (file.isFile) file.length() else 0L} bytes\\n" +
            "Temporário pendente: ${temp.exists()} (${if (temp.exists()) temp.length() else 0L} bytes)\\n" +
            "Backup anterior: ${backup.exists()}\\n" +
            "Carregado na RAM: ${llmInference != null}\\n" +
            "Status: ${statusDescription(currentStatus)}"
    }

    private fun statusDescription(status: ModelStatus): String = when (status) {
        ModelStatus.Ready -> "Arquivo presente; carregamento ainda não necessariamente testado"
        ModelStatus.Loaded -> "Modelo carregado na memória"
        ModelStatus.Downloading -> "Download do modelo em andamento"
        ModelStatus.Loading -> "Carregando"
        ModelStatus.NotInstalled -> "Arquivo ausente"
        is ModelStatus.Error -> "Erro: ${status.message}"
    }
    fun getModelFile(): File {
        val dir = File(context.filesDir, "models/gemma")
        if (!dir.isDirectory) dir.mkdirs()
        val target = File(dir, config.modelType.fileName)
        val privateRoot = context.filesDir.canonicalFile
        val canonicalTarget = target.canonicalFile
        if (!canonicalTarget.path.startsWith(privateRoot.path + File.separator)) {
            throw SecurityException("O destino do modelo saiu do armazenamento privado do JARVIS.")
        }
        return canonicalTarget
    }

    @Synchronized override fun loadIntoRam(): Boolean {
        if (importInProgress) {
            currentStatus = ModelStatus.Loading
            return false
        }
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
        refreshModelStatus()
    }

    override suspend fun processIntent(userPrompt: String, screenContext: String?, persistentMemories: List<String>): IntentResponse =
        inferenceMutex.withLock {
          withContext(Dispatchers.Default) {
            val start = System.currentTimeMillis()
            if (llmInference == null && !loadIntoRam()) {
                val explanation = when (val status = currentStatus) {
                    ModelStatus.NotInstalled -> "O arquivo ${config.modelType.fileName} não foi encontrado no armazenamento privado do JARVIS. Importe-o pela Central de Permissões."
                    ModelStatus.Downloading -> "O modelo ainda está sendo importado ou baixado. Tente novamente em instantes."
                    ModelStatus.Loading -> "O Gemma ainda está sendo carregado. Tente novamente em instantes."
                    ModelStatus.Loaded -> "O Gemma já está carregado na memória, mas a inferência não pôde ser iniciada. Tente novamente."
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
            var backupCreated = false
            val target = try { getModelFile() } catch (error: Exception) {
                currentStatus = ModelStatus.Error(error.message ?: "Diretório privado indisponível")
                return@withContext Result.failure(error)
            }
            val parent = target.parentFile ?: return@withContext Result.failure(
                IllegalStateException("O diretório de destino do Gemma não existe.")
            )
            val temp = File(parent, target.name + ".importing")
            val backup = File(parent, target.name + ".previous")
            importInProgress = true
            try {
                if (!parent.isDirectory || !parent.canWrite()) {
                    throw IllegalStateException("O diretório privado não permite gravação: ${parent.absolutePath}")
                }
                synchronized(this@GemmaLocalAIEngine) {
                    runCatching { llmInference?.close() }
                    llmInference = null
                    currentStatus = ModelStatus.Loading
                }

                val expectedSourceSize = querySourceSize(uri)
                if (expectedSourceSize != null && expectedSourceSize > MAX_MODEL_BYTES) {
                    throw IllegalArgumentException("O arquivo selecionado excede o limite de 4 GB.")
                }
                temp.delete()
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("O Android não conseguiu abrir o arquivo selecionado. Escolha novamente pelo seletor de arquivos.")
                var total = 0L
                input.use { source ->
                    FileOutputStream(temp, false).use { output ->
                        val buffer = ByteArray(1024 * 1024)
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
                        output.flush()
                        output.fd.sync()
                    }
                }

                if (total <= MIN_MODEL_BYTES) {
                    throw IllegalArgumentException("O arquivo selecionado está vazio ou é pequeno demais para um modelo Gemma: $total bytes.")
                }
                if (expectedSourceSize != null && expectedSourceSize > 0L && expectedSourceSize != total) {
                    throw IllegalStateException("A cópia foi interrompida ou alterada: origem=$expectedSourceSize bytes, cópia=$total bytes.")
                }
                if (!temp.isFile || temp.length() != total) {
                    throw IllegalStateException("A verificação da cópia temporária falhou: esperado=$total bytes, gravado=${if (temp.exists()) temp.length() else 0L} bytes.")
                }

                if (backup.exists() && !backup.delete()) {
                    throw IllegalStateException("Não foi possível limpar o backup temporário anterior.")
                }
                if (target.exists()) {
                    if (!target.renameTo(backup)) {
                        throw IllegalStateException("Não foi possível preservar o modelo anterior antes da substituição.")
                    }
                    backupCreated = true
                }
                if (!temp.renameTo(target)) {
                    throw IllegalStateException("A cópia foi concluída, mas o Android não conseguiu mover o modelo para o destino privado: ${target.absolutePath}")
                }
                if (!target.isFile || target.length() != total) {
                    target.delete()
                    throw IllegalStateException("O arquivo no destino privado não passou na verificação final de tamanho.")
                }
                if (backupCreated) backup.delete()
                currentStatus = ModelStatus.Ready
                Result.success(total)
            } catch (error: Exception) {
                runCatching { temp.delete() }
                if (!target.exists() && backupCreated && backup.exists()) {
                    runCatching { backup.renameTo(target) }
                }
                currentStatus = when {
                    target.isFile && target.length() > MIN_MODEL_BYTES -> ModelStatus.Ready
                    else -> ModelStatus.Error(error.message ?: "Falha ao importar Gemma")
                }
                Result.failure(error)
            } finally {
                importInProgress = false
            }
        }
    }

    private fun querySourceSize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
            } else null
        }
    }.getOrNull()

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
