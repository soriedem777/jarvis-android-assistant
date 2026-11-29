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
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.launch

data class ChatMessage(val sender: String, val message: String, val isUser: Boolean)

@Composable
fun ConversationScreen(
    aiEngine: AIEngine,
    voiceEngine: JarvisVoiceEngine
) {
    var messages by remember {
        mutableStateOf(
            listOf(ChatMessage("JARVIS", "Às suas ordens, senhor. Todos os subsistemas estão operando com absoluta precisão.", false))
        )
    }
    var inputText by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val voiceConfig by voiceEngine.currentConfig.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { msg ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (msg.isUser) JarvisCyan.copy(alpha = 0.2f) else JarvisSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = msg.sender, color = if (msg.isUser) JarvisCyan else Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text(text = msg.message, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Fale ou digite um comando...") },
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        val text = inputText
                        inputText = ""
                        messages = messages + ChatMessage("Você", text, true)
                        coroutineScope.launch {
                            val response = aiEngine.processIntent(text)
                            messages = messages + ChatMessage("JARVIS", response.replyText, false)
                            if (voiceConfig.autoSpeak) {
                                voiceEngine.speak(response.replyText)
                            }
                        }
                    }
                },
                modifier = Modifier.background(JarvisCyan, RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Send, contentDescription = "Enviar", tint = JarvisDarkBg)
            }
        }
    }
}
