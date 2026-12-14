package com.ddxd.rutina

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/** Programa el recordatorio diario y la alarma que suena si no haces la rutina. */
object Scheduler {
    const val ACTION_REMINDER = "com.ddxd.rutina.REMINDER"
    const val ACTION_ALARM = "com.ddxd.rutina.ALARM"
    const val ACTION_TIMER_DONE = "com.ddxd.rutina.TIMER_DONE"
    const val ACTION_WEEK = "com.ddxd.rutina.NEW_WEEK"
    private const val REQ_WEEK = 5
    private const val REQ_TIMER = 4

    private const val REQ_REMINDER = 1
    private const val REQ_ALARM = 2
    private const val REQ_SHOW = 3

    private fun alarmManager(ctx: Context): AlarmManager =
        ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun broadcast(ctx: Context, action: String, code: Int): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            ctx, code, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager(ctx).canScheduleExactAlarms()

    fun nextReminderTime(ctx: Context): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, Store.reminderHour(ctx))
        c.set(Calendar.MINUTE, Store.reminderMinute(ctx))
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        // margen de 30 s para no reprogramar el mismo recordatorio que acaba de sonar
        if (c.timeInMillis <= System.currentTimeMillis() + 30_000L) {
            c.add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis
    }

    fun scheduleReminder(ctx: Context) {
        val at = nextReminderTime(ctx)
        val am = alarmManager(ctx)
        val pi = broadcast(ctx, ACTION_REMINDER, REQ_REMINDER)
        try {
            if (canExact(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun scheduleAlarm(ctx: Context, at: Long) {
        val am = alarmManager(ctx)
        val pi = broadcast(ctx, ACTION_ALARM, REQ_ALARM)
        try {
            if (canExact(ctx)) {
                val show = PendingIntent.getActivity(
                    ctx, REQ_SHOW, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
        Store.setPendingAlarmAt(ctx, at)
    }

    fun cancelAlarm(ctx: Context) {
        alarmManager(ctx).cancel(broadcast(ctx, ACTION_ALARM, REQ_ALARM))
        Store.setPendingAlarmAt(ctx, 0L)
    }

    private fun timerIntent(ctx: Context, id: String?, name: String?): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_TIMER_DONE)
        if (id != null) i.putExtra("id", id).putExtra("name", name)
        return PendingIntent.getBroadcast(
            ctx, REQ_TIMER, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Avisa cuando termina un cronómetro que sigue corriendo con la app en segundo plano. */
    fun scheduleTimerDone(ctx: Context, at: Long, id: String, name: String) {
        val am = alarmManager(ctx)
        val pi = timerIntent(ctx, id, name)
        try {
            if (canExact(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancelTimerDone(ctx: Context) {
        alarmManager(ctx).cancel(timerIntent(ctx, null, null))
    }

    /** Programa el reinicio semanal: el próximo lunes a las 00:00. */
    fun scheduleWeekly(ctx: Context) {
        val at = Week.nextStart().timeInMillis + 1_000L
        val am = alarmManager(ctx)
        val pi = broadcast(ctx, ACTION_WEEK, REQ_WEEK)
        try {
            if (canExact(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Tras reiniciar el teléfono: vuelve a programar todo. */
    fun restoreAll(ctx: Context) {
        scheduleReminder(ctx)
        scheduleWeekly(ctx)
        val at = Store.pendingAlarmAt(ctx)
        val now = System.currentTimeMillis()
        if (at > now) {
            scheduleAlarm(ctx, at)
        } else if (at > 0L && now - at < 6 * 60 * 60 * 1000L && Store.pending(ctx).isNotEmpty()) {
            // la alarma debía sonar mientras el teléfono estaba apagado: que suene en 1 minuto
            scheduleAlarm(ctx, now + 60_000L)
        }
    }
}
