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
    val unit: Medida,
    /** Días de la semana en que toca (1 = lunes … 7 = domingo). */
    val days: Set<Int> = Week.ALL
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
                    Medida.fromKey(o.optString("unit")),
                    readDays(o.optJSONArray("days"))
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
                    .put("days", JSONArray(r.days.sorted()))
            )
        }
        prefs(ctx).edit().putString("routine", arr.toString()).apply()
    }

    private fun readDays(a: JSONArray?): Set<Int> {
        if (a == null || a.length() == 0) return Week.ALL
        val set = HashSet<Int>()
        for (i in 0 until a.length()) {
            val d = a.optInt(i, 0)
            if (d in 1..7) set.add(d)
        }
        return if (set.isEmpty()) Week.ALL else set
    }

    /** Ejercicios que tocan un día de la semana. */
    fun itemsFor(ctx: Context, day: Int): List<RoutineItem> = getRoutine(ctx).filter { day in it.days }

    /** Ejercicios de hoy. */
    fun todayItems(ctx: Context): List<RoutineItem> = itemsFor(ctx, Week.dayOfWeek())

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

    // ---------- Hecho por día ----------

    fun doneOn(ctx: Context, dateKey: String): MutableSet<String> {
        val s = prefs(ctx).getStringSet("done_$dateKey", null) ?: emptySet()
        return HashSet(s)
    }

    fun doneToday(ctx: Context): MutableSet<String> = doneOn(ctx, todayKey())

    fun setDone(ctx: Context, id: String, done: Boolean) {
        val key = todayKey()
        val set = doneOn(ctx, key)
        val was = id in set
        if (done) set.add(id) else set.remove(id)
        prefs(ctx).edit()
            .putStringSet("done_$key", set)
            .putInt("plan_$key", todayItems(ctx).size)
            .apply()
        if (done && !was) bumpStats(ctx, id, 1) else if (!done && was) bumpStats(ctx, id, -1)
        updatePerfectDay(ctx)
    }

    // ---------- Estadísticas ----------

    private fun secondsOf(item: RoutineItem): Int {
        val g = ExerciseCatalog.guidedFor(item)
        return when {
            g != null -> item.amount * (g.workSec + g.restSec)
            item.unit == Medida.SEG -> item.amount
            item.unit == Medida.MIN -> item.amount * 60
            else -> item.amount * 3 // ~3 s por repetición
        }
    }

    private fun bumpStats(ctx: Context, id: String, d: Int) {
        val item = getRoutine(ctx).firstOrNull { it.id == id } ?: return
        val p = prefs(ctx)
        val gk = "cnt_g_" + ExerciseCatalog.slug(item.group)
        p.edit()
            .putInt("cnt_total", (p.getInt("cnt_total", 0) + d).coerceAtLeast(0))
            .putInt(gk, (p.getInt(gk, 0) + d).coerceAtLeast(0))
            .putLong("sec_total", (p.getLong("sec_total", 0L) + d * secondsOf(item)).coerceAtLeast(0L))
            .apply()
    }

    /** Marca hoy como «día completo» si ya no queda nada pendiente. */
    private fun updatePerfectDay(ctx: Context) {
        val p = prefs(ctx)
        val set = HashSet(p.getStringSet("perfect", emptySet()) ?: emptySet())
        val today = todayKey()
        if (todayItems(ctx).isNotEmpty() && pending(ctx).isEmpty()) set.add(today) else set.remove(today)
        p.edit().putStringSet("perfect", set).apply()
        val streak = currentStreak(ctx)
        if (streak > p.getInt("best_streak", 0)) p.edit().putInt("best_streak", streak).apply()
    }

    /** Días completos seguidos (los días de descanso no rompen la racha). */
    fun currentStreak(ctx: Context): Int {
        val perfect = prefs(ctx).getStringSet("perfect", emptySet()) ?: emptySet()
        if (perfect.isEmpty()) return 0
        val routine = getRoutine(ctx)
        val c = java.util.Calendar.getInstance()
        if (todayKey() !in perfect) c.add(java.util.Calendar.DAY_OF_YEAR, -1)
        var streak = 0
        repeat(730) {
            val k = Week.key(c)
            val day = Week.dayOfWeek(c)
            if (k in perfect) {
                streak++
            } else if (routine.any { day in it.days }) {
                return streak
            }
            c.add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    fun bestStreak(ctx: Context): Int = maxOf(prefs(ctx).getInt("best_streak", 0), currentStreak(ctx))
    fun totalDone(ctx: Context): Int = prefs(ctx).getInt("cnt_total", 0)
    fun totalSeconds(ctx: Context): Long = prefs(ctx).getLong("sec_total", 0L)

    /** Veces hechas por grupo muscular, de más a menos. */
    fun groupCounts(ctx: Context): List<Pair<String, Int>> {
        val p = prefs(ctx)
        return ExerciseCatalog.groups.map { (name, _) ->
            name to p.getInt("cnt_g_" + ExerciseCatalog.slug(name), 0)
        }.filter { it.second > 0 }.sortedByDescending { it.second }
    }

    // ---------- Copia de seguridad ----------

    fun exportJson(ctx: Context): String {
        val data = JSONObject()
        for ((k, v) in prefs(ctx).all) {
            val e = JSONObject()
            when (v) {
                is String -> e.put("t", "s").put("v", v)
                is Int -> e.put("t", "i").put("v", v)
                is Long -> e.put("t", "l").put("v", v)
                is Boolean -> e.put("t", "b").put("v", v)
                is Float -> e.put("t", "f").put("v", v.toDouble())
                is Set<*> -> e.put("t", "S").put("v", JSONArray(v.map { it.toString() }))
                else -> continue
            }
            data.put(k, e)
        }
        return JSONObject()
            .put("app", "IronStreak")
            .put("version", 1)
            .put("created", todayKey())
            .put("data", data)
            .toString(2)
    }

    /** Reemplaza todos los datos por los de la copia. Devuelve false si el archivo no es válido. */
    fun importJson(ctx: Context, text: String): Boolean = try {
        val o = JSONObject(text)
        if (o.optString("app") != "IronStreak") {
            false
        } else {
            val data = o.getJSONObject("data")
            val ed = prefs(ctx).edit().clear()
            for (k in data.keys()) {
                val e = data.getJSONObject(k)
                when (e.getString("t")) {
                    "s" -> ed.putString(k, e.getString("v"))
                    "i" -> ed.putInt(k, e.getInt("v"))
                    "l" -> ed.putLong(k, e.getLong("v"))
                    "b" -> ed.putBoolean(k, e.getBoolean("v"))
                    "f" -> ed.putFloat(k, e.getDouble("v").toFloat())
                    "S" -> {
                        val a = e.getJSONArray("v")
                        ed.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
                    }
                }
            }
            ed.commit()
        }
    } catch (e: Exception) {
        false
    }

    /** Lo que falta hoy. */
    fun pending(ctx: Context): List<RoutineItem> {
        val done = doneToday(ctx)
        return todayItems(ctx).filter { it.id !in done }
    }

    /** Cuántos ejercicios tocaban un día (lo guardado ese día, o la rutina actual). */
    fun plannedOn(ctx: Context, dateKey: String, day: Int): Int {
        val saved = prefs(ctx).getInt("plan_$dateKey", -1)
        return if (saved >= 0 && dateKey != todayKey()) saved else itemsFor(ctx, day).size
    }

    /** Cuántos se hicieron un día (solo cuenta los que tocaban). */
    fun doneCountOn(ctx: Context, dateKey: String, day: Int): Int {
        val done = doneOn(ctx, dateKey)
        val planned = plannedOn(ctx, dateKey, day)
        val inPlan = itemsFor(ctx, day).count { it.id in done }
        return maxOf(inPlan, minOf(done.size, planned)).coerceAtMost(planned)
    }

    // ---------- Semana e historial ----------

    /** Progreso de la semana actual. */
    fun currentWeek(ctx: Context): WeekRecord = recordFor(ctx, Week.currentStartKey())

    private fun recordFor(ctx: Context, startKey: String): WeekRecord {
        val keys = Week.dayKeys(startKey)
        val planned = IntArray(7) { plannedOn(ctx, keys[it], it + 1) }
        val done = IntArray(7) { doneCountOn(ctx, keys[it], it + 1) }
        return WeekRecord(startKey, planned, done)
    }

    /**
     * Si empezó una semana nueva (lunes 00:00), guarda la anterior en el historial
     * y la reinicia. Devuelve el resumen archivado, o null si no hubo cambio.
     */
    fun checkWeekRollover(ctx: Context): WeekRecord? {
        val p = prefs(ctx)
        val current = Week.currentStartKey()
        val stored = p.getString("week", null)
        if (stored == null) {
            p.edit().putString("week", current).apply()
            return null
        }
        if (stored >= current) return null

        val rec = recordFor(ctx, stored)
        val ed = p.edit()
        if (rec.totalPlanned > 0 || rec.totalDone > 0) {
            val arr = try { JSONArray(p.getString("history", "[]")) } catch (e: Exception) { JSONArray() }
            val out = JSONArray()
            out.put(
                JSONObject()
                    .put("start", rec.start)
                    .put("p", JSONArray(rec.planned.toList()))
                    .put("d", JSONArray(rec.done.toList()))
            )
            for (i in 0 until minOf(arr.length(), 155)) out.put(arr.get(i))
            ed.putString("history", out.toString())
        }
        // borrar los registros diarios de semanas anteriores
        for (k in p.all.keys) {
            if ((k.startsWith("done_") || k.startsWith("plan_")) && k.substring(5) < current) ed.remove(k)
        }
        ed.putString("week", current).apply()
        return rec
    }

    fun history(ctx: Context): List<WeekRecord> {
        val arr = try { JSONArray(prefs(ctx).getString("history", "[]")) } catch (e: Exception) { JSONArray() }
        val list = mutableListOf<WeekRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pa = o.optJSONArray("p") ?: continue
            val da = o.optJSONArray("d") ?: continue
            list.add(
                WeekRecord(
                    o.optString("start"),
                    IntArray(7) { pa.optInt(it, 0) },
                    IntArray(7) { da.optInt(it, 0) }
                )
            )
        }
        return list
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

    fun accent(ctx: Context): String = prefs(ctx).getString("accent", "indigo") ?: "indigo"
    fun setAccent(ctx: Context, key: String) {
        prefs(ctx).edit().putString("accent", key).apply()
    }

    fun askedPermissions(ctx: Context): Boolean = prefs(ctx).getBoolean("asked_perm", false)
    fun setAskedPermissions(ctx: Context) {
        prefs(ctx).edit().putBoolean("asked_perm", true).apply()
    }
}
