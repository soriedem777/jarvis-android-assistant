package com.stark.jarvis.agent

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.stark.jarvis.MainActivity
import com.stark.jarvis.R

/** Inexact, user-visible local reminders. Scheduling is only called after an approval card is accepted. */
class JarvisReminderScheduler(private val context: Context) {
    fun schedule(title: String, description: String, triggerAtMillis: Long): Boolean {
        val now = System.currentTimeMillis()
        if (title.isBlank() || triggerAtMillis !in (now + 10_000L)..(now + MAX_FUTURE_MS)) return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val id = (triggerAtMillis xor title.hashCode().toLong()).toInt().let { if (it == 0) 1 else it }
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TITLE, title.take(120))
            putExtra(EXTRA_DESCRIPTION, description.take(500))
        }
        val pending = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        return true
    }

    companion object {
        const val EXTRA_ID = "jarvis_reminder_id"
        const val EXTRA_TITLE = "jarvis_reminder_title"
        const val EXTRA_DESCRIPTION = "jarvis_reminder_description"
        const val CHANNEL_ID = "jarvis_reminders"
        private const val MAX_FUTURE_MS = 180L * 24L * 60L * 60L * 1000L
    }
}

class ReminderReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(JarvisReminderScheduler.EXTRA_TITLE)?.take(120).orEmpty().ifBlank { "Lembrete do JARVIS" }
        val description = intent.getStringExtra(JarvisReminderScheduler.EXTRA_DESCRIPTION)?.take(500).orEmpty()
        val id = intent.getIntExtra(JarvisReminderScheduler.EXTRA_ID, title.hashCode())
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(android.app.NotificationChannel(JarvisReminderScheduler.CHANNEL_ID, "Lembretes JARVIS", android.app.NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPending = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, JarvisReminderScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(description.ifBlank { "Seu lembrete chegou." })
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()
        // Permission may be revoked after scheduling; re-check before notifying.
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val notifications = NotificationManagerCompat.from(context)
        if (!notifications.areNotificationsEnabled()) return
        try {
            notifications.notify(id, notification)
        } catch (_: SecurityException) {
            // The user may revoke permission between the check and notify().
        }
    }
}
