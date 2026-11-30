package com.stark.jarvis.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.live.LiveVoiceState
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.CalendarConnectionState
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AndroidDeviceTelemetry(
    val timeText: String,
    val dateText: String,
    val weekdayText: String,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val totalStorageGb: Float,
    val usedStorageGb: Float,
    val freeStorageGb: Float,
    val isConnected: Boolean,
    val networkLabel: String
)

private fun readRealDeviceTelemetry(context: Context): AndroidDeviceTelemetry {
    val now = Date()
    val locale = Locale("pt", "BR")
    val timeText = SimpleDateFormat("HH:mm:ss", locale).format(now)
    val dateText = SimpleDateFormat("dd/MM/yyyy", locale).format(now)
    val weekdayText = SimpleDateFormat("EEEE", locale).format(now)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0

    val statFs = StatFs(Environment.getDataDirectory().path)
    val totalBytes = statFs.totalBytes.toFloat()
    val freeBytes = statFs.availableBytes.toFloat()
    val gb = 1024f * 1024f * 1024f
    val totalGb = totalBytes / gb
    val freeGb = freeBytes / gb
    val usedGb = (totalBytes - freeBytes) / gb

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val activeNet = cm.activeNetwork
    val caps = cm.getNetworkCapabilities(activeNet)
    val isConnected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    val networkLabel = when {
        caps == null || !isConnected -> "Offline"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Conectado"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dados Móveis"
        else -> "Rede Ativa"
    }

    return AndroidDeviceTelemetry(
        timeText = timeText,
        dateText = dateText,
        weekdayText = weekdayText,
        batteryPercent = batteryPercent,
        isCharging = isCharging,
        totalStorageGb = totalGb,
        usedStorageGb = usedGb,
        freeStorageGb = freeGb,
        isConnected = isConnected,
        networkLabel = networkLabel
    )
}

