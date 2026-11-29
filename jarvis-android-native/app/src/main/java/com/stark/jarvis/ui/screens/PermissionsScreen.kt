package com.stark.jarvis.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.stark.jarvis.core.security.CalendarConnectionState
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.core.security.integrations.ConnectorStatus
import com.stark.jarvis.core.security.integrations.IntegrationOperation
import com.stark.jarvis.core.security.integrations.JarvisIntegrationHub
import com.stark.jarvis.notifications.JarvisNotificationCenter
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisGold
import com.stark.jarvis.ui.theme.JarvisSurface

data class PermissionItem(
    val id: String,
    val name: String,
    val description: String,
    val isEnabled: Boolean
)

@Composable
fun PermissionsScreen(
    serviceViewModel: JarvisForegroundViewModel? = null,
    calendarAuthManager: GoogleCalendarAuthManager? = null,
    integrationHub: JarvisIntegrationHub? = null,
    notificationCenter: JarvisNotificationCenter? = null
) {
    val context = LocalContext.current
    val fgState by (serviceViewModel?.serviceState ?: JarvisForegroundService.serviceState).collectAsState()
    val calendarState by (calendarAuthManager?.state?.collectAsState() ?: remember { mutableStateOf(CalendarConnectionState()) })
    val integrationConfigs by (integrationHub?.permissionsManager?.configs?.collectAsState() ?: remember { mutableStateOf(emptyMap()) })
    var permissionVersion by remember { mutableIntStateOf(0) }

    val hasMicPermission = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    val hasNotifPermission = remember(permissionVersion) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val hasLocationPermission = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionVersion++
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            if (serviceViewModel != null) serviceViewModel.startWakeStandby()
            else JarvisForegroundService.startWakeStandby(context)
        }
    }

    var accessibilityEnabled by remember { mutableStateOf(true) }
    var overlayEnabled by remember { mutableStateOf(true) }

    val permissions = listOf(
        PermissionItem(
            id = "foreground",
            name = "Execução em Segundo Plano (ForegroundService)",
            description = if (fgState.isRunning) {
                "Ativo · ${fgState.statusText}"
            } else {
                "Mantém o JARVIS ativo com notificação persistente e canal de áudio dedicado."
            },
            isEnabled = fgState.isRunning
        ),
        PermissionItem(
            id = "microphone",
            name = "Canal de Áudio & Microfone (16 kHz PCM)",
            description = if (hasMicPermission) {
                if (fgState.micChannelActive && !fgState.micMuted) {
                    "Permissão concedida · Canal de áudio capturando em 16 kHz"
                } else {
                    "Permissão concedida · Toque para ativar ou silenciar o microfone"
                }
            } else {
                "Permissão RECORD_AUDIO necessária para captura contínua pelo ForegroundService."
            },
            isEnabled = hasMicPermission && (fgState.micChannelActive || fgState.wakeStandbyActive) && !fgState.micMuted
        ),
        PermissionItem(
            id = "notifications",
            name = "Notificação Persistente (POST_NOTIFICATIONS)",
            description = "Exibe o status contínuo e controles rápidos do JARVIS na barra de notificações.",
            isEnabled = hasNotifPermission
        ),
        PermissionItem(
            id = "location",
            name = "Localização do Dispositivo (GPS)",
            description = "Autoriza consultas meteorológicas locais reais pelo JARVIS.",
            isEnabled = hasLocationPermission
        ),
        PermissionItem(
            id = "accessibility",
            name = "Serviço de Acessibilidade",
            description = "Permite leitura contextual e não-invasiva da tela ativa.",
            isEnabled = accessibilityEnabled
        ),
        PermissionItem(
            id = "overlay",
            name = "Sobreposição de Aplicativos (Overlay)",
            description = "Permite exibir o assistente flutuante holográfico sobre outros apps.",
            isEnabled = overlayEnabled
        ),
        PermissionItem(
            id = "calendar",
            name = "Google Agenda (Somente Leitura · OAuth 2.0)",
            description = if (calendarState.connected) {
                "Conectado (${calendarState.calendarLabel}) · Escopo: calendar.events.readonly"
            } else {
                "Conecte pelo botão 'Conectar Google Agenda' no Núcleo para leitura de compromissos."
            },
            isEnabled = calendarState.connected
        )
    )

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "CENTRAL DE CONTROLE DE PERMISSÕES",
            color = JarvisCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Text(
            text = "Gerencie individualmente as capacidades autorizadas e o ForegroundService do JARVIS.",
            color = Color.Gray,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(permissions.size) { index ->
                val perm = permissions[index]
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = perm.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = perm.description,
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Switch(
                            checked = perm.isEnabled,
                            onCheckedChange = { checked ->
                                when (perm.id) {
                                    "foreground" -> {
                                        if (checked) {
                                            if (!hasMicPermission) {
                                                val req = mutableListOf(Manifest.permission.RECORD_AUDIO)
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                                    req += Manifest.permission.POST_NOTIFICATIONS
                                                }
                                                runtimePermLauncher.launch(req.toTypedArray())
                                            } else {
                                                if (serviceViewModel != null) serviceViewModel.startWakeStandby()
                                                else JarvisForegroundService.startWakeStandby(context)
                                            }
                                        } else {
                                            if (serviceViewModel != null) serviceViewModel.stopService()
                                            else JarvisForegroundService.stop(context)
                                        }
                                    }
                                    "microphone" -> {
                                        if (!hasMicPermission) {
                                            runtimePermLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                        } else if (!fgState.isRunning && checked) {
                                            if (serviceViewModel != null) serviceViewModel.startWakeStandby()
                                            else JarvisForegroundService.startWakeStandby(context)
                                        } else {
                                            if (serviceViewModel != null) serviceViewModel.toggleMicrophone()
                                            else JarvisForegroundService.toggleMicrophone(context)
                                        }
                                    }
                                    "notifications" -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                            runtimePermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                        }
                                    }
                                    "location" -> {
                                        if (!hasLocationPermission) {
                                            runtimePermLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    }
                                    "accessibility" -> accessibilityEnabled = checked
                                    "overlay" -> overlayEnabled = checked
                                    "calendar" -> {
                                        if (!checked && calendarState.connected) {
                                            calendarAuthManager?.disconnectAndRevoke()
                                        }
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = JarvisCyan)
                        )
                    }
                }
            }

            if (integrationConfigs.isNotEmpty() && integrationHub != null) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "CENTRAL MODULAR DE INTEGRAÇÕES & CONFIGURAÇÕES",
                        color = JarvisGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Text(
                        text = "Controle individual por aplicativo e operação (Leitura / Criação / Edição / Envio). Agenda mantida em somente leitura e conectores não configurados permanecem inativos.",
                        color = Color.Gray,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                val cfgList = integrationConfigs.values.toList()
                items(cfgList.size) { cfgIdx ->
                    val cfg = cfgList[cfgIdx]
                    val statusLabel = when (cfg.status) {
                        ConnectorStatus.ACTIVE_READONLY -> "Ativo (Somente Leitura)"
                        ConnectorStatus.PREPARED_NOT_CONFIGURED -> "Preparado (Não Ativado)"
                        ConnectorStatus.DISABLED -> "Desativado"
                    }
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = cfg.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(text = "$statusLabel · ${cfg.provider}", color = JarvisCyan, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = cfg.enabled,
                                    onCheckedChange = { next ->
                                        integrationHub.permissionsManager.setIntegrationEnabled(cfg.integrationId, next)
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = JarvisCyan)
                                )
                            }
                            Text(text = cfg.notes, color = Color.LightGray, fontSize = 11.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    IntegrationOperation.READ to "Leitura",
                                    IntegrationOperation.CREATE to "Criação",
                                    IntegrationOperation.EDIT to "Edição",
                                    IntegrationOperation.SEND to "Envio"
                                ).forEach { (op, label) ->
                                    val policy = cfg.permissions[op]
                                    val enabled = policy?.enabled == true
                                    val locked = policy?.lockedByPolicy == true
                                    OutlinedButton(
                                        onClick = {
                                            if (!locked) {
                                                integrationHub.permissionsManager.setOperationEnabled(cfg.integrationId, op, !enabled)
                                            }
                                        },
                                        enabled = !locked,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (locked) "$label 🔒" else if (enabled) "$label ✓" else label,
                                            fontSize = 10.sp,
                                            color = if (locked) Color.Gray else if (enabled) JarvisCyan else Color.LightGray
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (notificationCenter != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "CENTRAL DE NOTIFICAÇÕES (CANAIS ISOLADOS)",
                                color = JarvisCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Canais de lembretes (${JarvisNotificationCenter.CHANNEL_REMINDERS_ID}) e alertas (${JarvisNotificationCenter.CHANNEL_ALERTS_ID}) separados do canal do JarvisForegroundService.",
                                color = Color.LightGray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
