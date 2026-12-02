package com.stark.jarvis.agent

/** Closed, reviewed tool surface offered to Gemma. Adding a tool requires an executor and tests. */
data class JarvisToolSpec(
    val name: String,
    val description: String,
    val changesDevice: Boolean,
    val requiresApproval: Boolean
)

object JarvisToolRegistry {
    val tools = listOf(
        JarvisToolSpec("read_screen", "Ler texto visível do aplicativo atual", false, false),
        JarvisToolSpec("tap", "Tocar em um elemento visível identificado por índice", true, true),
        JarvisToolSpec("type_text", "Inserir texto em um campo editável identificado", true, true),
        JarvisToolSpec("scroll", "Rolar a tela atual", true, true),
        JarvisToolSpec("open_app", "Abrir um aplicativo instalado pelo pacote", true, true),
        JarvisToolSpec("open_url", "Abrir um endereço HTTPS no navegador após aprovação", true, true),
        JarvisToolSpec("dial_phone", "Abrir o discador com um número, sem iniciar a chamada", true, true),
        JarvisToolSpec("set_reminder", "Agendar um lembrete local", true, true),
        JarvisToolSpec("remember", "Guardar uma memória quando o usuário pedir explicitamente", true, false),
        JarvisToolSpec("forget_memory", "Remover uma memória quando o usuário pedir explicitamente", true, false)
    )

    fun contains(name: String): Boolean = tools.any { it.name == name }
    fun promptDescription(): String = tools.joinToString("; ") { spec ->
        "${spec.name}: ${spec.description}${if (spec.requiresApproval) " (exige aprovação)" else ""}"
    }
}
