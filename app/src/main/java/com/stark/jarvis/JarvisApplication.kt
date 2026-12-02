package com.stark.jarvis

import android.app.Application
import androidx.room.Room
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.GemmaLocalAIEngine
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.voice.AndroidNeuralVoiceEngine
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.database.JarvisDatabase
import com.stark.jarvis.core.database.MemoryRepository
import com.stark.jarvis.agent.JarvisAgentCoordinator
import com.stark.jarvis.agent.JarvisApprovedActionExecutor
import com.stark.jarvis.agent.JarvisCommandRepository
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager

class JarvisApplication : Application() {
    lateinit var aiEngine: AIEngine
        private set

    lateinit var gemmaEngine: GemmaLocalAIEngine
        private set

    lateinit var voiceEngine: JarvisVoiceEngine
        private set

    lateinit var liveClient: JarvisLiveWakeWordClient
        private set

    lateinit var authorizationManager: AuthorizationManager
        private set

    lateinit var calendarAuthManager: GoogleCalendarAuthManager
        private set

    lateinit var database: JarvisDatabase
        private set

    lateinit var memoryRepository: MemoryRepository
        private set

    lateinit var agentCoordinator: JarvisAgentCoordinator
        private set

    lateinit var approvedActionExecutor: JarvisApprovedActionExecutor
        private set

    lateinit var commandRepository: JarvisCommandRepository
        private set

    override fun onCreate() {
        super.onCreate()
        gemmaEngine = GemmaLocalAIEngine(applicationContext)
        aiEngine = gemmaEngine
        voiceEngine = AndroidNeuralVoiceEngine(applicationContext)
        liveClient = JarvisLiveWakeWordClient(applicationContext)
        authorizationManager = AuthorizationManager()
        calendarAuthManager = GoogleCalendarAuthManager(
            context = applicationContext,
            serverBaseUrlProvider = { liveClient.serverBaseUrlFlow.value }
        )
        liveClient.setCalendarSessionProvider(
            provider = { calendarAuthManager.getSessionId() },
            onAuthError = { code, message -> calendarAuthManager.handleServerAuthError(code, message) }
        )
        liveClient.onServerBaseUrlChanged = {
            calendarAuthManager.checkServerSessionStatus()
        }
        calendarAuthManager.onSessionChanged = {
            liveClient.notifyCalendarSessionUpdated()
        }
        database = Room.databaseBuilder(
            applicationContext,
            JarvisDatabase::class.java,
            "jarvis_local_db"
        ).build()
        memoryRepository = MemoryRepository(database.memoryDao())
        agentCoordinator = JarvisAgentCoordinator(applicationContext, aiEngine, authorizationManager, memoryRepository)
        approvedActionExecutor = JarvisApprovedActionExecutor(applicationContext, authorizationManager)
        commandRepository = JarvisCommandRepository(applicationContext)
    }
}
