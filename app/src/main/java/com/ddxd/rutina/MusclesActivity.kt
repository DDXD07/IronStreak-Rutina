package com.ddxd.rutina

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator

/** Panel 3D de músculos trabajados y puntuación de la rutina. */
class MusclesActivity : BaseActivity() {

    private lateinit var body: BodyDisplay
    private var todayOnly = false
    private var analysis: RoutineAnalysis? = null
    private var selected: Muscle? = null
    private var shownScore = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_muscles)
        todayOnly = savedInstanceState?.getBoolean("today") ?: false

        findViewById<View>(R.id.btnBack).setOnClickListener { finishWithSlide() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })

        setupBody()
        findViewById<View>(R.id.btnFront).setOnClickListener { Anim.pop(it); body.turnTo(0f) }
        findViewById<View>(R.id.btnBackView).setOnClickListener { Anim.pop(it); body.turnTo(180f) }

        val toggle = findViewById<MaterialButtonToggleGroup>(R.id.toggleView)
        toggle.check(if (todayOnly) R.id.btnToday else R.id.btnWeek)
        toggle.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            todayOnly = id == R.id.btnToday
            refresh(animateScore = false)
        }

        // leyenda: neutro → acento → intenso
        val accent = Themes.color(this, R.color.accent)
        findViewById<View>(R.id.legend).background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Themes.color(this, R.color.line), accent, BodyColors.HOT)
        ).apply { cornerRadius = 8f * resources.displayMetrics.density }

        if (savedInstanceState == null) {
            val content = findViewById<ViewGroup>(R.id.musclesContent)
            for (i in 0 until content.childCount) Anim.enter(content.getChildAt(i), i * 40L)
        }
    }

    /** OpenGL ES 3 con el modelo detallado; si no hay soporte, el dibujo por software. */
    private fun setupBody(forceSoftware: Boolean = false) {
        val holder = findViewById<android.widget.FrameLayout>(R.id.bodyHolder)
        holder.removeAllViews()
        val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
        val gl3 = am.deviceConfigurationInfo.reqGlEsVersion >= 0x30000
        body = if (gl3 && !forceSoftware) {
            MuscleGLView(this) { setupBody(forceSoftware = true); refresh(animateScore = false) }
        } else {
            Muscle3DView(this)
        }
        body.onPick = { m -> select(m, fromBody = true) }
        holder.addView(body.asView(), android.widget.FrameLayout.LayoutParams(-1, -1))
        findViewById<TextView>(R.id.txtHint).text =
            if (body is MuscleGLView) "Arrastra para girar · pellizca para acercar · toca un músculo"
            else "Arrastra para girar · toca un músculo"
    }

    override fun onPause() {
        body.pause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("today", todayOnly)
    }

    override fun onResume() {
        super.onResume()
        body.resume()
        refresh(animateScore = true)
    }

    private fun refresh(animateScore: Boolean) {
        val routine = Store.getRoutine(this)
        val a = Muscles.analyze(routine, if (todayOnly) Week.dayOfWeek() else null)
        analysis = a
        body.setIntensities(a.intensity)
        findViewById<TextView>(R.id.txtHint).text = when {
            routine.isEmpty() -> "Añade ejercicios para ver qué músculos trabajas"
            todayOnly && Store.todayItems(this).isEmpty() -> "Hoy es día de descanso 😌"
            body is MuscleGLView -> "Arrastra para girar · pellizca para acercar · toca un músculo"
            else -> "Arrastra para girar · toca un músculo"
        }
        bindScore(a, animateScore)
        bindTips(a)
        bindMuscleList(a)
        select(selected, fromBody = false, turn = false)
    }

    // ---------- músculo seleccionado ----------

    private fun level(t: Float) = when {
        t <= 0.02f -> "Sin trabajo"
        t < 0.35f -> "Bajo"
        t < 0.7f -> "Medio"
        else -> "Alto"
    }

    private fun select(m: Muscle?, fromBody: Boolean, turn: Boolean = true) {
        selected = m
        if (!fromBody) body.highlight = m
        val a = analysis ?: return
        val name = findViewById<TextView>(R.id.txtMuscle)
        val lvl = findViewById<TextView>(R.id.txtMuscleLevel)
        val bar = findViewById<LinearProgressIndicator>(R.id.muscleBar)
        val ex = findViewById<TextView>(R.id.txtMuscleEx)
        val add = findViewById<Button>(R.id.btnMuscleAdd)
        if (m == null) {
            name.text = "Toca un músculo"
            lvl.text = ""
            bar.setProgressCompat(0, true)
            ex.text = "Verás cuánto lo trabajas y con qué ejercicios."
            add.visibility = View.GONE
            return
        }
        if (turn && !fromBody) body.turnTo(if (m.back) 180f else 0f)
        val t = a.intensity[m.ordinal]
        name.text = m.label
        lvl.text = level(t)
        bar.setIndicatorColor(BodyColors.heat(t.coerceAtLeast(0.3f), Themes.color(this, R.color.line), Themes.color(this, R.color.accent), BodyColors.HOT))
        bar.setProgressCompat((t * 100).toInt(), true)
        val list = a.exercises[m.ordinal]
        val when_ = if (todayOnly) "hoy" else "esta semana"
        ex.text = if (list.isEmpty()) {
            "Ningún ejercicio de tu rutina lo trabaja $when_."
        } else {
            "Lo trabajan $when_: " + list.take(5).joinToString(", ") + if (list.size > 5) " y ${list.size - 5} más" else ""
        }
        add.visibility = View.VISIBLE
        add.text = if (list.isEmpty()) "Añadir ejercicios de ${m.label.lowercase()}" else "Ver más ejercicios de ${m.label.lowercase()}"
        add.setOnClickListener { openCatalog(m.group) }
        Anim.pop(findViewById(R.id.cardInfo), 1.02f)
    }

    // ---------- puntuación ----------

    private fun bindScore(a: RoutineAnalysis, animate: Boolean) {
        val ring = findViewById<CircularProgressIndicator>(R.id.scoreRing)
        val txt = findViewById<TextView>(R.id.txtScore)
        val color = when {
            a.score >= 75 -> Themes.color(this, R.color.done)
            a.score >= 40 -> Themes.color(this, R.color.accent)
            else -> BodyColors.HOT
        }
        ring.setIndicatorColor(color)
        ring.setProgressCompat(a.score, animate)
        if (animate) {
            ValueAnimator.ofInt(shownScore, a.score).apply {
                duration = 900
                addUpdateListener { txt.text = "${it.animatedValue}" }
                start()
            }
        } else {
            txt.text = "${a.score}"
        }
        shownScore = a.score
        findViewById<TextView>(R.id.txtGrade).text = a.grade
        findViewById<TextView>(R.id.txtScoreSub).text = if (a.trainingDays == 0) {
            "Añade ejercicios a tu semana para obtener una puntuación."
        } else {
            "${a.trainingDays} días activos · ${a.cardioDays} de cardio · ${a.mobilityDays} de movilidad"
        }

        val list = findViewById<LinearLayout>(R.id.partsList)
        list.removeAllViews()
        a.parts.forEachIndexed { i, p ->
            val row = layoutInflater.inflate(R.layout.item_group_stat, list, false)
            row.findViewById<TextView>(R.id.txtGroup).text = p.label
            row.findViewById<TextView>(R.id.txtCount).text = "${p.points}/${p.max}"
            val bar = row.findViewById<LinearProgressIndicator>(R.id.bar)
            list.addView(row)
            val pct = if (p.max == 0) 0 else p.points * 100 / p.max
            if (animate) bar.postDelayed({ bar.setProgressCompat(pct, true) }, 250L + i * 70L) else bar.setProgressCompat(pct, false)
        }
    }

    private fun bindTips(a: RoutineAnalysis) {
        val list = findViewById<LinearLayout>(R.id.tipsList)
        list.removeAllViews()
        if (a.tips.isEmpty()) {
            val row = layoutInflater.inflate(R.layout.item_tip, list, false)
            row.findViewById<TextView>(R.id.tipIcon).text = "🏆"
            row.findViewById<TextView>(R.id.tipText).text = "¡Tu rutina está muy completa! Mantén la constancia."
            row.findViewById<View>(R.id.tipAdd).visibility = View.GONE
            list.addView(row)
            return
        }
        for (t in a.tips) {
            val row = layoutInflater.inflate(R.layout.item_tip, list, false)
            row.findViewById<TextView>(R.id.tipText).text = t.text
            val btn = row.findViewById<Button>(R.id.tipAdd)
            if (t.group != null) {
                btn.setOnClickListener { openCatalog(t.group) }
            } else {
                btn.text = "Mi semana"
                btn.setOnClickListener { openWithSlide(Intent(this, CalendarActivity::class.java)) }
            }
            list.addView(row)
        }
    }

    private fun bindMuscleList(a: RoutineAnalysis) {
        val list = findViewById<LinearLayout>(R.id.musclesList)
        list.removeAllViews()
        val sorted = Muscle.values().sortedByDescending { a.intensity[it.ordinal] }
        for (m in sorted) {
            val t = a.intensity[m.ordinal]
            val row = layoutInflater.inflate(R.layout.item_group_stat, list, false)
            row.findViewById<TextView>(R.id.txtGroup).text = m.label
            row.findViewById<TextView>(R.id.txtCount).text = level(t)
            val bar = row.findViewById<LinearProgressIndicator>(R.id.bar)
            bar.setIndicatorColor(BodyColors.heat(t.coerceAtLeast(0.3f), Themes.color(this, R.color.line), Themes.color(this, R.color.accent), BodyColors.HOT))
            bar.setProgressCompat((t * 100).toInt(), false)
            row.isClickable = true
            row.background = androidx.core.content.ContextCompat.getDrawable(
                this, android.util.TypedValue().let {
                    theme.resolveAttribute(android.R.attr.selectableItemBackground, it, true); it.resourceId
                }
            )
            row.setOnClickListener {
                select(m, fromBody = false)
                findViewById<android.widget.ScrollView>(R.id.scroll).smoothScrollTo(0, 0)
            }
            list.addView(row)
        }
    }

    private fun openCatalog(group: String) {
        openWithSlide(Intent(this, CatalogActivity::class.java).putExtra(CatalogActivity.EXTRA_GROUP, group))
    }
}
