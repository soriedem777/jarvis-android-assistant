package com.stark.jarvis.ui.screens

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.stark.jarvis.JarvisApplication
import com.stark.jarvis.core.ai.ModelStatus
import com.stark.jarvis.core.security.CalendarConnectionState
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.service.JarvisAccessibilityService
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PermissionItem(val id: String, val name: String, val description: String, val isEnabled: Boolean)

@Composable
fun PermissionsScreen(serviceViewModel: JarvisForegroundViewModel? = null, calendarAuthManager: GoogleCalendarAuthManager? = null) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val fgState by (serviceViewModel?.serviceState ?: JarvisForegroundService.serviceState).collectAsState()
    val calendarState by (calendarAuthManager?.state?.collectAsState() ?: remember { mutableStateOf(CalendarConnectionState()) })
    var permissionVersion by remember { mutableIntStateOf(0) }
    var accessibilityEnabled by remember { mutableStateOf(false) }
    val app = context.applicationContext as JarvisApplication
    val scope = rememberCoroutineScope()
    var modelStatus by remember { mutableStateOf(app.llamaEngine.currentStatus) }
    val downloadProgress by app.llamaEngine.downloadProgress.collectAsState()
    val isDownloading = modelStatus == ModelStatus.Downloading
    var modelMessage by remember { mutableStateOf<String?>(null) }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            modelMessage = "Importando o modelo GGUF para a pasta privada do JARVIS…"
            scope.launch {
                val result = app.llamaEngine.importModel(uri)
                modelStatus = app.llamaEngine.refreshModelStatus()
                modelMessage = result.fold(
                    onSuccess = { "Modelo importado (${it / (1024 * 1024)} MB). O GGUF está pronto para inferência local." },
                    onFailure = { "Falha ao importar: ${it.message ?: "arquivo inválido"}" }
                )
            }
        }
    }

    fun refreshAccessibility() {
        val component = ComponentName(context, JarvisAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        accessibilityEnabled = enabledServices.split(':').any { it.equals(component, ignoreCase = true) }
    }

    LaunchedEffect(Unit) { refreshAccessibility() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) { permissionVersion++; refreshAccessibility() } }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasMicPermission = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val hasNotifPermission = remember(permissionVersion) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        permissionVersion++
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            if (serviceViewModel != null) serviceViewModel.startWakeStandby() else JarvisForegroundService.startWakeStandby(context)
        }
    }

    val permissions = listOf(
        PermissionItem("foreground", "Execução em Segundo Plano (ForegroundService)", if (fgState.isRunning) "Ativo · ${fgState.statusText}" else "Mantém o JARVIS ativo com notificação persistente e canal de áudio.", fgState.isRunning),
        PermissionItem("microphone", "Canal de Áudio & Microfone (16 kHz PCM)", if (hasMicPermission) "Permissão concedida · O uso do microfone depende da ativação explícita da vigília." else "Permissão RECORD_AUDIO necessária para a vigília por palavra-chave.", hasMicPermission && (fgState.micChannelActive || fgState.wakeStandbyActive) && !fgState.micMuted),
        PermissionItem("notifications", "Notificações (POST_NOTIFICATIONS)", "Exibe o status do serviço e os lembretes locais do JARVIS.", hasNotifPermission),
        PermissionItem("accessibility", "Serviço de Acessibilidade", if (accessibilityEnabled) "Ativo · leitura textual e ações somente após aprovação." else "Necessário para ler a tela e executar ações aprovadas.", accessibilityEnabled),
        PermissionItem("calendar", "Google Agenda (Somente Leitura · OAuth 2.0)", if (calendarState.connected) "Conectado (${calendarState.calendarLabel}) · Escopo: calendar.events.readonly" else "Conecte pelo botão 'Conectar Google Agenda' no Núcleo.", calendarState.connected)
    )

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("CENTRAL DE CONTROLE DE PERMISSÕES", color=JarvisCyan, fontSize=12.sp, fontWeight=FontWeight.Bold, modifier=Modifier.padding(bottom=6.dp))
        Text("Somente permissões usadas por recursos implementados são exibidas. A localização e a sobreposição ainda não estão habilitadas.", color=Color.Gray, fontSize=11.sp, modifier=Modifier.padding(bottom=16.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("NÚCLEO LOCAL · GEMMA / LLAMA.CPP", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(
                    when (modelStatus) {
                        ModelStatus.Ready -> "GGUF instalado e validado. O motor será carregado sob demanda."
                        ModelStatus.Loading -> "Carregando o GGUF no llama.cpp (CPU)…"
                        ModelStatus.Loaded -> "Gemma carregado na memória e pronto para inferência local."
                        ModelStatus.Downloading -> "Baixando o modelo GGUF…"
                        ModelStatus.NotInstalled -> "Modelo GGUF ainda não instalado neste aparelho."
                        is ModelStatus.Error -> "Falha no modelo: ${(modelStatus as ModelStatus.Error).message}"
                    },
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
                Button(
                    onClick = {
                        scope.launch {
                            modelMessage = "Baixando Gemma 3 1B (GGUF Q4_K_M)…"
                            modelStatus = ModelStatus.Downloading
                            val result = app.llamaEngine.downloadRecommendedModel()
                            modelStatus = app.llamaEngine.refreshModelStatus()
                            modelMessage = result.fold(
                                onSuccess = { "SUCESSO: Gemma 3 1B baixado e validado (" + (it / (1024 * 1024)) + " MB)." },
                                onFailure = { "FALHA NO DOWNLOAD: " + (it.message ?: "erro desconhecido") }
                            )
                        }
                    },
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                ) { Text(if (isDownloading) "Baixando Gemma 3 1B…" else "Baixar Gemma 3 1B (recomendado)", color = Color.Black, fontWeight = FontWeight.Bold) }
                if (isDownloading) {
                    val progress = downloadProgress
                    if (progress != null) {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Text("Download: " + (progress * 100).toInt() + "%", color = Color.LightGray, fontSize = 10.sp)
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Recebendo modelo…", color = Color.LightGray, fontSize = 10.sp)
                    }
                }
                Button(
                    onClick = { modelPicker.launch(arrayOf("application/octet-stream", "application/gguf", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                ) { Text("Importar modelo GGUF", color = Color.Black, fontWeight = FontWeight.Bold) }
                Text("O arquivo GGUF é copiado para o armazenamento privado. A inferência é local e não usa serviços em nuvem.", color = Color.Gray, fontSize = 10.sp)
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            modelMessage = "Carregando o GGUF no llama.cpp (CPU ARM64)…"
                            val loaded = withContext(Dispatchers.IO) { app.llamaEngine.loadIntoRam() }
                            modelStatus = app.llamaEngine.refreshModelStatus()
                            modelMessage = if (loaded) {
                                "SUCESSO: GGUF carregado na memória pelo llama.cpp."
                            } else {
                                val detail = (modelStatus as? ModelStatus.Error)?.message ?: "Falha sem detalhe."
                                "FALHA NO CARREGAMENTO: $detail"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Testar carregamento local do Gemma") }
                modelMessage?.let { Text(it, color = JarvisCyan, fontSize = 10.sp) }
            }
        }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            items(permissions.size) { index ->
                val perm=permissions[index]
                Card(shape=RoundedCornerShape(12.dp), colors=CardDefaults.cardColors(containerColor=JarvisSurface), modifier=Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(perm.name, color=Color.White, fontWeight=FontWeight.Bold, fontSize=13.sp)
                            Text(perm.description, color=Color.LightGray, fontSize=11.sp, modifier=Modifier.padding(top=2.dp))
                        }
                        Switch(checked=perm.isEnabled, onCheckedChange={ checked ->
                            when(perm.id) {
                                "foreground" -> if(checked) {
                                    if(!hasMicPermission) {
                                        val req=mutableListOf(Manifest.permission.RECORD_AUDIO)
                                        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) req+=Manifest.permission.POST_NOTIFICATIONS
                                        runtimePermLauncher.launch(req.toTypedArray())
                                    } else if(serviceViewModel!=null) serviceViewModel.startWakeStandby() else JarvisForegroundService.startWakeStandby(context)
                                } else if(serviceViewModel!=null) serviceViewModel.stopService() else JarvisForegroundService.stop(context)
                                "microphone" -> if(!hasMicPermission) runtimePermLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) else if(!fgState.isRunning && checked) { if(serviceViewModel!=null) serviceViewModel.startWakeStandby() else JarvisForegroundService.startWakeStandby(context) } else { if(serviceViewModel!=null) serviceViewModel.toggleMicrophone() else JarvisForegroundService.toggleMicrophone(context) }
                                "notifications" -> if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) runtimePermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                "accessibility" -> context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                "calendar" -> if(!checked && calendarState.connected) calendarAuthManager?.disconnectAndRevoke()
                            }
                        }, colors=SwitchDefaults.colors(checkedThumbColor=JarvisCyan))
                    }
                }
            }
        }
    }
}
