package com.stark.jarvis.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface

@Composable
fun SuggestionsScreen(authorizationManager: AuthorizationManager) {
    val pendingList by authorizationManager.pendingRequests.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(text = "CENTRAL DE AUTORIZAÇÕES & SUGESTÕES", color = JarvisGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        Text(text = "Nenhuma ação externa é realizada sem seu consentimento prévio.", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(bottom = 12.dp))

        if (pendingList.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            ) {
                Text(text = "Nenhuma ação aguardando autorização no momento.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(pendingList) { req ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = req.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(text = "App: ${req.targetApp}", color = JarvisCyan, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                            Text(text = "Ação: ${req.proposedAction}", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}
