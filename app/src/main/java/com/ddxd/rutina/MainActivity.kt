package com.ddxd.rutina

import android.Manifest
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : BaseActivity() {

    private lateinit var adapter: RoutineAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var txtDate: TextView
    private lateinit var txtProgress: TextView
    private lateinit var txtHint: TextView
    private lateinit var txtPercent: TextView
    private lateinit var ring: CircularProgressIndicator
    private lateinit var empty: View
    private lateinit var fab: ExtendedFloatingActionButton
    private lateinit var confetti: ConfettiView

    private var shownPercent = 0
    private var percentAnim: ValueAnimator? = null
    private var firstShow = true

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            askExactAlarm()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Notifs.createChannels(this)

        txtDate = findViewById(R.id.txtDate)
        txtProgress = findViewById(R.id.txtProgress)
        txtHint = findViewById(R.id.txtHint)
        txtPercent = findViewById(R.id.txtPercent)
        ring = findViewById(R.id.ring)
        empty = findViewById(R.id.empty)
        fab = findViewById(R.id.fabAdd)
        confetti = findViewById(R.id.confetti)
        recycler = findViewById(R.id.recycler)

        adapter = RoutineAdapter(
            onToggle = { item, checked -> onToggle(item, checked) },
            onLong = { item -> editItem(item) },
            onPlay = { item -> TimerActivity.open(this, item) }
        )
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy > 6 && fab.isExtended) fab.shrink()
                else if (dy < -6 && !fab.isExtended) fab.extend()
            }
        })

        fab.setOnClickListener { openWithSlide(Intent(this, CatalogActivity::class.java)) }
        findViewById<View>(R.id.rowScore).setOnClickListener {
            openWithSlide(Intent(this, MusclesActivity::class.java))
        }
        findViewById<View>(R.id.weekRow).setOnClickListener {
            openWithSlide(Intent(this, CalendarActivity::class.java))
        }
        findViewById<View>(R.id.btnStats).setOnClickListener {
            Anim.pop(it)
            if (ProActivity.require(this)) openWithSlide(Intent(this, StatsActivity::class.java))
        }
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            it.animate().rotationBy(90f).setDuration(300).start()
            openWithSlide(Intent(this, SettingsActivity::class.java))
        }

        Anim.float(findViewById(R.id.emptyEmoji))
        if (savedInstanceState == null) {
            Anim.enter(findViewById(R.id.headerText))
            Anim.enter(findViewById(R.id.cardProgress), 90)
            Anim.enter(fab, 180)
        }

        Scheduler.scheduleReminder(this)
        Scheduler.scheduleWeekly(this)

        if (!Store.askedPermissions(this)) {
            Store.setAskedPermissions(this)
            askPermissions()
        }
    }

    override fun onResume() {
        super.onResume()
        Store.checkWeekRollover(this)?.let { rec ->
            Toast.makeText(
                this, "¡Nueva semana! La anterior quedó en el historial con un ${rec.percent}%",
                Toast.LENGTH_LONG
            ).show()
        }
        refresh()
    }

    private fun greeting(): String {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            h < 12 -> "Buenos días"
            h < 19 -> "Buenas tardes"
            else -> "Buenas noches"
        }
    }

    private fun refresh() {
        val routine = Store.todayItems(this)
        val done = Store.doneToday(this)
        adapter.submit(routine, done)
        if (firstShow && routine.isNotEmpty()) {
            recycler.scheduleLayoutAnimation()
            firstShow = false
        }

        val fmt = SimpleDateFormat("EEEE d 'de' MMMM", Locale.forLanguageTag("es-ES"))
        txtDate.text = greeting() + " · " + fmt.format(Date())

        empty.visibility = if (routine.isEmpty()) View.VISIBLE else View.GONE
        val anyRoutine = Store.getRoutine(this).isNotEmpty()
        findViewById<TextView>(R.id.emptyTitle).text = if (anyRoutine) "Hoy toca descanso" else "Arma tu rutina"
        findViewById<TextView>(R.id.emptyText).text = if (anyRoutine) {
            "No tienes ejercicios para hoy. Toca «Esta semana» para planificar tus días."
        } else {
            "Elige ejercicios por músculo y qué días de la semana los harás."
        }
        findViewById<TextView>(R.id.emptyEmoji).text = if (anyRoutine) "😌" else "🏋️"
        updateProgress(animate = true)
    }

    private fun updateProgress(animate: Boolean) {
        val routine = Store.todayItems(this)
        val done = Store.doneToday(this)
        val count = routine.count { it.id in done }
        val total = routine.size
        val pct = if (total == 0) 0 else count * 100 / total

        ring.setProgressCompat(pct, animate)
        ring.setIndicatorColor(
            Themes.color(this, if (pct == 100) R.color.done else R.color.accent)
        )
        animatePercent(pct, animate)

        txtProgress.text = when {
            total == 0 -> "Sin ejercicios"
            count == total -> "¡Completado!"
            else -> "$count de $total hechos"
        }
        val analysis = Muscles.analyze(Store.getRoutine(this))
        findViewById<TextView>(R.id.txtScoreMain).text = "${analysis.score}"
        findViewById<TextView>(R.id.txtScoreTitle).text = "Puntuación de tu rutina · ${analysis.grade}"
        val week = Store.currentWeek(this)
        WeekUi.bindStrip(findViewById(R.id.weekStrip), week, null, animate, null)
        findViewById<TextView>(R.id.txtWeek).text = "${week.percent}% · Ver semana ›"
        txtHint.text = when {
            total == 0 && Store.getRoutine(this).isNotEmpty() -> "Día de descanso"
            total == 0 -> "Toca «Añadir» para empezar"
            count == total -> "Gran trabajo hoy 🎉"
            count == 0 -> "Empecemos 💪"
            total - count == 1 -> "Solo te falta uno"
            else -> "Te faltan ${total - count}"
        }
    }

    private fun animatePercent(target: Int, animate: Boolean) {
        percentAnim?.cancel()
        if (!animate) {
            shownPercent = target
            txtPercent.text = "$target%"
            return
        }
        percentAnim = ValueAnimator.ofInt(shownPercent, target).apply {
            duration = 600
            addUpdateListener {
                shownPercent = it.animatedValue as Int
                txtPercent.text = "$shownPercent%"
            }
            start()
        }
    }

    private fun onToggle(item: RoutineItem, checked: Boolean) {
        Store.setDone(this, item.id, checked)
        if (checked && AlarmService.isRinging) {
            AlarmService.stop(this)
            Toast.makeText(this, "Alarma apagada", Toast.LENGTH_SHORT).show()
        }
        if (Store.pending(this).isEmpty()) {
            Scheduler.cancelAlarm(this)
            Notifs.cancelReminder(this)
            if (checked) celebrate()
        }
        updateProgress(animate = true)
    }

    private fun celebrate() {
        confetti.burst()
        ring.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        Anim.pop(findViewById(R.id.cardProgress), 1.04f)
    }

    private fun editItem(item: RoutineItem) {
        Sheets.amount(
            this, item.name,
            ExerciseCatalog.emojiFor(item.group) + "  " + item.group,
            item.amount, item.unit, item.days,
            onSave = { n, u, days ->
                Store.upsert(this, item.copy(amount = n, unit = u, days = days))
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
}
