package com.ddxd.rutina

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Notifs {
    const val CH_REMINDER = "recordatorio"
    const val CH_ALARM = "alarma_rutina"
    const val ID_REMINDER = 100
    const val ID_ALARM = 200
    const val ID_ALARM_FALLBACK = 201
    const val CH_TIMER = "temporizador"
    const val ID_TIMER = 300

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val reminder = NotificationChannel(
            CH_REMINDER, "Recordatorio diario", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Te avisa cada día de hacer tu rutina" }
        val alarm = NotificationChannel(
            CH_ALARM, "Alarma de rutina", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alarma que suena si no hiciste tu rutina"
            setSound(null, null) // el sonido lo reproduce el servicio de alarma
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        val timer = NotificationChannel(
            CH_TIMER, "Cronómetro", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Aviso cuando termina el tiempo de un ejercicio" }
        nm.createNotificationChannels(listOf(reminder, alarm, timer))
    }

    private fun openMain(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 20,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun openAlarm(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 21,
            Intent(ctx, AlarmActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .putExtra(AlarmActivity.EXTRA_RING, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun notify(ctx: Context, id: Int, n: Notification) {
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (e: SecurityException) {
            // sin permiso de notificaciones
        }
    }

    fun showReminder(ctx: Context, pending: List<RoutineItem>) {
        val lines = pending.joinToString("\n") { "• ${it.amount} ${it.unit.corto} — ${it.name}" }
        val n = NotificationCompat.Builder(ctx, CH_REMINDER)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("💪 ¡Hora de tu rutina!")
            .setContentText("Te faltan ${pending.size} ejercicios por hacer hoy")
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openMain(ctx))
            .setAutoCancel(true)
            .build()
        notify(ctx, ID_REMINDER, n)
    }

    fun alarmNotification(ctx: Context): Notification {
        val pi = openAlarm(ctx)
        return NotificationCompat.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("⏰ ¡Aún no hiciste tu rutina!")
            .setContentText("Marca un ejercicio como hecho para apagar la alarma")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .build()
    }

    /** Si el sistema no deja iniciar el servicio en segundo plano, se abre la pantalla de alarma. */
    fun showAlarmFallback(ctx: Context) {
        notify(ctx, ID_ALARM_FALLBACK, alarmNotification(ctx))
    }

    fun showTimerDone(ctx: Context, name: String) {
        val n = NotificationCompat.Builder(ctx, CH_TIMER)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("⏱ ¡Tiempo cumplido!")
            .setContentText("$name · marcado como hecho ✓")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openMain(ctx))
            .setAutoCancel(true)
            .build()
        notify(ctx, ID_TIMER, n)
    }

    fun showWeekSummary(ctx: Context, rec: WeekRecord) {
        val msg = when {
            rec.percent >= 100 -> "¡Semana perfecta! Completaste todo 🏆"
            rec.percent >= 70 -> "Gran semana: ${rec.percent}% completado 💪"
            else -> "Completaste el ${rec.percent}%. ¡Esta semana a por más!"
        }
        val n = NotificationCompat.Builder(ctx, CH_REMINDER)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("🗓 Nueva semana · resumen ${Week.rangeLabel(rec.start)}")
            .setContentText(msg)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$msg\n${rec.totalDone} de ${rec.totalPlanned} ejercicios · ${rec.perfectDays} días completos"))
            .setContentIntent(
                PendingIntent.getActivity(
                    ctx, 22, Intent(ctx, HistoryActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setAutoCancel(true)
            .build()
        notify(ctx, 400, n)
    }

    fun cancelReminder(ctx: Context) {
        NotificationManagerCompat.from(ctx).cancel(ID_REMINDER)
    }

    fun cancelAlarmNotifs(ctx: Context) {
        val nm = NotificationManagerCompat.from(ctx)
        nm.cancel(ID_ALARM)
        nm.cancel(ID_ALARM_FALLBACK)
    }
}
