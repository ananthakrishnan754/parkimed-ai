package com.parkimed.ai.ui

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.parkimed.ai.R
import com.parkimed.ai.data.UserPrefs
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Medication schedule: user-managed daily dose reminders. Each reminder time
 * ("HH:MM") is a repeating AlarmManager alarm; users can add/remove times and
 * the alarms are re-scheduled on every change. Pill-intake confirmation logs
 * to Room via PillCaptureActivity.
 */
class MedicationActivity : AppCompatActivity() {

    private lateinit var prefs: UserPrefs
    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_medication)
        UiKit.applyInsets(findViewById(android.R.id.content))

        prefs = UserPrefs(this)
        container = findViewById(R.id.alarmsContainer)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<TextView>(R.id.txtMedTitle).text = buildString {
            val med = prefs.medicationName.ifBlank { "Medicine" }
            append(med)
            if (prefs.medicationDose.isNotBlank()) append(" ${prefs.medicationDose}")
        }

        findViewById<LinearLayout>(R.id.btnAddAlarm).setOnClickListener {
            val c = Calendar.getInstance()
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    val t = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
                    val alarms = prefs.getAlarms().toMutableSet()
                    if (alarms.add(t)) {
                        prefs.setAlarms(alarms)
                        rescheduleAll(alarms)
                        renderAlarms(alarms)
                        Toast.makeText(this, "Daily reminder set for $t", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "That time is already added", Toast.LENGTH_SHORT).show()
                    }
                },
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true,
            ).show()
        }

        // Vivo/MIUI-style battery managers silently defer alarms; ask once
        val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            try {
                startActivity(
                    Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(android.net.Uri.parse("package:$packageName")),
                )
            } catch (t: Exception) {
            }
        }

        findViewById<MaterialButton>(R.id.btnLogPill).setOnClickListener {
            startActivity(Intent(this, com.parkimed.ai.camera.PillCaptureActivity::class.java))
        }

        // Real adherence from logged pill intakes (last 7 days).
        CoroutineScope(Dispatchers.Main).launch {
            val pct = kotlinx.coroutines.withContext(Dispatchers.IO) {
                com.parkimed.ai.data.LocalStore(this@MedicationActivity).adherencePercent(7)
            }
            val title = findViewById<TextView>(R.id.txtMedTitle)
            title.text = buildString {
                val med = prefs.medicationName.ifBlank { "Medicine" }
                append(med)
                if (prefs.medicationDose.isNotBlank()) append(" ${prefs.medicationDose}")
                append(" · $pct% week")
            }
        }

        val alarms = prefs.getAlarms()
        rescheduleAll(alarms)   // keep alarms in sync with stored times
        renderAlarms(alarms)
    }

    private fun renderAlarms(alarms: Set<String>) {
        container.removeAllViews()
        findViewById<TextView>(R.id.txtAlarmCount).text = alarms.size.toString()
        findViewById<TextView>(R.id.txtMedInfo).text =
            if (alarms.isEmpty())
                "No reminders yet — tap \"Add reminder time\" to get a daily notification."
            else
                "${alarms.size} daily reminder${if (alarms.size == 1) "" else "s"} active. " +
                        "Notifications ring even when the app is closed."

        val sorted = alarms.sorted()
        for (t in sorted) {
            val row = LayoutInflater.from(this)
                .inflate(R.layout.item_med_alarm, container, false)
            row.findViewById<TextView>(R.id.txtAlarmTime).text = t
            row.findViewById<ImageButton>(R.id.btnDeleteAlarm).setOnClickListener {
                val updated = prefs.getAlarms().toMutableSet()
                updated.remove(t)
                prefs.setAlarms(updated)
                cancelAlarm(t)
                renderAlarms(updated)
                Toast.makeText(this, "Reminder at $t removed", Toast.LENGTH_SHORT).show()
            }
            container.addView(row)
        }
    }

    private fun alarmIntent(time: String): PendingIntent {
        val intent = Intent(this, ReminderReceiver::class.java).apply {
            putExtra("time", time)
        }
        val code = requestCode(time)
        return PendingIntent.getBroadcast(
            this, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCode(time: String): Int {
        val (h, m) = time.split(":").map { it.toIntOrNull() ?: 0 }
        return h * 60 + m + 1
    }

    private fun cancelAlarm(time: String) {
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(alarmIntent(time))
    }

    private fun rescheduleAll(alarms: Set<String>) {
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (t in alarms) {
            val (h, m) = t.split(":").map { it.toIntOrNull() ?: 0 }
            if (h !in 0..23 || m !in 0..59) continue
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                if (before(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
            }
            // Exact single-shot alarm; the receiver posts the notification
            // and schedules the NEXT day's occurrence itself. Repeating alarms
            // get deferred for hours under app-standby on aggressive OEMs.
            val pi = alarmIntent(t)
            if (android.os.Build.VERSION.SDK_INT >= 31 && am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                @Suppress("DEPRECATION")
                am.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        }
    }
}
