package com.stark.jarvis.core.ai.tasks

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

enum class TaskStage {
    QUEUED,
    VALIDATING_PERMISSIONS,
    AWAITING_CONFIRMATION,
    READY,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class JarvisTaskStep(
    val stage: TaskStage,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class JarvisTaskRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetIntegration: String,
    val operation: String,
    val stage: TaskStage = TaskStage.QUEUED,
    val nonBlockingForLive: Boolean = true,
    val steps: List<JarvisTaskStep> = emptyList(),
    val resultSummary: String? = null,
    val errorDetail: String? = null
)

/**
 * Gerenciador de Tarefas assíncrono e desacoplado do canal de áudio Gemini Live.
 * Organiza solicitações, etapas, resultados e falhas sem bloquear a captura 16 kHz / saída 24 kHz.
 */
class JarvisTaskManager {
    private val taskScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _tasks = MutableStateFlow<List<JarvisTaskRecord>>(emptyList())
    val tasks: StateFlow<List<JarvisTaskRecord>> = _tasks.asStateFlow()

    fun enqueueTask(
        title: String,
        targetIntegration: String,
        operation: String,
        asyncBlock: (suspend (taskId: String) -> Unit)? = null
    ): JarvisTaskRecord {
        val initial = JarvisTaskRecord(
            title = title,
            targetIntegration = targetIntegration,
            operation = operation,
            stage = TaskStage.QUEUED,
            nonBlockingForLive = true,
            steps = listOf(
                JarvisTaskStep(
                    stage = TaskStage.QUEUED,
                    message = "Tarefa enfileirada de forma assíncrona (Gemini Live livre)."
                )
            )
        )

        synchronized(this) {
            _tasks.value = (listOf(initial) + _tasks.value).take(50)
        }

        if (asyncBlock != null) {
            taskScope.launch {
                runCatching { asyncBlock(initial.id) }
                    .onFailure { err ->
                        failTask(initial.id, err.message ?: "Erro inesperado na tarefa.")
                    }
            }
        }
        return initial
    }

    fun advanceStage(
        taskId: String,
        stage: TaskStage,
        message: String,
        resultSummary: String? = null
    ) {
        synchronized(this) {
            _tasks.value = _tasks.value.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        stage = stage,
                        resultSummary = resultSummary ?: task.resultSummary,
                        steps = task.steps + JarvisTaskStep(stage = stage, message = message)
                    )
                } else task
            }
        }
    }

    fun failTask(taskId: String, errorMessage: String) {
        synchronized(this) {
            _tasks.value = _tasks.value.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        stage = TaskStage.FAILED,
                        errorDetail = errorMessage,
                        steps = task.steps + JarvisTaskStep(stage = TaskStage.FAILED, message = errorMessage)
                    )
                } else task
            }
        }
    }
}
