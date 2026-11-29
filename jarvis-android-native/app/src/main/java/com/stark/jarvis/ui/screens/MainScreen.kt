package com.stark.jarvis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisSurface

@Composable
fun MainScreen(
    aiEngine: AIEngine,
    serviceViewModel: JarvisForegroundViewModel? = null,
    onNavigate: (String) -> Unit
) {
    val serviceState by (serviceViewModel?.serviceState ?: JarvisForegroundService.serviceState).collectAsState()
    val isSystemActive = serviceState.isRunning

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "J.A.R.V.I.S.", color = JarvisCyan, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(text = "ASSISTENTE PESSOAL INTELIGENTE NATIVO", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }

        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(CircleShape)
                .border(2.dp, JarvisCyan.copy(alpha = 0.7f), CircleShape)
                .background(JarvisSurface),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Bolt, contentDescription = "Núcleo", tint = JarvisCyan, modifier = Modifier.size(56.dp))
                Text(text = if (isSystemActive) "NÚCLEO ATIVO" else "EM ESPERA", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Text(text = serviceState.statusText, color = Color.LightGray, fontSize = 10.sp)
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "PROCESSAMENTO 100% LOCAL", color = JarvisCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(text = "Raciocínio neural sem internet, voz cinematográfica e autorização transparente de ações.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onNavigate("conversation") },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir Conversação com Gemma", color = JarvisDarkBg, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
