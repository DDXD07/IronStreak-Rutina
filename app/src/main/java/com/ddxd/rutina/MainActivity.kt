package com.ddxd.rutina

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: RoutineAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var txtDate: TextView
    private lateinit var txtProgress: TextView
    private lateinit var txtEmpty: TextView
    private lateinit var progress: ProgressBar

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            askExactAlarm()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        title = "Rutina de hoy"
        Notifs.createChannels(this)

        txtDate = findViewById(R.id.txtDate)
        txtProgress = findViewById(R.id.txtProgress)
        txtEmpty = findViewById(R.id.txtEmpty)
        progress = findViewById(R.id.progress)
        recycler = findViewById(R.id.recycler)

        adapter = RoutineAdapter(
            onToggle = { item, checked -> onToggle(item, checked) },
            onLong = { item -> editItem(item) }
        )
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<View>(R.id.fabAdd).setOnClickListener {
            startActivity(Intent(this, CatalogActivity::class.java))
        }

        Scheduler.scheduleReminder(this)

        if (!Store.askedPermissions(this)) {
            Store.setAskedPermissions(this)
            askPermissions()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val routine = Store.getRoutine(this)
        val done = Store.doneToday(this)
        adapter.submit(routine, done)

        val fmt = SimpleDateFormat("EEEE d 'de' MMMM", Locale.forLanguageTag("es-ES"))
        txtDate.text = fmt.format(Date()).replaceFirstChar { it.uppercase() }

        val count = routine.count { it.id in done }
        progress.max = maxOf(1, routine.size)
        progress.progress = count
        txtProgress.text = when {
            routine.isEmpty() -> "Elige tus ejercicios para empezar"
            count == routine.size -> "¡Rutina completada! $count de ${routine.size} 💪"
            else -> "$count de ${routine.size} completados"
        }
        txtEmpty.visibility = if (routine.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun onToggle(item: RoutineItem, checked: Boolean) {
        Store.setDone(this, item.id, checked)
        if (checked && AlarmService.isRinging) {
            AlarmService.stop(this)
            Toast.makeText(this, "¡Bien! Alarma apagada", Toast.LENGTH_SHORT).show()
        }
        if (Store.pending(this).isEmpty()) {
            Scheduler.cancelAlarm(this)
            Notifs.cancelReminder(this)
            if (checked) {
                Toast.makeText(this, "¡Rutina de hoy completada! 💪🔥", Toast.LENGTH_LONG).show()
            }
        }
        recycler.post { refresh() }
    }

    private fun editItem(item: RoutineItem) {
        Dialogs.amount(
            this, item.name, item.amount, item.unit,
            onSave = { n, u ->
                Store.upsert(this, item.copy(amount = n, unit = u))
                refresh()
            },
            onRemove = {
                Store.remove(this, item.id)
                refresh()
            }
        )
    }

    // ---------- Permisos ----------

    private fun askPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            askExactAlarm()
        }
    }

    private fun askExactAlarm() {
        if (Scheduler.canExact(this) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Scheduler.scheduleReminder(this)
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Permitir alarmas")
            .setMessage("Para que el recordatorio y la alarma suenen a la hora exacta, permite «Alarmas y recordatorios» en la siguiente pantalla.")
            .setPositiveButton("Abrir ajustes") { _, _ ->
                try {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:$packageName"))
                    )
                } catch (e: Exception) {
                    Toast.makeText(this, "Ábrelo desde Ajustes de la app", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Ahora no", null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_settings) {
            startActivity(Intent(this, SettingsActivity::class.java))
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
