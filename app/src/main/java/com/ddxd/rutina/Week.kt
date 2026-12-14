package com.ddxd.rutina

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Utilidades de semana: lunes = 1 … domingo = 7. */
object Week {
    val ALL: Set<Int> = (1..7).toSet()
    val LETTERS = listOf("L", "M", "X", "J", "V", "S", "D")
    val NAMES = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
    private val MONTHS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    private fun fmt() = SimpleDateFormat("yyyyMMdd", Locale.US)

    fun dayOfWeek(c: Calendar = Calendar.getInstance()): Int =
        ((c.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1

    fun key(c: Calendar): String = fmt().format(c.time)

    fun parse(key: String): Calendar {
        val c = Calendar.getInstance()
        c.time = fmt().parse(key) ?: c.time
        return midnight(c)
    }

    private fun midnight(c: Calendar): Calendar {
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c
    }

    /** Lunes 00:00 de la semana que contiene [c]. */
    fun start(c: Calendar = Calendar.getInstance()): Calendar {
        val s = midnight(c.clone() as Calendar)
        s.add(Calendar.DAY_OF_YEAR, -(dayOfWeek(s) - 1))
        return s
    }

    /** Lunes 00:00 de la semana siguiente (cuando se reinicia). */
    fun nextStart(c: Calendar = Calendar.getInstance()): Calendar {
        val s = start(c)
        s.add(Calendar.DAY_OF_YEAR, 7)
        return s
    }

    /** Las 7 fechas (claves yyyyMMdd) de la semana que empieza en [startKey]. */
    fun dayKeys(startKey: String): List<String> {
        val c = parse(startKey)
        return (0 until 7).map {
            val k = key(c)
            c.add(Calendar.DAY_OF_YEAR, 1)
            k
        }
    }

    fun currentStartKey(): String = key(start())

    /** «7 – 13 dic» o «28 dic – 3 ene 2027». */
    fun rangeLabel(startKey: String): String {
        val a = parse(startKey)
        val b = parse(startKey).apply { add(Calendar.DAY_OF_YEAR, 6) }
        val am = MONTHS[a.get(Calendar.MONTH)]
        val bm = MONTHS[b.get(Calendar.MONTH)]
        val year = b.get(Calendar.YEAR)
        val thisYear = Calendar.getInstance().get(Calendar.YEAR)
        val y = if (year != thisYear) " $year" else ""
        return if (am == bm) {
            "${a.get(Calendar.DAY_OF_MONTH)} – ${b.get(Calendar.DAY_OF_MONTH)} $bm$y"
        } else {
            "${a.get(Calendar.DAY_OF_MONTH)} $am – ${b.get(Calendar.DAY_OF_MONTH)} $bm$y"
        }
    }

    fun dayNumber(key: String): Int = parse(key).get(Calendar.DAY_OF_MONTH)

    fun monthShort(key: String): String = MONTHS[parse(key).get(Calendar.MONTH)]
}

/** Resumen de una semana guardada en el historial. */
class WeekRecord(val start: String, val planned: IntArray, val done: IntArray) {
    val totalPlanned: Int get() = planned.sum()
    val totalDone: Int get() = done.sum()
    val percent: Int get() = if (totalPlanned == 0) 0 else totalDone * 100 / totalPlanned
    val perfectDays: Int get() = (0 until 7).count { planned[it] > 0 && done[it] >= planned[it] }
}