@Composable
fun KartikHomeScreen(
    aiEngine: AIEngine,
    voiceEngine: JarvisVoiceEngine,
    liveClient: JarvisLiveWakeWordClient,
    authorizationManager: AuthorizationManager,
    calendarAuthManager: GoogleCalendarAuthManager? = null,
    serviceViewModel: JarvisForegroundViewModel? = null,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var telemetry by remember { mutableStateOf(readRealDeviceTelemetry(context)) }
    val voiceConfig by voiceEngine.currentConfig.collectAsState()
    val isTtsSpeaking by voiceEngine.isSpeaking.collectAsState()
    val pendingRequests by authorizationManager.pendingRequests.collectAsState()
    val fgServiceState by (serviceViewModel?.serviceState ?: JarvisForegroundService.serviceState).collectAsState()
    val isServiceBound by (serviceViewModel?.isServiceBound?.collectAsState() ?: remember { mutableStateOf(false) })
    val calendarState by (calendarAuthManager?.state?.collectAsState() ?: remember { mutableStateOf(CalendarConnectionState()) })
    val calendarRefreshTick by liveClient.calendarRefreshTick.collectAsState()
    var pendingStartMode by remember { mutableStateOf<String?>(null) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }
    var isCompactMode by remember { mutableStateOf(false) }
    var quickCommand by remember { mutableStateOf("") }
    var lastReply by remember { mutableStateOf("Às suas ordens, senhor. Toque em 'Ativar por Jarvis' ou 'Conversar ao Vivo' para iniciar.") }
    var isImportingModel by remember { mutableStateOf(false) }
    var modelImportMessage by remember { mutableStateOf<String?>(null) }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isImportingModel = true
                modelImportMessage = "Importando modelo Gemma..."
                val result = runCatching { aiEngine.importModel(uri) }
                isImportingModel = false
                modelImportMessage = if (result.getOrDefault(false)) {
                    "Modelo Gemma importado com sucesso."
                } else {
                    "Falha ao importar: ${result.exceptionOrNull()?.message ?: "verifique o arquivo selecionado."}"
                }
            }
        }
    }

    val calendarConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        calendarAuthManager?.handleAuthorizationIntentResult(
            resultCode = activityResult.resultCode,
            data = activityResult.data
        )
    }

    LaunchedEffect(Unit) {
        calendarAuthManager?.validateOAuthPrerequisites()
    }

    LaunchedEffect(calendarState.connected) {
        if (calendarState.connected && calendarState.events.isEmpty() && !calendarState.isLoading) {
            calendarAuthManager?.fetchEvents(calendarState.activeDateQuery)
        }
    }

    LaunchedEffect(calendarRefreshTick) {
        if (calendarRefreshTick > 0L && calendarState.connected) {
            calendarAuthManager?.fetchEvents(calendarState.activeDateQuery)
        }
    }

    fun dispatchServiceStart(mode: String) {
        if (mode == "live") {
            if (serviceViewModel != null) serviceViewModel.startLiveConversation()
            else JarvisForegroundService.startLiveConversation(context)
        } else {
            if (serviceViewModel != null) serviceViewModel.startWakeStandby()
            else JarvisForegroundService.startWakeStandby(context)
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            permissionNotice = "Permissão de microfone negada. Autorize para ativar a voz e o serviço de áudio."
            pendingStartMode = null
            return@rememberLauncherForActivityResult
        }
        permissionNotice = null
        val mode = pendingStartMode ?: "wake"
        pendingStartMode = null
        dispatchServiceStart(mode)
    }

    fun requestPermissionsAndLaunch(mode: String) {
        val missing = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            missing += Manifest.permission.RECORD_AUDIO
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            missing += Manifest.permission.POST_NOTIFICATIONS
        }
        if (missing.isNotEmpty()) {
            pendingStartMode = mode
            permissionsLauncher.launch(missing.toTypedArray())
        } else {
            permissionNotice = null
            dispatchServiceStart(mode)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            telemetry = readRealDeviceTelemetry(context)
            delay(1000L)
        }
    }

    val installedApps = remember {
        val pm = context.packageManager
        listOf(
            "WhatsApp" to "com.whatsapp",
            "Gmail" to "com.google.android.gm",
            "Word" to "com.microsoft.office.word",
            "Excel" to "com.microsoft.office.excel",
            "PowerPoint" to "com.microsoft.office.powerpoint",
            "Photoshop" to "com.adobe.psmobile"
        ).filter { (_, pkg) ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    val effectiveLiveState = fgServiceState.liveVoiceState
    val isAssistantSpeaking = isTtsSpeaking || effectiveLiveState == LiveVoiceState.SPEAKING

    val reactorStateLabel = when {
        isTtsSpeaking -> "FALANDO"
        effectiveLiveState == LiveVoiceState.AWAITING_WAKE -> "AGUARDANDO 'JARVIS'"
        effectiveLiveState == LiveVoiceState.CONNECTING -> "CONECTANDO"
        effectiveLiveState == LiveVoiceState.LISTENING -> "OUVINDO"
        effectiveLiveState == LiveVoiceState.PROCESSING -> "PROCESSANDO"
        effectiveLiveState == LiveVoiceState.SPEAKING -> "FALANDO"
        effectiveLiveState == LiveVoiceState.RECONNECTING -> "RECONECTANDO"
        effectiveLiveState == LiveVoiceState.ERROR -> "ATENÇÃO"
        fgServiceState.isRunning -> "ATIVO 2º PLANO"
        else -> "STANDBY"
    }

    val reactorColor = when (effectiveLiveState) {
        LiveVoiceState.SPEAKING -> JarvisGold
        LiveVoiceState.ERROR -> Color(0xFFF87171)
        LiveVoiceState.LISTENING -> Color(0xFF34D399)
        else -> JarvisCyan
    }

    val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isAssistantSpeaking) 4500 else 12000, easing = LinearEasing)
        ),
        label = "outer"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isAssistantSpeaking) 600 else 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisDarkBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. PAINEL SYSTEM STATUS (Dados reais Android)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = JarvisSurface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, JarvisCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("J.A.R.V.I.S. · SYSTEM STATUS", color = JarvisCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (telemetry.isConnected) "ONLINE" else "OFFLINE",
                        color = if (telemetry.isConnected) Color(0xFF34D399) else JarvisGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(telemetry.timeText, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Column {
                        Text(telemetry.weekdayText, color = JarvisCyan, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(telemetry.dateText, color = Color.LightGray, fontSize = 11.sp)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "Bateria: ${telemetry.batteryPercent}%${if (telemetry.isCharging) " (Carregando)" else ""}",
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )
                    Text(text = telemetry.networkLabel, color = Color.LightGray, fontSize = 11.sp)
                }

                Text(
                    text = String.format(
                        Locale("pt", "BR"),
                        "Armazenamento: %.1f GB livres de %.1f GB (%.1f GB em uso)",
                        telemetry.freeStorageGb,
                        telemetry.totalStorageGb,
                        telemetry.usedStorageGb
                    ),
                    color = Color.LightGray,
                    fontSize = 11.sp
                )

                HorizontalDivider(color = JarvisCyan.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                fgServiceState.isRunning && isServiceBound -> "ForegroundService: ATIVO · Vinculado"
                                fgServiceState.isRunning -> "ForegroundService: ATIVO"
                                else -> "ForegroundService: PARADO"
                            },
                            color = if (fgServiceState.isRunning) Color(0xFF34D399) else JarvisGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = fgServiceState.statusText,
                            color = Color.LightGray,
                            fontSize = 10.sp
                        )
                    }
                    if (fgServiceState.isRunning) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (serviceViewModel != null) serviceViewModel.toggleMicrophone()
                                    else JarvisForegroundService.toggleMicrophone(context)
                                }
                            ) {
                                Text(
                                    text = if (fgServiceState.micMuted) "Ativar Mic" else "Silenciar",
                                    color = JarvisCyan,
                                    fontSize = 10.sp
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    if (serviceViewModel != null) serviceViewModel.stopService()
                                    else JarvisForegroundService.stop(context)
                                }
                            ) {
                                Text("Encerrar", color = JarvisGold, fontSize = 10.sp)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { requestPermissionsAndLaunch("wake") }
                        ) {
                            Text("Iniciar", color = JarvisCyan, fontSize = 10.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { requestPermissionsAndLaunch("wake") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (effectiveLiveState == LiveVoiceState.AWAITING_WAKE) Color(0xFF065F46) else JarvisSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, JarvisCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        Text("Ativar por 'Jarvis'", color = JarvisCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { requestPermissionsAndLaunch("live") },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Conversar ao Vivo", color = JarvisDarkBg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                val notice = permissionNotice ?: fgServiceState.errorMessage
                if (!notice.isNullOrBlank()) {
                    Text(
                        text = notice,
                        color = Color(0xFFFCA5A5),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // 2. NÚCLEO HOLOGRÁFICO CENTRAL (ARC REACTOR)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(190.dp)
                    .clip(CircleShape)
                    .clickable {
                        when {
                            isTtsSpeaking -> voiceEngine.stop()
                            effectiveLiveState == LiveVoiceState.SPEAKING -> {
                                if (serviceViewModel != null) serviceViewModel.interruptAssistant()
                                else JarvisForegroundService.interruptAssistant(context)
                            }
                            fgServiceState.isRunning -> requestPermissionsAndLaunch("live")
                            else -> requestPermissionsAndLaunch("wake")
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dynamicBoost = if (effectiveLiveState == LiveVoiceState.LISTENING) {
                        1f + (fgServiceState.micRmsLevel * 0.14f)
                    } else {
                        1f
                    }
                    val radius = (size.minDimension / 2f) * 0.85f * pulseScale * dynamicBoost
                    rotate(outerAngle) {
                        drawCircle(
                            color = reactorColor.copy(alpha = 0.7f),
                            radius = radius,
                            style = Stroke(width = 6f, cap = StrokeCap.Round)
                        )
                        drawLine(
                            color = reactorColor,
                            start = Offset(center.x - radius, center.y),
                            end = Offset(center.x - radius + 18f, center.y),
                            strokeWidth = 4f
                        )
                    }
                    drawCircle(
                        color = reactorColor.copy(alpha = 0.25f),
                        radius = radius * 0.65f,
                        style = Stroke(width = 4f)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isAssistantSpeaking) Icons.Default.GraphicEq else Icons.Default.Bolt,
                        contentDescription = "Núcleo Arc",
                        tint = reactorColor,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = reactorStateLabel,
                        color = reactorColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            val displayTranscript = fgServiceState.lastAssistantTranscript.takeIf { it.isNotBlank() }
                ?: fgServiceState.lastTranscript.takeIf { it.isNotBlank() }?.let { "Você: $it" }
                ?: lastReply

            Text(
                text = displayTranscript,
                color = Color.LightGray,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        // 3. CONTROLES DE VOZ & COMPACTAÇÃO
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (isTtsSpeaking) voiceEngine.stop()
                    voiceEngine.updateConfig(voiceConfig.copy(autoSpeak = !voiceConfig.autoSpeak))
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (voiceConfig.autoSpeak) "Voz: ON" else "Voz: OFF", color = JarvisCyan, fontSize = 11.sp)
            }
            if (isAssistantSpeaking) {
                Button(
                    onClick = {
                        voiceEngine.stop()
                        if (serviceViewModel != null) serviceViewModel.interruptAssistant()
                        else JarvisForegroundService.interruptAssistant(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisGold)
                ) {
                    Text("Interromper", color = JarvisDarkBg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = { isCompactMode = !isCompactMode }
            ) {
                Text(if (isCompactMode) "Completo" else "Compacto", color = Color.LightGray, fontSize = 11.sp)
            }
        }

        // Entrada rápida de comando local (Gemma)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = quickCommand,
                onValueChange = { quickCommand = it },
                placeholder = { Text("Comando direto ao JARVIS...", fontSize = 12.sp) },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val prompt = quickCommand.trim()
                    if (prompt.isNotEmpty()) {
                        quickCommand = ""
                        if (effectiveLiveState == LiveVoiceState.LISTENING ||
                            effectiveLiveState == LiveVoiceState.SPEAKING ||
                            effectiveLiveState == LiveVoiceState.PROCESSING
                        ) {
                            liveClient.sendTextTurn(prompt)
                        } else {
                            scope.launch {
                                val reply = aiEngine.processIntent(prompt)
                                lastReply = reply.replyText
                                if (voiceConfig.autoSpeak) {
                                    voiceEngine.speak(reply.replyText)
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.background(JarvisCyan, RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Send, contentDescription = "Enviar", tint = JarvisDarkBg)
            }
        }

        if (!isCompactMode) {
            // 4. MÓDULOS: SYSTEM / FILES / COMMUNICATION / APPLICATIONS / INTERNET
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MÓDULOS DE COMANDO & INTENTS", color = JarvisCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                modelPickerLauncher.launch(arrayOf("*/*"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisDarkBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Files", color = JarvisCyan, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL)) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisDarkBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Telefone", color = JarvisCyan, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://pt.wikipedia.org")))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisDarkBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Internet", color = JarvisCyan, fontSize = 11.sp)
                        }
                    }

                    if (isImportingModel) {
                        Text(
                            "Importando modelo Gemma... Aguarde.",
                            color = JarvisCyan,
                            fontSize = 12.sp
                        )
                    } else if (modelImportMessage != null) {
                        Text(
                            modelImportMessage!!,
                            color = JarvisCyan,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = if (installedApps.isNotEmpty()) {
                            "Apps instalados detectados: " + installedApps.joinToString(", ") { it.first }
                        } else {
                            "Nenhum app externo opcional detectado neste perfil."
                        },
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onNavigate("suggestions") }, modifier = Modifier.weight(1f)) {
                            Text("Autorizações (${pendingRequests.size})", color = JarvisGold, fontSize = 11.sp)
                        }
                        TextButton(onClick = { onNavigate("voice") }, modifier = Modifier.weight(1f)) {
                            Text("Configurar Voz", color = JarvisCyan, fontSize = 11.sp)
                        }
                    }
                }
            }

            // 5. GOOGLE AGENDA — FASE 1 (LEITURA EXCLUSIVA DO CALENDÁRIO PRINCIPAL)
            if (calendarAuthManager != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, JarvisCyan.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GOOGLE AGENDA · SOMENTE LEITURA",
                                    color = JarvisCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (calendarState.connected) {
                                        "Conectado: ${calendarState.calendarLabel}"
                                    } else {
                                        "Escopo exclusivo: calendar.events.readonly"
                                    },
                                    color = if (calendarState.connected) Color(0xFF34D399) else Color.LightGray,
                                    fontSize = 11.sp
                                )
                            }
                            Icon(
                                imageVector = if (calendarState.connected) Icons.Default.CheckCircle else Icons.Default.CalendarMonth,
                                contentDescription = "Google Agenda",
                                tint = if (calendarState.connected) Color(0xFF34D399) else JarvisCyan
                            )
                        }

                        if (calendarState.oauthReady == false && !calendarState.connected && !calendarState.oauthDiagnosticMessage.isNullOrBlank()) {
                            Text(
                                text = calendarState.oauthDiagnosticMessage.orEmpty(),
                                color = JarvisGold,
                                fontSize = 10.sp
                            )
                        }

                        if (!calendarState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = calendarState.errorMessage.orEmpty(),
                                color = Color(0xFFFCA5A5),
                                fontSize = 11.sp
                            )
                        }

                        if (!calendarState.connected) {
                            Button(
                                onClick = {
                                    calendarAuthManager.startConnectFlow { pendingIntent ->
                                        calendarConsentLauncher.launch(
                                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                        )
                                    }
                                },
                                enabled = !calendarState.isLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (calendarState.isLoading) "Autorizando..." else "Conectar Google Agenda",
                                    color = JarvisDarkBg,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("hoje" to "Hoje", "amanha" to "Amanhã", "sexta-feira" to "Sexta").forEach { (q, label) ->
                                    OutlinedButton(
                                        onClick = { calendarAuthManager.fetchEvents(q) },
                                        enabled = !calendarState.isLoading,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (calendarState.activeDateQuery == q) JarvisCyan else Color.LightGray,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }

                            if (calendarState.isLoading && calendarState.events.isEmpty()) {
                                Text("Carregando compromissos...", color = Color.LightGray, fontSize = 11.sp)
                            } else if (calendarState.events.isEmpty()) {
                                Text(
                                    text = "Nenhum compromisso encontrado em ${calendarState.rangeLabel.lowercase()}.",
                                    color = Color.LightGray,
                                    fontSize = 11.sp
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    calendarState.events.take(6).forEach { ev ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(JarvisDarkBg, RoundedCornerShape(10.dp))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(ev.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text(
                                                text = "${ev.dateLabel} · ${ev.timeRangeLabel}",
                                                color = JarvisCyan,
                                                fontSize = 10.sp
                                            )
                                            if (!ev.description.isNullOrBlank()) {
                                                Text(
                                                    text = ev.description.orEmpty(),
                                                    color = Color.LightGray,
                                                    fontSize = 10.sp,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { calendarAuthManager.fetchEvents(calendarState.activeDateQuery) },
                                    enabled = !calendarState.isLoading,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Atualizar", color = JarvisCyan, fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { calendarAuthManager.disconnectAndRevoke() },
                                    enabled = !calendarState.isLoading,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Desconectar", color = Color(0xFFF87171), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
