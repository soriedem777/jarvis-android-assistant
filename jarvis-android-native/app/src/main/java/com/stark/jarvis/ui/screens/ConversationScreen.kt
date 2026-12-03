package com.stark.jarvis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.JarvisApplication
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.launch

data class ChatMessage(val sender: String, val message: String, val isUser: Boolean)

@Composable
fun ConversationScreen(aiEngine: AIEngine, voiceEngine: JarvisVoiceEngine) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as JarvisApplication
    var messages by remember { mutableStateOf(listOf(ChatMessage("JARVIS", "Às suas ordens. Gemma local via llama.cpp está como núcleo de inteligência.", false))) }
    var inputText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val voiceConfig by voiceEngine.currentConfig.collectAsState()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(10.dp)) {
            items(messages) { msg ->
                Card(shape=RoundedCornerShape(12.dp), colors=CardDefaults.cardColors(containerColor=if(msg.isUser) JarvisCyan.copy(alpha=.2f) else JarvisSurface), modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(msg.sender, color=if(msg.isUser) JarvisCyan else Color.White, fontWeight=FontWeight.Bold, fontSize=11.sp)
                        Text(msg.message, color=Color.White, fontSize=13.sp, modifier=Modifier.padding(top=4.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(value=inputText, onValueChange={inputText=it}, placeholder={Text("Fale ou digite um comando...")}, modifier=Modifier.weight(1f), enabled=!busy)
            Spacer(Modifier.width(8.dp))
            IconButton(enabled=!busy && inputText.isNotBlank(), onClick={
                val text=inputText.trim(); inputText=""; messages=messages+ChatMessage("Você",text,true); busy=true
                coroutineScope.launch {
                    val answer=runCatching { app.agentCoordinator.respond(text) }.getOrElse { "Falha no agente local: ${it.message ?: "erro desconhecido"}" }
                    try {
                        messages=messages+ChatMessage("JARVIS",answer,false)
                        if(voiceConfig.autoSpeak) voiceEngine.speak(answer)
                    } finally {
                        busy=false
                    }
                }
            }, modifier=Modifier.background(JarvisCyan,RoundedCornerShape(12.dp))) { Icon(Icons.Default.Send, contentDescription="Enviar", tint=JarvisDarkBg) }
        }
        if(busy) Text("Gemma está processando localmente via llama.cpp…", color=JarvisCyan, fontSize=10.sp, modifier=Modifier.padding(top=6.dp))
    }
}
