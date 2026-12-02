package com.stark.jarvis.core.ai.voice

enum class VoicePersona(
    val displayName: String,
    val codename: String,
    val description: String,
    val defaultPitch: Float,
    val defaultRate: Float,
    val sampleText: String
) {
    MASCULINO(
        displayName = "J.A.R.V.I.S. (Masculino)",
        codename = "STARK PROTOCOL MARK-V",
        description = "Voz grave, britânica, elegante, natural, calma e sofisticada.",
        defaultPitch = 0.82f,
        defaultRate = 0.96f,
        sampleText = "Às suas ordens, senhor. Todos os subsistemas de inteligência e segurança estão operando com absoluta precisão."
    ),
    FEMININO(
        displayName = "F.R.I.D.A.Y. / JARVIS (Feminino)",
        codename = "TACTICAL LADY MARK-II",
        description = "Voz feminina madura, elegante, suave, inteligente, segura e acolhedora.",
        defaultPitch = 1.12f,
        defaultRate = 1.04f,
        sampleText = "Sistemas online. Estou em vigília no smartphone e totalmente preparada para antecipar suas necessidades com discrição."
    )
}

data class VoiceConfig(
    val persona: VoicePersona = VoicePersona.MASCULINO,
    val pitch: Float = 0.82f,
    val rate: Float = 0.96f,
    val volume: Float = 1.0f,
    val autoSpeak: Boolean = true,
    val bargeInEnabled: Boolean = true
)
