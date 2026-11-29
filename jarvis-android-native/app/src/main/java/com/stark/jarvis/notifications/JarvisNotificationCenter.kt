package com.stark.jarvis.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.stark.jarvis.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class JarvisNotificationChannelKind {
    REMINDERS,
    ALERTS
}

data class ScheduledReminderItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    val channel: JarvisNotificationChannelKind,
    val triggerAtMillis: Long,
    val status: String = "SCHEDULED"
)

/**
 * Central de Notificações Android modular.
 * Utiliza canais e IDs estritamente separados do JarvisForegroundService
 * (que permanece exclusivo em jarvis_background_channel / ID 1001).
 */
class JarvisNotificationCenter(context: Context) {

    companion object {
        const val CHANNEL_REMINDERS_ID = "jarvis_reminders_channel"
        const val CHANNEL_ALERTS_ID = "jarvis_alerts_channel"
        private const val BASE_ALERT_NOTIFICATION_ID = 2100
    }

    private val appContext = context.applicationContext
    private val _scheduledReminders = MutableStateFlow<List<ScheduledReminderItem>>(emptyList())
    val scheduledReminders: StateFlow<List<ScheduledReminderItem>> = _scheduledReminders.asStateFlow()

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val remindersChannel = NotificationChannel(
            CHANNEL_REMINDERS_ID,
            "Lembretes JARVIS",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Lembretes agendados e acompanhamentos autorizados pelo usuário."
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS_ID,
            "Alertas JARVIS",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas contextuais e avisos de confirmação pendente."
        }

        nm.createNotificationChannel(remindersChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    fun hasPostNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun prepareReminder(
        title: String,
        message: String,
        triggerAtMillis: Long,
        channel: JarvisNotificationChannelKind = JarvisNotificationChannelKind.REMINDERS
    ): ScheduledReminderItem {
        ensureNotificationChannels()
        val item = ScheduledReminderItem(
            title = title.trim(),
            message = message.trim(),
            channel = channel,
            triggerAtMillis = triggerAtMillis
        )
        synchronized(this) {
            _scheduledReminders.value = (listOf(item) + _scheduledReminders.value).take(40)
        }
        return item
    }

    fun dispatchLocalAlertIfPermitted(title: String, message: String, kind: JarvisNotificationChannelKind = JarvisNotificationChannelKind.ALERTS): Boolean {
        if (!hasPostNotificationPermission()) return false
        ensureNotificationChannels()
        val channelId = if (kind == JarvisNotificationChannelKind.REMINDERS) CHANNEL_REMINDERS_ID else CHANNEL_ALERTS_ID

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            BASE_ALERT_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dynamicId = BASE_ALERT_NOTIFICATION_ID + ((System.currentTimeMillis() % 500).toInt())
        nm.notify(dynamicId, notif)
        return true
    }

    fun cancelReminder(reminderId: String) {
        synchronized(this) {
            _scheduledReminders.value = _scheduledReminders.value.map {
                if (it.id == reminderId) it.copy(status = "CANCELLED") else it
            }
        }
    }
}
