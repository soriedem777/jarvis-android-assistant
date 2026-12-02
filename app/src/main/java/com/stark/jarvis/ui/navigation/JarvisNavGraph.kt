package com.stark.jarvis.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.stark.jarvis.JarvisApplication
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.screens.*
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg

@Composable
fun JarvisNavGraph(
    aiEngine: AIEngine,
    voiceEngine: JarvisVoiceEngine,
    liveClient: JarvisLiveWakeWordClient,
    authorizationManager: AuthorizationManager,
    calendarAuthManager: GoogleCalendarAuthManager? = null,
    serviceViewModel: JarvisForegroundViewModel
) {
    var selectedScreen by remember { mutableStateOf("home") }

    Scaffold(
        containerColor = JarvisDarkBg,
        bottomBar = {
            NavigationBar(containerColor = JarvisDarkBg) {
                NavigationBarItem(
                    selected = selectedScreen == "home",
                    onClick = { selectedScreen = "home" },
                    icon = { Icon(Icons.Default.Bolt, contentDescription = "Núcleo") },
                    label = { Text("Núcleo", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "conversation",
                    onClick = { selectedScreen = "conversation" },
                    icon = { Icon(Icons.Default.Chat, contentDescription = "Gemma Chat") },
                    label = { Text("Conversa", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "voice",
                    onClick = { selectedScreen = "voice" },
                    icon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = "Voz") },
                    label = { Text("Voz", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "commands",
                    onClick = { selectedScreen = "commands" },
                    icon = { Icon(Icons.Default.Build, contentDescription = "Comandos e rotinas") },
                    label = { Text("Ações", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "suggestions",
                    onClick = { selectedScreen = "suggestions" },
                    icon = { Icon(Icons.Default.Shield, contentDescription = "Autorizações") },
                    label = { Text("Autorizações", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "memories",
                    onClick = { selectedScreen = "memories" },
                    icon = { Icon(Icons.Default.Storage, contentDescription = "Memória local") },
                    label = { Text("Memória", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
                NavigationBarItem(
                    selected = selectedScreen == "permissions",
                    onClick = { selectedScreen = "permissions" },
                    icon = { Icon(Icons.Default.Tune, contentDescription = "Permissões") },
                    label = { Text("Permissões", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = JarvisCyan, selectedTextColor = JarvisCyan)
                )
            }
        }
    ) { innerPadding ->
        Surface(modifier = Modifier.padding(innerPadding), color = JarvisDarkBg) {
            when (selectedScreen) {
                "home" -> KartikHomeScreen(
                    aiEngine = aiEngine,
                    voiceEngine = voiceEngine,
                    liveClient = liveClient,
                    authorizationManager = authorizationManager,
                    calendarAuthManager = calendarAuthManager,
                    serviceViewModel = serviceViewModel,
                    onNavigate = { selectedScreen = it }
                )
                "conversation" -> ConversationScreen(aiEngine = aiEngine, voiceEngine = voiceEngine)
                "voice" -> VoiceSettingsScreen(voiceEngine = voiceEngine, liveClient = liveClient)
                "commands" -> {
                    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as JarvisApplication
                    CommandCenterScreen(
                        repository = app.commandRepository,
                        onRunPrompt = { prompt -> app.agentCoordinator.respond(prompt) }
                    )
                }
                "suggestions" -> {
                    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as JarvisApplication
                    SuggestionsScreen(authorizationManager = authorizationManager, onApprove = { app.approvedActionExecutor.approveAndExecute(it) }, onReject = { app.approvedActionExecutor.reject(it) })
                }
                "memories" -> {
                    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as JarvisApplication
                    MemoriesScreen(repository = app.memoryRepository)
                }
                "permissions" -> PermissionsScreen(
                    serviceViewModel = serviceViewModel,
                    calendarAuthManager = calendarAuthManager
                )
            }
        }
    }
}
