package com.ddxd.rutina

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private val delays = intArrayOf(1, 5, 10, 15, 30, 45, 60, 90, 120, 180)

    private lateinit var txtTime: TextView
    private lateinit var txtDelay: TextView
    private lateinit var swAlarm: MaterialSwitch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        txtTime = findViewById(R.id.txtTime)
        txtDelay = findViewById(R.id.txtDelay)
        swAlarm = findViewById(R.id.swAlarm)

        findViewById<View>(R.id.btnBack).setOnClickListener { finishWithSlide() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })

        // entrada escalonada de las secciones
        val content = findViewById<ViewGroup>(R.id.settingsContent)
        if (savedInstanceState == null) {
            for (i in 0 until content.childCount) Anim.enter(content.getChildAt(i), i * 50L)
        }

        findViewById<View>(R.id.rowTime).setOnClickListener { pickTime() }

        swAlarm.isChecked = Store.alarmEnabled(this)
        swAlarm.setOnCheckedChangeListener { _, on ->
            Store.setAlarmEnabled(this, on)
            if (!on) Scheduler.cancelAlarm(this)
            updateLabels()
        }
        findViewById<View>(R.id.rowAlarm).setOnClickListener { swAlarm.toggle() }

        findViewById<View>(R.id.rowDelay).setOnClickListener {
            if (!Store.alarmEnabled(this)) return@setOnClickListener
            val labels = delays.map { "$it minutos" }.toTypedArray()
            val current = delays.indexOf(Store.alarmDelay(this)).coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle("Esperar antes de sonar")
                .setSingleChoiceItems(labels, current) { d, which ->
                    Store.setAlarmDelay(this, delays[which])
                    updateLabels()
                    Anim.pop(txtDelay)
                    d.dismiss()
                }
                .show()
        }

        findViewById<View>(R.id.rowTest).setOnClickListener {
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

        findViewById<View>(R.id.rowNotif).setOnClickListener {
            open(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }

        val rowExact = findViewById<View>(R.id.rowExact)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rowExact.setOnClickListener {
                open(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:$packageName"))
                )
            }
        }

        val rowFull = findViewById<View>(R.id.rowFull)
        if (Build.VERSION.SDK_INT >= 34) {
            rowFull.setOnClickListener {
                open(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                        .setData(Uri.parse("package:$packageName"))
                )
            }
        }

        findViewById<View>(R.id.rowBattery).setOnClickListener { requestBattery() }
    }

    override fun onResume() {
        super.onResume()
        updateLabels()
    }

    private fun pickTime() {
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(Store.reminderHour(this))
            .setMinute(Store.reminderMinute(this))
            .setTitleText("Hora del recordatorio")
            .build()
        picker.addOnPositiveButtonClickListener {
            Store.setReminder(this, picker.hour, picker.minute)
            Scheduler.scheduleReminder(this)
            updateLabels()
            Anim.pop(txtTime)
            Toast.makeText(
                this, "Te recordaremos cada día a las ${hhmm(picker.hour, picker.minute)}",
                Toast.LENGTH_SHORT
            ).show()
        }
        picker.show(supportFragmentManager, "hora")
    }

    private fun hhmm(h: Int, m: Int) = String.format(Locale.US, "%02d:%02d", h, m)

    private fun status(v: TextView, ok: Boolean, warn: Boolean = false) {
        v.text = if (ok) "Activado" else if (warn) "Revisar" else "Desactivado"
        v.setTextColor(
            ContextCompat.getColor(this, if (ok) R.color.done else R.color.danger)
        )
    }

    private fun updateLabels() {
        txtTime.text = hhmm(Store.reminderHour(this), Store.reminderMinute(this))
        txtDelay.text = "${Store.alarmDelay(this)} min"
        val alarmOn = Store.alarmEnabled(this)
        findViewById<View>(R.id.rowDelay).alpha = if (alarmOn) 1f else 0.4f

        status(findViewById(R.id.txtNotif), NotificationManagerCompat.from(this).areNotificationsEnabled())
        status(findViewById(R.id.txtExact), Scheduler.canExact(this))

        val txtFull = findViewById<TextView>(R.id.txtFull)
        if (Build.VERSION.SDK_INT >= 34) {
            val nm = getSystemService(NotificationManager::class.java)
            status(txtFull, nm != null && nm.canUseFullScreenIntent())
        } else {
            status(txtFull, true)
        }

        val pm = getSystemService(PowerManager::class.java)
        status(findViewById(R.id.txtBattery), pm != null && pm.isIgnoringBatteryOptimizations(packageName), warn = true)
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
}
