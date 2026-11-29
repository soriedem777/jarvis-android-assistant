package com.stark.jarvis

import com.stark.jarvis.core.ai.live.LiveVoiceState
import com.stark.jarvis.core.ai.tasks.JarvisTaskManager
import com.stark.jarvis.core.ai.tasks.TaskStage
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.core.security.integrations.ConfirmationCenter
import com.stark.jarvis.core.security.integrations.ConfirmationDecisionStatus
import com.stark.jarvis.core.security.integrations.IntegrationActionDraft
import com.stark.jarvis.core.security.integrations.IntegrationId
import com.stark.jarvis.core.security.integrations.IntegrationOperation
import com.stark.jarvis.core.security.integrations.IntegrationPermissionsManager
import com.stark.jarvis.notifications.JarvisNotificationCenter
import com.stark.jarvis.service.ForegroundServiceState
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisMicrophoneChannel
import com.stark.jarvis.service.JarvisServiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityTest {
    @Test
    fun testInitialization() {
        assertTrue(JarvisForegroundService.NOTIFICATION_ID > 0)
        assertEquals("jarvis_background_channel", JarvisForegroundService.CHANNEL_ID)
        assertEquals(16_000, JarvisMicrophoneChannel.SAMPLE_RATE_HZ)
        assertEquals("com.stark.jarvis.action.START_WAKE_STANDBY", JarvisForegroundService.ACTION_START_WAKE)
        assertEquals("com.stark.jarvis.action.START_LIVE_SESSION", JarvisForegroundService.ACTION_START_LIVE)
        assertEquals("com.stark.jarvis.action.STOP_FOREGROUND", JarvisForegroundService.ACTION_STOP)
        assertEquals(
            "https://www.googleapis.com/auth/calendar.events.readonly",
            GoogleCalendarAuthManager.CALENDAR_READONLY_SCOPE
        )
        assertEquals("pivotal-myth-399017", GoogleCalendarAuthManager.TARGET_GCP_PROJECT_ID)
        assertEquals("com.stark.jarvis", GoogleCalendarAuthManager.ANDROID_PACKAGE_NAME)
        assertTrue(GoogleCalendarAuthManager.isSecureTokenTransportUrl("https://ais-dev-diorou73l4pzbodbq2ntes-92904669681.us-west2.run.app"))
        assertFalse(GoogleCalendarAuthManager.isSecureTokenTransportUrl("http://insecure.example.com"))
        assertTrue(LiveVoiceState.values().contains(LiveVoiceState.AWAITING_WAKE))

        val initial = ForegroundServiceState()
        assertFalse(initial.isRunning)
        assertEquals(LiveVoiceState.OFF, initial.liveVoiceState)
        assertTrue(JarvisServiceCommand.values().contains(JarvisServiceCommand.START_WAKE_STANDBY))
        assertTrue(JarvisServiceCommand.values().contains(JarvisServiceCommand.STOP))
    }

    @Test
    fun testModularArchitecturePolicies() {
        val perms = IntegrationPermissionsManager()
        assertTrue(perms.isOperationAllowed(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.READ))
        assertFalse(perms.isOperationAllowed(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.CREATE))
        assertFalse(perms.isOperationAllowed(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.EDIT))
        assertFalse(perms.setOperationEnabled(IntegrationId.GOOGLE_CALENDAR, IntegrationOperation.CREATE, true))
        assertFalse(perms.setOperationEnabled(IntegrationId.GMAIL, IntegrationOperation.SEND, true))
        assertFalse(IntegrationId.values().any { it.name.contains("WHATSAPP") })

        val authManager = AuthorizationManager()
        val confCenter = ConfirmationCenter(authManager)
        val pending = confCenter.submitDraft(
            IntegrationActionDraft(
                integrationId = IntegrationId.GMAIL,
                operation = IntegrationOperation.CREATE,
                actionType = "draft",
                title = "Criar rascunho",
                description = "Preparar rascunho de teste",
                payloadPreview = "Assunto: Teste",
                blockedByPolicy = false
            )
        )
        assertEquals(ConfirmationDecisionStatus.PENDING, pending.status)
        assertTrue(confCenter.approve(pending.id))

        val taskManager = JarvisTaskManager()
        val task = taskManager.enqueueTask("Consultar agenda", "GOOGLE_CALENDAR", "READ")
        assertTrue(task.nonBlockingForLive)
        taskManager.advanceStage(task.id, TaskStage.READY, "Pronta")
        assertEquals(TaskStage.READY, taskManager.tasks.value.first().stage)

        assertNotEquals(JarvisForegroundService.CHANNEL_ID, JarvisNotificationCenter.CHANNEL_REMINDERS_ID)
        assertNotEquals(JarvisForegroundService.CHANNEL_ID, JarvisNotificationCenter.CHANNEL_ALERTS_ID)
    }
}
