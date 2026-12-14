package com.ddxd.rutina

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.progressindicator.LinearProgressIndicator

/** «Mi semana»: qué toca cada día y el progreso de la semana actual. */
class CalendarActivity : AppCompatActivity() {

    private lateinit var adapter: RoutineAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var strip: LinearLayout
    private var selected = Week.dayOfWeek()
    private var firstShow = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar)
        selected = savedInstanceState?.getInt("day") ?: Week.dayOfWeek()

        strip = findViewById(R.id.weekStrip)
        recycler = findViewById(R.id.recyclerDay)
        adapter = RoutineAdapter(
            onToggle = { item, checked -> onToggle(item, checked) },
            onLong = { item -> edit(item) },
            onPlay = { item -> if (selected == Week.dayOfWeek()) TimerActivity.open(this, item) else edit(item) }
        )
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<View>(R.id.btnBack).setOnClickListener { finishWithSlide() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })
        findViewById<View>(R.id.btnHistory).setOnClickListener {
            openWithSlide(Intent(this, HistoryActivity::class.java))
        }
        findViewById<View>(R.id.btnAddDay).setOnClickListener {
            openWithSlide(Intent(this, CatalogActivity::class.java).putExtra(CatalogActivity.EXTRA_DAY, selected))
        }
        if (savedInstanceState == null) Anim.enter(findViewById(R.id.cardWeek))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("day", selected)
    }

    override fun onResume() {
        super.onResume()
        Store.checkWeekRollover(this)
        refresh(animate = true)
    }

    private fun refresh(animate: Boolean) {
        val rec = Store.currentWeek(this)
        findViewById<TextView>(R.id.txtRange).text = Week.rangeLabel(rec.start) + " · se reinicia el lunes"
        findViewById<TextView>(R.id.txtWeekTotal).text = "${rec.totalDone} de ${rec.totalPlanned} ejercicios"
        findViewById<TextView>(R.id.txtWeekPct).text = "${rec.percent}%"
        findViewById<LinearProgressIndicator>(R.id.weekBar).setProgressCompat(rec.percent, animate)
        WeekUi.bindStrip(strip, rec, selected, animate) { day ->
            if (day != selected) {
                selected = day
                refresh(animate = false)
                recycler.scheduleLayoutAnimation()
            }
        }

        val today = Week.dayOfWeek()
        val key = Week.dayKeys(rec.start)[selected - 1]
        val items = Store.itemsFor(this, selected)
        val done = Store.doneOn(this, key)
        adapter.submit(items, done)
        if (firstShow) {
            recycler.scheduleLayoutAnimation()
            firstShow = false
        }

        val name = Week.NAMES[selected - 1]
        findViewById<TextView>(R.id.txtDayTitle).text =
            if (selected == today) "Hoy · $name" else "$name ${Week.dayNumber(key)}"
        findViewById<TextView>(R.id.txtDayCount).text =
            if (items.isEmpty()) "" else "${rec.done[selected - 1]} de ${items.size}"
        findViewById<TextView>(R.id.txtDayHint).text = when {
            items.isEmpty() -> ""
            selected == today -> "Toca para marcar · mantén pulsado para editar"
            selected < today -> "Día pasado · toca un ejercicio para cambiar sus días"
            else -> "Próximo · toca un ejercicio para cambiar sus días"
        }
        findViewById<View>(R.id.txtDayEmpty).visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.btnAddDay).text = "Añadir ejercicios al ${name.lowercase()}"
    }

    private fun onToggle(item: RoutineItem, checked: Boolean) {
        if (selected != Week.dayOfWeek()) {
            // solo se puede marcar el día de hoy: en otros días el toque abre la edición
            refresh(animate = false)
            edit(item)
            return
        }
        if (checked) markDone(this, item.id) else Store.setDone(this, item.id, false)
        recycler.post { refresh(animate = true) }
    }

    private fun edit(item: RoutineItem) {
        Sheets.amount(
            this, item.name,
            ExerciseCatalog.emojiFor(item.group) + "  " + item.group,
            item.amount, item.unit, item.days,
            onSave = { n, u, days ->
                Store.upsert(this, item.copy(amount = n, unit = u, days = days))
                refresh(animate = true)
            },
            onRemove = {
                Store.remove(this, item.id)
                refresh(animate = true)
            }
        )
    }
}
