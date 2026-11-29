package com.stark.jarvis.core.ai

class GemmaContextManager(private val config: GemmaModelConfig) {
    private val conversationTurns = mutableListOf<Pair<String, String>>()

    fun recordTurn(userMessage: String, assistantReply: String) {
        synchronized(conversationTurns) {
            conversationTurns.add(userMessage to assistantReply)
            if (conversationTurns.size > 8) {
                conversationTurns.removeAt(0)
            }
        }
    }

    fun buildGemmaPrompt(
        currentPrompt: String,
        screenContext: String?,
        persistentMemories: List<String>
    ): String {
        val builder = StringBuilder()
        builder.append("<start_of_turn>user\n")
        builder.append(config.systemPrompt.trim()).append("\n\n")

        if (persistentMemories.isNotEmpty()) {
            builder.append("Memória Persistente do Usuário:\n")
            persistentMemories.take(5).forEach { builder.append("- ").append(it).append("\n") }
            builder.append("\n")
        }

        if (!screenContext.isNullOrBlank()) {
            builder.append("Contexto Visível da Tela:\n").append(screenContext.trim()).append("\n\n")
        }

        synchronized(conversationTurns) {
            for ((user, assistant) in conversationTurns) {
                builder.append("Usuário: ").append(user).append("\n")
                builder.append("JARVIS: ").append(assistant).append("\n")
            }
        }

        builder.append("\nComando: ").append(currentPrompt.trim())
        builder.append("<end_of_turn>\n<start_of_turn>model\n")
        return builder.toString()
    }
}
