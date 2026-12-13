package com.ddxd.rutina

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import kotlin.math.ceil

/**
 * Cronómetro de un ejercicio:
 *  - por tiempo: cuenta atrás con el tiempo que puso el usuario;
 *  - guiado (Kegel, etc.): series de «contrae / relaja».
 * Al terminar marca el ejercicio como hecho.
 */
class TimerActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_ID = "id"
        private const val PREP_MS = 3000L

        fun open(act: android.app.Activity, item: RoutineItem) {
            act.openWithSlide(Intent(act, TimerActivity::class.java).putExtra(EXTRA_ID, item.id))
        }
    }

    private data class Seg(val label: String, var ms: Long, val work: Boolean, val round: Int)

    private lateinit var item: RoutineItem
    private var guided: Guided? = null
    private var timed = true           // false = por repeticiones (sin cronómetro)
    private lateinit var figure: FigureView
    private val segs = mutableListOf<Seg>()
    private var totalMs = 0L

    // estado del reloj
    private var elapsedBefore = 0L      // ms acumulados antes de la última pausa
    private var runStartedAt = 0L       // SystemClock.elapsedRealtime() al reanudar
    private var running = false
    private var finished = false
    private var prepEndsAt = 0L         // cuenta 3-2-1 antes de empezar
    private var lastSeg = -1
    private var lastSecShown = -1L

    private lateinit var ring: CircularProgressIndicator
    private lateinit var ringBox: View
    private lateinit var txtPhase: TextView
    private lateinit var txtTime: TextView
    private lateinit var txtRound: TextView
    private lateinit var btnPlay: MaterialButton
    private lateinit var btnAdd: MaterialButton
    private lateinit var confetti: ConfettiView

    private val handler = Handler(Looper.getMainLooper())
    private var tone: ToneGenerator? = null
    private val ticker = object : Runnable {
        override fun run() {
            tick()
            if (running || prepEndsAt > 0L) handler.postDelayed(this, 40)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_timer)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val id = intent.getStringExtra(EXTRA_ID)
        val found = Store.getRoutine(this).firstOrNull { it.id == id }
        if (found == null) {
            finish()
            return
        }
        item = found
        guided = ExerciseCatalog.guidedFor(item)
        timed = ExerciseCatalog.hasTimer(item)
        buildSegments()

        ring = findViewById(R.id.ring)
        ringBox = findViewById(R.id.ringBox)
        txtPhase = findViewById(R.id.txtPhase)
        txtTime = findViewById(R.id.txtTime)
        txtRound = findViewById(R.id.txtRound)
        btnPlay = findViewById(R.id.btnPlay)
        btnAdd = findViewById(R.id.btnAdd)
        confetti = findViewById(R.id.confetti)
        figure = findViewById(R.id.figure)
        val move = Moves.forItem(item.name, item.group)
        figure.move = move

        findViewById<TextView>(R.id.txtTitle).text = item.name
        val g = guided
        findViewById<TextView>(R.id.txtSub).text = if (g != null) {
            "${item.amount} series · ${g.workSec} s ${g.workLabel.lowercase()} / ${g.restSec} s ${g.restLabel.lowercase()}"
        } else {
            "${item.amount} ${item.unit.largo}"
        }
        findViewById<TextView>(R.id.txtTip).text =
            g?.tip ?: move.cues.joinToString("\n") { "• $it" }
        if (g != null) btnAdd.visibility = View.INVISIBLE
        if (!timed) {
            btnAdd.visibility = View.INVISIBLE
            findViewById<View>(R.id.btnReset).visibility = View.INVISIBLE
            btnPlay.setIconResource(R.drawable.ic_check)
        }

        btnPlay.setOnClickListener {
            Anim.pop(it, 1.08f)
            when {
                finished -> finishWithSlide()
                !timed -> complete(silent = false)
                running || prepEndsAt > 0L -> pause()
                else -> start()
            }
        }
        findViewById<View>(R.id.btnReset).setOnClickListener {
            Anim.pop(it)
            it.animate().rotationBy(-360f).setDuration(450).start()
            reset()
        }
        btnAdd.setOnClickListener {
            Anim.pop(it)
            if (segs.isNotEmpty() && !finished) {
                segs[0].ms += 10_000L
                totalMs += 10_000L
                render()
            }
        }
        findViewById<View>(R.id.btnBack).setOnClickListener { finishWithSlide() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })

        try {
            tone = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
        } catch (e: Exception) {
            tone = null
        }

        if (timed) render() else renderReps()
        if (item.id in Store.doneToday(this)) {
            txtRound.text = "Ya lo hiciste hoy"
        }
        Anim.enter(ringBox)
    }

    private fun buildSegments() {
        segs.clear()
        val g = guided
        if (g != null) {
            for (r in 1..item.amount) {
                segs.add(Seg(g.workLabel, g.workSec * 1000L, true, r))
                if (r < item.amount) segs.add(Seg(g.restLabel, g.restSec * 1000L, false, r))
            }
        } else {
            val ms = when (item.unit) {
                Medida.MIN -> item.amount * 60_000L
                else -> item.amount * 1000L
            }
            segs.add(Seg("En marcha", ms, true, 1))
        }
        totalMs = segs.sumOf { it.ms }
    }

    private fun elapsed(): Long =
        elapsedBefore + if (running) SystemClock.elapsedRealtime() - runStartedAt else 0L

    // ---------- control ----------

    private fun start() {
        if (elapsedBefore == 0L) {
            // cuenta atrás 3-2-1
            prepEndsAt = SystemClock.elapsedRealtime() + PREP_MS
            lastSecShown = -1L
        } else {
            resumeClock()
        }
        btnPlay.setIconResource(R.drawable.ic_pause)
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun resumeClock() {
        prepEndsAt = 0L
        runStartedAt = SystemClock.elapsedRealtime()
        running = true
    }

    private fun pause() {
        if (prepEndsAt > 0L) {
            prepEndsAt = 0L
        } else {
            elapsedBefore = elapsed()
            running = false
        }
        handler.removeCallbacks(ticker)
        btnPlay.setIconResource(R.drawable.ic_play)
        figure.glowTarget = null
        txtPhase.text = "En pausa"
        ringBox.animate().scaleX(1f).scaleY(1f).setDuration(300).start()
    }

    private fun reset() {
        handler.removeCallbacks(ticker)
        running = false
        finished = false
        prepEndsAt = 0L
        elapsedBefore = 0L
        lastSeg = -1
        lastSecShown = -1L
        buildSegments()
        figure.glowTarget = null
        btnPlay.setIconResource(R.drawable.ic_play)
        btnPlay.text = ""
        ring.setIndicatorColor(ContextCompat.getColor(this, R.color.accent))
        ringBox.animate().scaleX(1f).scaleY(1f).setDuration(300).start()
        render()
    }

    // ---------- dibujo ----------

    private fun renderReps() {
        ring.setProgressCompat(1000, false)
        ring.setIndicatorColor(ContextCompat.getColor(this, R.color.accent_soft))
        txtPhase.text = "Objetivo"
        txtTime.text = item.amount.toString()
        txtRound.text = item.unit.largo
    }

    private fun fmt(ms: Long): String {
        val s = ceil(ms / 1000.0).toLong().coerceAtLeast(0L)
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
    }

    private fun tick() {
        if (prepEndsAt > 0L) {
            val left = prepEndsAt - SystemClock.elapsedRealtime()
            if (left <= 0L) {
                beep(ToneGenerator.TONE_PROP_BEEP2, 250)
                resumeClock()
            } else {
                val sec = ceil(left / 1000.0).toLong()
                txtPhase.text = "Prepárate"
                txtTime.text = sec.toString()
                ring.setProgressCompat(((left * 1000) / PREP_MS).toInt(), false)
                if (sec != lastSecShown) {
                    lastSecShown = sec
                    beep(ToneGenerator.TONE_PROP_BEEP, 120)
                    Anim.pop(txtTime, 1.25f)
                }
                return
            }
        }
        if (!running) return
        if (elapsed() >= totalMs) {
            complete(silent = false)
            return
        }
        render()
    }

    /** Pinta el estado según el tiempo transcurrido. */
    private fun render() {
        val e = elapsed().coerceAtMost(totalMs)
        var acc = 0L
        var idx = 0
        while (idx < segs.size - 1 && e >= acc + segs[idx].ms) {
            acc += segs[idx].ms
            idx++
        }
        val seg = segs[idx]
        val inSeg = e - acc
        val left = seg.ms - inSeg

        val g = guided
        if (g != null) {
            ring.setProgressCompat(((left * 1000) / seg.ms).toInt(), false)
            txtRound.text = "Serie ${seg.round} de ${item.amount}"
        } else {
            val leftTotal = totalMs - e
            ring.setProgressCompat(((leftTotal * 1000) / totalMs).toInt(), false)
            if (running) txtRound.text = "de ${fmt(totalMs)}"
        }
        txtTime.text = fmt(left)
        if (running) txtPhase.text = seg.label else if (elapsedBefore == 0L) txtPhase.text = "Listo para empezar"

        if (running && idx != lastSeg) {
            val first = lastSeg == -1
            lastSeg = idx
            onPhase(seg, first)
        }
        // pitidos en los 3 últimos segundos (modo por tiempo)
        if (running && g == null) {
            val sec = ceil(left / 1000.0).toLong()
            if (sec != lastSecShown) {
                lastSecShown = sec
                if (sec in 1..3) beep(ToneGenerator.TONE_PROP_BEEP, 100)
            }
        }
    }

    private fun onPhase(seg: Seg, first: Boolean) {
        val color = if (seg.work) R.color.accent else R.color.done
        ring.setIndicatorColor(ContextCompat.getColor(this, color))
        txtPhase.setTextColor(ContextCompat.getColor(this, color))
        if (guided != null) {
            figure.glowTarget = if (seg.work) 1f else 0f
            // el anillo «se infla» al contraer y se relaja al soltar
            val target = if (seg.work) 1.07f else 0.95f
            ringBox.animate().scaleX(target).scaleY(target).setDuration(seg.ms.coerceAtMost(1500L)).start()
            if (!first) {
                beep(if (seg.work) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 150)
                vibrate(60)
            }
            Anim.pop(txtPhase, 1.12f)
        }
    }

    // ---------- fin ----------

    private fun complete(silent: Boolean) {
        if (finished) return
        finished = true
        running = false
        prepEndsAt = 0L
        elapsedBefore = totalMs
        handler.removeCallbacks(ticker)
        Scheduler.cancelTimerDone(this)

        markDone(this, item.id)

        figure.glowTarget = null
        ring.setProgressCompat(1000, true)
        ring.setIndicatorColor(ContextCompat.getColor(this, R.color.done))
        txtPhase.setTextColor(ContextCompat.getColor(this, R.color.done))
        txtPhase.text = "Completado"
        txtTime.text = if (timed) "¡Listo!" else "✓"
        txtRound.text = "Marcado como hecho ✓"
        btnPlay.setIconResource(R.drawable.ic_check)
        ringBox.animate().scaleX(1f).scaleY(1f).setDuration(300).start()
        Anim.pop(ringBox, 1.08f)

        if (!silent) {
            try {
                RingtoneManager.getRingtone(
                    this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                )?.play()
            } catch (e: Exception) {
            }
            vibrate(400)
            confetti.post { confetti.burst() }
        }
    }

    private fun beep(type: Int, ms: Int) {
        try {
            tone?.startTone(type, ms)
        } catch (e: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(ms: Long) {
        try {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {
        }
    }

    // ---------- segundo plano ----------

    override fun onStart() {
        super.onStart()
        if (!::item.isInitialized) return
        Scheduler.cancelTimerDone(this)
        if (running && elapsed() >= totalMs) {
            // terminó mientras estabas fuera: ya sonó la notificación
            complete(silent = true)
        } else if (running || prepEndsAt > 0L) {
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!::item.isInitialized) return
        if (running && !finished && !isFinishing) {
            val left = totalMs - elapsed()
            Scheduler.scheduleTimerDone(this, System.currentTimeMillis() + left, item.id, item.name)
        }
        handler.removeCallbacks(ticker)
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        tone?.release()
        tone = null
        super.onDestroy()
    }
}

/** Marca un ejercicio como hecho y apaga la alarma si estaba sonando. */
fun markDone(ctx: Context, id: String) {
    Store.setDone(ctx, id, true)
    if (AlarmService.isRinging) AlarmService.stop(ctx)
    if (Store.pending(ctx).isEmpty()) {
        Scheduler.cancelAlarm(ctx)
        Notifs.cancelReminder(ctx)
    }
}
