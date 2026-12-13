package com.ddxd.rutina

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RoutineItem(
    val id: String,
    val name: String,
    val group: String,
    val amount: Int,
    val unit: Medida
)

/** Guarda la rutina, lo hecho cada día y los ajustes en el teléfono. */
object Store {
    private const val PREFS = "rutina_prefs"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun todayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    // ---------- Rutina ----------

    fun getRoutine(ctx: Context): MutableList<RoutineItem> {
        val raw = prefs(ctx).getString("routine", "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        val list = mutableListOf<RoutineItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                RoutineItem(
                    o.optString("id"),
                    o.optString("name"),
                    o.optString("group"),
                    o.optInt("amount", 10),
                    Medida.fromKey(o.optString("unit"))
                )
            )
        }
        return list
    }

    private fun saveRoutine(ctx: Context, list: List<RoutineItem>) {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("group", r.group)
                    .put("amount", r.amount)
                    .put("unit", r.unit.key)
            )
        }
        prefs(ctx).edit().putString("routine", arr.toString()).apply()
    }

    fun upsert(ctx: Context, item: RoutineItem) {
        val list = getRoutine(ctx)
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx >= 0) list[idx] = item else list.add(item)
        saveRoutine(ctx, list)
    }

    fun remove(ctx: Context, id: String) {
        saveRoutine(ctx, getRoutine(ctx).filter { it.id != id })
        setDone(ctx, id, false)
    }

    // ---------- Hecho hoy ----------

    fun doneToday(ctx: Context): MutableSet<String> {
        val s = prefs(ctx).getStringSet("done_" + todayKey(), null) ?: emptySet()
        return HashSet(s)
    }

    fun setDone(ctx: Context, id: String, done: Boolean) {
        val p = prefs(ctx)
        val key = "done_" + todayKey()
        val set = doneToday(ctx)
        if (done) set.add(id) else set.remove(id)
        val ed = p.edit()
        // limpiar días anteriores
        for (k in p.all.keys) {
            if (k.startsWith("done_") && k != key) ed.remove(k)
        }
        ed.putStringSet(key, set).apply()
    }

    fun pending(ctx: Context): List<RoutineItem> {
        val done = doneToday(ctx)
        return getRoutine(ctx).filter { it.id !in done }
    }

    // ---------- Ejercicios creados por el usuario ----------

    fun getCustom(ctx: Context): List<Exercise> {
        val raw = prefs(ctx).getString("custom", "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        val list = mutableListOf<Exercise>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                Exercise(
                    o.optString("id"),
                    o.optString("name"),
                    o.optString("group", ExerciseCatalog.CUSTOM_GROUP),
                    Medida.fromKey(o.optString("unit"))
                )
            )
        }
        return list
    }

    fun addCustom(ctx: Context, ex: Exercise) {
        val raw = prefs(ctx).getString("custom", "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        arr.put(
            JSONObject()
                .put("id", ex.id)
                .put("name", ex.name)
                .put("group", ex.group)
                .put("unit", ex.unit.key)
        )
        prefs(ctx).edit().putString("custom", arr.toString()).apply()
    }

    // ---------- Ajustes ----------

    fun reminderHour(ctx: Context): Int = prefs(ctx).getInt("hour", 8)
    fun reminderMinute(ctx: Context): Int = prefs(ctx).getInt("minute", 0)

    fun setReminder(ctx: Context, hour: Int, minute: Int) {
        prefs(ctx).edit().putInt("hour", hour).putInt("minute", minute).apply()
    }

    fun alarmEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("alarm_on", true)
    fun setAlarmEnabled(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("alarm_on", on).apply()
    }

    /** Minutos que espera después del recordatorio antes de sonar la alarma. */
    fun alarmDelay(ctx: Context): Int = prefs(ctx).getInt("delay", 30)
    fun setAlarmDelay(ctx: Context, min: Int) {
        prefs(ctx).edit().putInt("delay", min).apply()
    }

    fun pendingAlarmAt(ctx: Context): Long = prefs(ctx).getLong("alarm_at", 0L)
    fun setPendingAlarmAt(ctx: Context, at: Long) {
        prefs(ctx).edit().putLong("alarm_at", at).apply()
    }

    fun askedPermissions(ctx: Context): Boolean = prefs(ctx).getBoolean("asked_perm", false)
    fun setAskedPermissions(ctx: Context) {
        prefs(ctx).edit().putBoolean("asked_perm", true).apply()
    }
}
