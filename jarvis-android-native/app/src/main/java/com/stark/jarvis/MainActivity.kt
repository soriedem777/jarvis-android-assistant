package com.stark.jarvis

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.stark.jarvis.service.JarvisForegroundViewModel
import com.stark.jarvis.ui.navigation.JarvisNavGraph
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {

    private lateinit var serviceViewModel: JarvisForegroundViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as JarvisApplication
        serviceViewModel = ViewModelProvider(this)[JarvisForegroundViewModel::class.java]
        lifecycle.addObserver(serviceViewModel)
        app.calendarAuthManager.checkServerSessionStatus()

        setContent {
            JarvisTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = JarvisDarkBg
                ) {
                    JarvisNavGraph(
                        aiEngine = app.aiEngine,
                        voiceEngine = app.voiceEngine,
                        liveClient = app.liveClient,
                        authorizationManager = app.authorizationManager,
                        calendarAuthManager = app.calendarAuthManager,
                        integrationHub = app.integrationHub,
                        taskManager = app.taskManager,
                        notificationCenter = app.notificationCenter,
                        serviceViewModel = serviceViewModel
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        if (::serviceViewModel.isInitialized) {
            lifecycle.removeObserver(serviceViewModel)
        }
        super.onDestroy()
    }
}
