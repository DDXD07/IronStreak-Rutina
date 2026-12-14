package com.ddxd.rutina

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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Locale

const val PRIVACY_URL = "https://github.com/DDXD07/IronStreak-Rutina/blob/main/PRIVACY.md"

class SettingsActivity : BaseActivity() {

    private val exportFile = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(Store.exportJson(this).toByteArray()) }
            Toast.makeText(this, "Copia guardada ✓", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo guardar la copia", Toast.LENGTH_LONG).show()
        }
    }

    private val importFile = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = try {
            contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (e: Exception) {
            null
        }
        if (text != null && Store.importJson(this, text)) {
            Scheduler.restoreAll(this)
            Toast.makeText(this, "Copia restaurada ✓", Toast.LENGTH_SHORT).show()
            recreate()
        } else {
            Toast.makeText(this, "Ese archivo no es una copia de IronStreak", Toast.LENGTH_LONG).show()
        }
    }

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

        // ----- Pro y extras -----
        findViewById<View>(R.id.cardPro).setOnClickListener {
            openWithSlide(Intent(this, ProActivity::class.java))
        }
        findViewById<View>(R.id.rowTheme).setOnClickListener {
            Sheets.theme(this) { recreate() }
        }
        findViewById<View>(R.id.rowStats).setOnClickListener {
            if (ProActivity.require(this)) openWithSlide(Intent(this, StatsActivity::class.java))
        }
        findViewById<View>(R.id.rowExport).setOnClickListener {
            if (ProActivity.require(this)) exportFile.launch("IronStreak-copia-${Store.todayKey()}.json")
        }
        findViewById<View>(R.id.rowImport).setOnClickListener {
            if (!ProActivity.require(this)) return@setOnClickListener
            MaterialAlertDialogBuilder(this)
                .setTitle("Importar copia")
                .setMessage("Se reemplazarán tu rutina, tu progreso y tus ajustes por los de la copia. ¿Continuar?")
                .setPositiveButton("Elegir archivo") { _, _ -> importFile.launch(arrayOf("application/json", "*/*")) }
                .setNegativeButton("Cancelar", null)
                .show()
        }
        findViewById<View>(R.id.rowTips).setOnClickListener {
            openWithSlide(Intent(this, ProActivity::class.java))
        }
        findViewById<View>(R.id.rowPrivacy).setOnClickListener {
            open(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))
        }
        findViewById<TextView>(R.id.txtVersion).text =
            "IronStreak ${BuildConfig.VERSION_NAME}" + if (BuildConfig.DEBUG) " · versión de pruebas" else ""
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
            Themes.color(this, if (ok) R.color.done else R.color.danger)
        )
    }

    private fun updateLabels() {
        val pro = Pro.isPro(this)
        findViewById<TextView>(R.id.txtProStatus).text =
            if (pro) "Activo ✓ · ¡gracias por tu apoyo!" else "Temas, estadísticas, historial completo y copias"
        findViewById<TextView>(R.id.txtTheme).text = Themes.current(this).name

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

    private fun requestBattery() {
        Toast.makeText(
            this, "Busca «IronStreak» y elige «No optimizar» o «Sin restricciones»",
            Toast.LENGTH_LONG
        ).show()
        val ok = open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), showError = false)
        if (!ok) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:$packageName")))
        }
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
