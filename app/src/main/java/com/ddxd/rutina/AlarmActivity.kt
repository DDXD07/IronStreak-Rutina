package com.ddxd.rutina

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Pantalla de alarma: muestra los ejercicios pendientes.
 * La alarma solo se apaga al marcar al menos uno como hecho.
 */
class AlarmActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RING = "ring"
    }

    private lateinit var adapter: RoutineAdapter
    private var finishing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_alarm)

        Anim.pulse(findViewById(R.id.pulse1), 0)
        Anim.pulse(findViewById(R.id.pulse2), 900)
        Anim.ring(findViewById(R.id.bell))
        Anim.enter(findViewById(R.id.alarmTitle), 100)

        adapter = RoutineAdapter(onToggle = { item, checked -> if (checked) onDone(item) })
        val recycler = findViewById<RecyclerView>(R.id.recyclerAlarm)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (AlarmService.isRinging) {
                    Toast.makeText(
                        this@AlarmActivity,
                        "Marca un ejercicio como hecho para apagar la alarma",
                        Toast.LENGTH_SHORT
                    ).show()
                    Anim.pop(findViewById(R.id.bell), 1.15f)
                } else {
                    finish()
                }
            }
        })

        // Si el sistema bloqueó el servicio en segundo plano, se inicia desde aquí.
        if (savedInstanceState == null &&
            intent?.getBooleanExtra(EXTRA_RING, false) == true &&
            !AlarmService.isRinging &&
            Store.pending(this).isNotEmpty()
        ) {
            AlarmService.start(this)
        }
    }

    override fun onResume() {
        super.onResume()
        if (finishing) return
        val pending = Store.pending(this)
        if (pending.isEmpty()) {
            AlarmService.stop(this)
            finish()
            return
        }
        adapter.submit(pending, emptySet())
    }

    private fun onDone(item: RoutineItem) {
        if (finishing) return
        finishing = true
        Store.setDone(this, item.id, true)
        AlarmService.stop(this)
        if (Store.pending(this).isEmpty()) {
            Scheduler.cancelAlarm(this)
            Notifs.cancelReminder(this)
        }
        Toast.makeText(this, "¡Bien hecho! Alarma apagada 💪", Toast.LENGTH_LONG).show()
        // deja ver la animación del check antes de cerrar
        window.decorView.postDelayed({
            window.decorView.animate().alpha(0f).setDuration(250).withEndAction {
                finish()
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }.start()
        }, 450)
    }
}
