package com.stark.jarvis

import android.app.Application
import androidx.room.Room
import com.stark.jarvis.core.ai.AIEngine
import com.stark.jarvis.core.ai.GemmaLocalAIEngine
import com.stark.jarvis.core.ai.live.JarvisLiveWakeWordClient
import com.stark.jarvis.core.ai.tasks.JarvisTaskManager
import com.stark.jarvis.core.ai.voice.AndroidNeuralVoiceEngine
import com.stark.jarvis.core.ai.voice.JarvisVoiceEngine
import com.stark.jarvis.core.database.JarvisDatabase
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.core.security.integrations.JarvisIntegrationHub
import com.stark.jarvis.notifications.JarvisNotificationCenter

class JarvisApplication : Application() {
    lateinit var aiEngine: AIEngine
        private set

    lateinit var voiceEngine: JarvisVoiceEngine
        private set

    lateinit var liveClient: JarvisLiveWakeWordClient
        private set

    lateinit var authorizationManager: AuthorizationManager
        private set

    lateinit var calendarAuthManager: GoogleCalendarAuthManager
        private set

    lateinit var integrationHub: JarvisIntegrationHub
        private set

    lateinit var taskManager: JarvisTaskManager
        private set

    lateinit var notificationCenter: JarvisNotificationCenter
        private set

    lateinit var database: JarvisDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        aiEngine = GemmaLocalAIEngine(applicationContext)
        voiceEngine = AndroidNeuralVoiceEngine(applicationContext)
        liveClient = JarvisLiveWakeWordClient(applicationContext)
        authorizationManager = AuthorizationManager()
        calendarAuthManager = GoogleCalendarAuthManager(
            context = applicationContext,
            serverBaseUrlProvider = { liveClient.serverBaseUrlFlow.value }
        )
        integrationHub = JarvisIntegrationHub(
            calendarAuthManager = calendarAuthManager,
            authorizationManager = authorizationManager
        )
        taskManager = JarvisTaskManager()
        notificationCenter = JarvisNotificationCenter(applicationContext)
        liveClient.setCalendarSessionProvider(
            provider = { calendarAuthManager.getSessionId() },
            onAuthError = { code, message -> calendarAuthManager.handleServerAuthError(code, message) },
            accessTokenProvider = { calendarAuthManager.ensureFreshAccessTokenBlocking() }
        )
        calendarAuthManager.onSessionChanged = {
            liveClient.notifyCalendarSessionUpdated()
        }
        database = Room.databaseBuilder(
            applicationContext,
            JarvisDatabase::class.java,
            "jarvis_local_db"
        ).build()
    }
}
