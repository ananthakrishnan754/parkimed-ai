package com.parkimed.ai.ui

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.parkimed.ai.R

/** Shows the daily medication reminder notification. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Android 8+ drops notifications on a channel that does not exist
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            nm.getNotificationChannel("reminders") == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    "reminders", "Dose reminders",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply { description = "Daily medication reminders" },
            )
        }
        val n = NotificationCompat.Builder(context, "reminders")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ParkiMed — Medication Time")
            .setContentText("Time for your Parkinson's medication. Log your intake.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(1, n)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted yet — ignore
        }

        // schedule tomorrow's occurrence (exact alarms are one-shot)
        val time = intent.getStringExtra("time") ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val parts = time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: return
        val cal = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
        }
        val pi = android.app.PendingIntent.getBroadcast(
            context, hour * 60 + minute + 1,
            Intent(context, ReminderReceiver::class.java).putExtra("time", time),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT >= 31 && am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } else {
            @Suppress("DEPRECATION")
            am.setExact(android.app.AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }
}