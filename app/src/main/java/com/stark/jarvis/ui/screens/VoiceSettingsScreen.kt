package com.stark.jarvis.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.ai.voice.VoicePersona
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface

@Composable
fun VoiceSettingsScreen(
    voiceEngine: JarvisVoiceEngine,
    liveClient: JarvisLiveWakeWordClient? = null
) {
    val config by voiceEngine.currentConfig.collectAsState()
    val isSpeaking by voiceEngine.isSpeaking.collectAsState()
    val savedServerUrl = liveClient?.serverBaseUrlFlow?.collectAsState()?.value
        ?: JarvisLiveWakeWordClient.DEFAULT_SERVER_BASE_URL

    var persona by remember(config.persona) { mutableStateOf(config.persona) }
    var pitch by remember(config.pitch) { mutableFloatStateOf(config.pitch) }
    var rate by remember(config.rate) { mutableFloatStateOf(config.rate) }
    var volume by remember(config.volume) { mutableFloatStateOf(config.volume) }
    var autoSpeak by remember(config.autoSpeak) { mutableStateOf(config.autoSpeak) }
    var bargeInEnabled by remember(config.bargeInEnabled) { mutableStateOf(config.bargeInEnabled) }
    var serverUrlInput by remember(savedServerUrl) { mutableStateOf(savedServerUrl) }
    var serverSavedFeedback by remember { mutableStateOf(false) }

    fun update() {
        voiceEngine.updateConfig(
            config.copy(
                persona = persona,
                pitch = pitch,
                rate = rate,
                volume = volume,
                autoSpeak = autoSpeak,
                bargeInEnabled = bargeInEnabled
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "SISTEMA AVANÇADO DE VOZ & SÍNTESE",
            color = JarvisCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        // Seletor de Persona: Masculino
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (persona == VoicePersona.MASCULINO) JarvisCyan.copy(alpha = 0.15f) else JarvisSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (persona == VoicePersona.MASCULINO) 2.dp else 1.dp,
                    color = if (persona == VoicePersona.MASCULINO) JarvisCyan else Color.DarkGray,
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable {
                    persona = VoicePersona.MASCULINO
                    pitch = VoicePersona.MASCULINO.defaultPitch
                    rate = VoicePersona.MASCULINO.defaultRate
                    update()
                }
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = VoicePersona.MASCULINO.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(text = VoicePersona.MASCULINO.codename, color = JarvisCyan, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                Text(text = VoicePersona.MASCULINO.description, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }

        // Seletor de Persona: Feminino
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (persona == VoicePersona.FEMININO) JarvisGold.copy(alpha = 0.15f) else JarvisSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (persona == VoicePersona.FEMININO) 2.dp else 1.dp,
                    color = if (persona == VoicePersona.FEMININO) JarvisGold else Color.DarkGray,
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable {
                    persona = VoicePersona.FEMININO
                    pitch = VoicePersona.FEMININO.defaultPitch
                    rate = VoicePersona.FEMININO.defaultRate
                    update()
                }
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = VoicePersona.FEMININO.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(text = VoicePersona.FEMININO.codename, color = JarvisGold, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                Text(text = VoicePersona.FEMININO.description, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }

        // Sliders de Calibração
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(text = "CALIBRAÇÃO ACÚSTICA", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Velocidade (Rate)", color = Color.White, fontSize = 12.sp)
                        Text(String.format("%.2fx", rate), color = JarvisCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = rate,
                        onValueChange = { rate = it; update() },
                        valueRange = 0.6f..1.4f
                    )
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tom / Gravidade (Pitch)", color = Color.White, fontSize = 12.sp)
                        Text(String.format("%.2f", pitch), color = JarvisCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = pitch,
                        onValueChange = { pitch = it; update() },
                        valueRange = 0.5f..1.5f
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Respostas Faladas Automaticamente", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("O JARVIS falará as respostas sem necessidade de pressionar reproduzir.", color = Color.Gray, fontSize = 10.sp)
                    }
                    Switch(
                        checked = autoSpeak,
                        onCheckedChange = { autoSpeak = it; update() },
                        colors = SwitchDefaults.colors(checkedThumbColor = JarvisCyan)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Interrupção por voz (Barge-in)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Enquanto o JARVIS fala, diga 'Jarvis' seguido do comando. A fala atual será interrompida e o texto seguirá para o Gemma local.", color = Color.Gray, fontSize = 10.sp)
                    }
                    Switch(
                        checked = bargeInEnabled,
                        onCheckedChange = { bargeInEnabled = it; update() },
                        colors = SwitchDefaults.colors(checkedThumbColor = JarvisCyan)
                    )
                }
            }
        }

        if (liveClient != null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "ENDEREÇO DO MODO REMOTO GEMINI LIVE (OPCIONAL)", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        text = "O Gemma local continua sendo o cérebro principal. Este endpoint é apenas para o modo remoto opcional; exige HTTPS e um backend atualizado para autenticação por cabeçalho.",
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = serverUrlInput,
                        onValueChange = {
                            serverUrlInput = it
                            serverSavedFeedback = false
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            serverSavedFeedback = liveClient.updateServerBaseUrl(serverUrlInput)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                    ) {
                        Text("Salvar Endpoint", color = JarvisDarkBg, fontWeight = FontWeight.Bold)
                    }
                    if (serverSavedFeedback) {
                        Text("Servidor HTTPS validado e atualizado. A sessão antiga do Google Agenda não será reutilizada neste endereço.", color = Color(0xFF34D399), fontSize = 11.sp)
                    } else {
                        Text("Informe um endereço HTTPS válido, sem usuário, senha, query ou fragmento.", color = Color.Gray, fontSize = 10.sp)
                    }
                }
            }
        }

        Button(
            onClick = {
                if (isSpeaking) {
                    voiceEngine.stop()
                } else {
                    voiceEngine.speak(persona.sampleText)
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (persona == VoicePersona.MASCULINO) JarvisCyan else JarvisGold
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = "Testar",
                tint = JarvisDarkBg
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isSpeaking) "Interromper Demonstração" else "Ouvir Demonstração da Voz",
                color = JarvisDarkBg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
