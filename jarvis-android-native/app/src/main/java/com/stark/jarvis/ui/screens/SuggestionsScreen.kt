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
fun SuggestionsScreen(authorizationManager: AuthorizationManager, onApprove: (String) -> String, onReject: (String) -> Unit) {
    val pendingList by authorizationManager.pendingRequests.collectAsState()
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { authorizationManager.refreshPendingRequests() }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("CENTRAL DE AUTORIZAÇÕES", color=JarvisGold, fontSize=12.sp, fontWeight=FontWeight.Bold, modifier=Modifier.padding(bottom=8.dp))
        Text("Cada ação externa exige sua aprovação. Aprovar libera somente a ação descrita abaixo.", color=Color.Gray, fontSize=11.sp, modifier=Modifier.padding(bottom=12.dp))
        status?.let { Text(it, color=JarvisCyan, fontSize=12.sp, modifier=Modifier.padding(bottom=8.dp)) }
        if (pendingList.isEmpty()) {
            Card(colors=CardDefaults.cardColors(containerColor=JarvisSurface), modifier=Modifier.fillMaxWidth().padding(top=16.dp)) {
                Text("Nenhuma ação aguardando autorização.", color=Color.LightGray, fontSize=12.sp, modifier=Modifier.padding(16.dp))
            }
        } else LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            items(pendingList, key={it.id}) { req ->
                Card(shape=RoundedCornerShape(16.dp), colors=CardDefaults.cardColors(containerColor=JarvisSurface), modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(req.title, color=Color.White, fontWeight=FontWeight.Bold, fontSize=14.sp)
                        Text("Aplicativo: ${req.targetApp}", color=JarvisCyan, fontSize=11.sp, modifier=Modifier.padding(top=4.dp))
                        Text("Ação: ${req.proposedAction}", color=Color.LightGray, fontSize=12.sp, modifier=Modifier.padding(top=4.dp))
                        Text("Risco: ${req.riskLevel}", color=JarvisGold, fontSize=11.sp, modifier=Modifier.padding(top=4.dp))
                        Text("Dados envolvidos: ${req.usedData.ifBlank { "Nenhum texto identificado" }}", color=Color.Gray, fontSize=10.sp, modifier=Modifier.padding(top=4.dp))
                        Row(Modifier.fillMaxWidth().padding(top=12.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick={ onReject(req.id); status="Solicitação recusada." }, modifier=Modifier.weight(1f)) { Text("Recusar") }
                            Button(onClick={ status=onApprove(req.id) }, modifier=Modifier.weight(1f), colors=ButtonDefaults.buttonColors(containerColor=JarvisCyan)) { Text("Aprovar ação", color=Color.Black) }
                        }
                    }
                }
            }
        }
    }
}
