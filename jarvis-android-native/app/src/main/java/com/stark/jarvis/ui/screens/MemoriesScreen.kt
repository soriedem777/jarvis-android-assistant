package com.stark.jarvis.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.core.database.MemoryRepository
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun MemoriesScreen(repository: MemoryRepository) {
    val memories by repository.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var confirmWipe by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("MEMÓRIA LOCAL", color = JarvisGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("${memories.size} registro(s) armazenado(s) com proteção local", color = Color.Gray, fontSize = 10.sp)
            }
            TextButton(enabled = memories.isNotEmpty(), onClick = { confirmWipe = true }) {
                Text("Apagar tudo", color = JarvisGold)
            }
        }
        if (memories.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                Text(
                    "Nenhuma memória salva. O JARVIS só guarda informações quando você pede explicitamente.",
                    color = Color.LightGray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(memories, key = { it.id }) { memory ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(memory.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(memory.content, color = Color.LightGray, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                                Text(
                                    "${memory.category} · ${DateFormat.getDateTimeInstance().format(Date(memory.createdAt))}",
                                    color = JarvisCyan,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(top = 7.dp)
                                )
                            }
                            IconButton(onClick = { scope.launch { repository.forget(memory.id) } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Apagar memória", tint = JarvisGold)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Apagar todas as memórias?") },
            text = { Text("Essa ação remove permanentemente as memórias locais deste aplicativo.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmWipe = false
                    scope.launch { repository.forgetAll() }
                }) { Text("Apagar tudo", color = JarvisGold) }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancelar") } }
        )
    }
}
