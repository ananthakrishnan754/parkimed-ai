package com.parkimed.ai.ui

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
    }
}