package com.stark.jarvis.core.ai

enum class GemmaModelType(
    val displayName: String,
    val fileName: String,
    val approximateSizeMb: Int,
    val recommendedMinRamGb: Int
) {
    GEMMA_2B_IT_GPU_INT4(
        displayName = "Gemma 2B Instruction Tuned (Int4 GPU)",
        fileName = "gemma-2b-it-gpu-int4.bin",
        approximateSizeMb = 1350,
        recommendedMinRamGb = 4
    )
}

data class GemmaModelConfig(
    val modelType: GemmaModelType = GemmaModelType.GEMMA_2B_IT_GPU_INT4,
    val maxTokens: Int = 512,
    val contextWindowTokens: Int = 2048,
    val systemPrompt: String = """
Você é o JARVIS, assistente pessoal de inteligência artificial de alta performance para Android.
Personalidade: educado, objetivo, proativo, discreto e confiável. Fala fluentemente em Português do Brasil (PT-BR).
Filosofia central: OBSERVAR · SUGERIR · PEDIR AUTORIZAÇÃO.
""".trimIndent()
)
