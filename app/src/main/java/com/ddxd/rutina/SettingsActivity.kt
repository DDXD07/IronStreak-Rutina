package com.ddxd.rutina

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.NotificationManagerCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private val delays = intArrayOf(1, 5, 10, 15, 30, 45, 60, 90, 120, 180)

    private lateinit var btnTime: Button
    private lateinit var btnDelay: Button
    private lateinit var swAlarm: SwitchCompat
    private lateinit var txtStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        title = "Ajustes"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        btnTime = findViewById(R.id.btnTime)
        btnDelay = findViewById(R.id.btnDelay)
        swAlarm = findViewById(R.id.swAlarm)
        txtStatus = findViewById(R.id.txtPermStatus)

        btnTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                Store.setReminder(this, h, m)
                Scheduler.scheduleReminder(this)
                updateLabels()
                Toast.makeText(this, "Recordatorio diario a las ${hhmm(h, m)}", Toast.LENGTH_SHORT).show()
            }, Store.reminderHour(this), Store.reminderMinute(this), true).show()
        }

        swAlarm.isChecked = Store.alarmEnabled(this)
        swAlarm.setOnCheckedChangeListener { _, on ->
            Store.setAlarmEnabled(this, on)
            if (!on) Scheduler.cancelAlarm(this)
            updateLabels()
        }

        btnDelay.setOnClickListener {
            val labels = delays.map { "$it minutos" }.toTypedArray()
            val current = delays.indexOf(Store.alarmDelay(this)).coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle("¿Cuánto esperar tras el recordatorio antes de sonar la alarma?")
                .setSingleChoiceItems(labels, current) { d, which ->
                    Store.setAlarmDelay(this, delays[which])
                    updateLabels()
                    d.dismiss()
                }
                .show()
        }

        findViewById<Button>(R.id.btnTest).setOnClickListener {
            if (Store.pending(this).isEmpty()) {
                Toast.makeText(
                    this,
                    "Necesitas al menos un ejercicio pendiente hoy para probar la alarma",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                AlarmService.start(this)
            }
        }

        findViewById<Button>(R.id.btnNotif).setOnClickListener {
            open(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }

        val btnExact = findViewById<Button>(R.id.btnExact)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btnExact.setOnClickListener {
                open(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:$packageName"))
                )
            }
        } else {
            btnExact.visibility = View.GONE
        }

        val btnFull = findViewById<Button>(R.id.btnFull)
        if (Build.VERSION.SDK_INT >= 34) {
            btnFull.setOnClickListener {
                open(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                        .setData(Uri.parse("package:$packageName"))
                )
            }
        } else {
            btnFull.visibility = View.GONE
        }

        findViewById<Button>(R.id.btnBattery).setOnClickListener { requestBattery() }
    }

    override fun onResume() {
        super.onResume()
        updateLabels()
    }

    private fun hhmm(h: Int, m: Int) = String.format(Locale.US, "%02d:%02d", h, m)

    private fun updateLabels() {
        btnTime.text = "Hora del recordatorio: " + hhmm(Store.reminderHour(this), Store.reminderMinute(this))
        btnDelay.text = "Sonar la alarma ${Store.alarmDelay(this)} min después si no la hice"
        btnDelay.isEnabled = Store.alarmEnabled(this)

        val sb = StringBuilder()
        sb.append(if (NotificationManagerCompat.from(this).areNotificationsEnabled()) "✅" else "❌")
            .append(" Notificaciones\n")
        sb.append(if (Scheduler.canExact(this)) "✅" else "❌").append(" Alarmas exactas\n")
        if (Build.VERSION.SDK_INT >= 34) {
            val nm = getSystemService(NotificationManager::class.java)
            sb.append(if (nm != null && nm.canUseFullScreenIntent()) "✅" else "❌")
                .append(" Alarma en pantalla completa\n")
        }
        val pm = getSystemService(PowerManager::class.java)
        sb.append(if (pm != null && pm.isIgnoringBatteryOptimizations(packageName)) "✅" else "⚠️")
            .append(" Sin optimización de batería")
        txtStatus.text = sb.toString()
    }

    @SuppressLint("BatteryLife")
    private fun requestBattery() {
        val ok = open(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:$packageName")),
            showError = false
        )
        if (!ok) open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    private fun open(intent: Intent, showError: Boolean = true): Boolean = try {
        startActivity(intent)
        true
    } catch (e: Exception) {
        if (showError) {
            Toast.makeText(this, "No se pudo abrir. Búscalo en Ajustes > Apps", Toast.LENGTH_LONG).show()
        }
        false
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
