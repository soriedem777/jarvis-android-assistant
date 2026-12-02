package com.stark.jarvis

import com.stark.jarvis.core.ai.live.LiveVoiceState
import com.stark.jarvis.core.security.GoogleCalendarAuthManager
import com.stark.jarvis.service.ForegroundServiceState
import com.stark.jarvis.service.JarvisForegroundService
import com.stark.jarvis.service.JarvisMicrophoneChannel
import com.stark.jarvis.service.JarvisServiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertTrue(LiveVoiceState.values().contains(LiveVoiceState.AWAITING_WAKE))

        val initial = ForegroundServiceState()
        assertFalse(initial.isRunning)
        assertEquals(LiveVoiceState.OFF, initial.liveVoiceState)
        assertTrue(JarvisServiceCommand.values().contains(JarvisServiceCommand.START_WAKE_STANDBY))
        assertTrue(JarvisServiceCommand.values().contains(JarvisServiceCommand.STOP))
    }
}
