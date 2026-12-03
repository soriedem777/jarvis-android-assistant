package com.stark.jarvis.core.ai

import kotlinx.coroutines.flow.Flow

sealed class ModelStatus {
    object Ready : ModelStatus()
    object Loading : ModelStatus()
    object Loaded : ModelStatus()
    object Downloading : ModelStatus()
    object NotInstalled : ModelStatus()
    data class Error(val message: String) : ModelStatus()
}

data class IntentResponse(
    val replyText: String,
    val suggestedAction: String? = null,
    val confidence: Float = 1.0f,
    val executionTimeMs: Long = 0L
)

data class EngineDiagnostics(
    val engineName: String,
    val isLocal: Boolean,
    val isHardwareAccelerated: Boolean,
    val memoryUsageKb: Long,
    val latencyMs: Long,
    val modelArchitectureNote: String
)

interface AIEngine {
    val engineName: String
    val isLocalExecution: Boolean
    val currentStatus: ModelStatus
    val isQuantizedModelLoaded: Boolean

    suspend fun processIntent(
        userPrompt: String,
        screenContext: String? = null,
        persistentMemories: List<String> = emptyList()
    ): IntentResponse

    fun streamReply(prompt: String): Flow<String>
    fun loadIntoRam(): Boolean
    fun unloadFromRam()
    fun getDiagnostics(): EngineDiagnostics
}
