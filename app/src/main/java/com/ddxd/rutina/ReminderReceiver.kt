package com.ddxd.rutina

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Notifs.createChannels(ctx)
        val archived = Store.checkWeekRollover(ctx)
        when (intent.action) {
            Scheduler.ACTION_WEEK -> {
                Scheduler.scheduleWeekly(ctx)
                if (archived != null) Notifs.showWeekSummary(ctx, archived)
            }

            Scheduler.ACTION_REMINDER -> {
                // programar el de mañana
                Scheduler.scheduleReminder(ctx)
                val pending = Store.pending(ctx)
                if (pending.isNotEmpty()) {
                    Notifs.showReminder(ctx, pending)
                    if (Store.alarmEnabled(ctx)) {
                        val delayMs = Store.alarmDelay(ctx) * 60_000L
                        Scheduler.scheduleAlarm(ctx, System.currentTimeMillis() + delayMs)
                    }
                }
            }

            Scheduler.ACTION_ALARM -> {
                Store.setPendingAlarmAt(ctx, 0L)
                if (Store.alarmEnabled(ctx) && Store.pending(ctx).isNotEmpty()) {
                    val ok = AlarmService.start(ctx)
                    if (!ok) Notifs.showAlarmFallback(ctx)
                }
            }

            Scheduler.ACTION_TIMER_DONE -> {
                val id = intent.getStringExtra("id") ?: return
                markDone(ctx, id)
                Notifs.showTimerDone(ctx, intent.getStringExtra("name") ?: "Ejercicio")
            }

            else -> Scheduler.restoreAll(ctx) // reinicio, cambio de hora, actualización
        }
    }
}
