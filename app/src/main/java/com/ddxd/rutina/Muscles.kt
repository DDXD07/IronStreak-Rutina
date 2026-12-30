package com.ddxd.rutina

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/** Músculos que se muestran en el cuerpo 3D. */
enum class Muscle(val label: String, val region: Region?, val group: String, val back: Boolean = false) {
    NECK("Cuello", null, "Cuello"),
    TRAPS("Trapecio", Region.BACK, "Espalda y trapecio", true),
    DELTS("Hombros", Region.SHOULDERS, "Hombros"),
    CHEST("Pecho", Region.CHEST, "Pecho"),
    BICEPS("Bíceps", Region.ARMS, "Bíceps"),
    TRICEPS("Tríceps", Region.ARMS, "Tríceps", true),
    FOREARMS("Antebrazos", Region.ARMS, "Antebrazos y agarre"),
    ABS("Abdomen", Region.CORE, "Abdomen"),
    OBLIQUES("Oblicuos", Region.CORE, "Oblicuos"),
    LATS("Dorsales", Region.BACK, "Espalda y trapecio", true),
    UPPER_BACK("Espalda media", Region.BACK, "Espalda y trapecio", true),
    LOWER_BACK("Zona lumbar", Region.CORE, "Zona lumbar", true),
    GLUTES("Glúteos", Region.GLUTES, "Glúteos", true),
    ABDUCTORS("Abductores", Region.GLUTES, "Aductores y abductores", true),
    ADDUCTORS("Aductores", Region.LEGS, "Aductores y abductores"),
    QUADS("Cuádriceps", Region.LEGS, "Cuádriceps"),
    HAMSTRINGS("Femorales", Region.LEGS, "Isquiotibiales (femoral)", true),
    CALVES("Gemelos", Region.CALVES, "Pantorrillas y tibiales", true),
    TIBIALIS("Tibiales", Region.CALVES, "Pantorrillas y tibiales"),
    PELVIC("Suelo pélvico", null, ExerciseCatalog.PELVIC_GROUP)
}

/** Zonas principales que cuentan para la puntuación. */
enum class Region(val label: String, val catalogGroup: String) {
    CHEST("pecho", "Pecho"),
    BACK("espalda", "Espalda y trapecio"),
    SHOULDERS("hombros", "Hombros"),
    ARMS("brazos", "Bíceps"),
    CORE("core", "Abdomen"),
    GLUTES("glúteos", "Glúteos"),
    LEGS("piernas", "Cuádriceps"),
    CALVES("pantorrillas", "Pantorrillas y tibiales")
}

/** Un consejo para mejorar la rutina; [group] abre el catálogo filtrado. */
class Tip(val text: String, val group: String?, val lost: Float)

class ScorePart(val label: String, val points: Int, val max: Int)

class RoutineAnalysis(
    /** Carga de cada músculo (índice = Muscle.ordinal). */
    val load: FloatArray,
    /** Intensidad 0..1 para colorear. */
    val intensity: FloatArray,
    /** Ejercicios que trabajan cada músculo (peso ≥ 0,45). */
    val exercises: List<List<String>>,
    val score: Int,
    val parts: List<ScorePart>,
    val tips: List<Tip>,
    val trainingDays: Int,
    val cardioDays: Int,
    val mobilityDays: Int,
    val avgMinutes: Int
) {
    val grade: String
        get() = when {
            score >= 90 -> "Élite"
            score >= 75 -> "Muy completa"
            score >= 60 -> "Buena"
            score >= 40 -> "Mejorable"
            else -> "Empezando"
        }
}

object Muscles {
    private val M = Muscle.values()

    private fun w(vararg p: Pair<Muscle, Number>): Map<Muscle, Float> = p.associate { it.first to it.second.toFloat() }

    private val CARDIO_MOVES = setOf(
        "walk", "run", "high_knees", "jumping_jack", "burpee", "mountain", "box_jump",
        "boxing", "jump_rope", "cycle", "rower", "swim", "thruster", "jump_squat"
    )
    private val MOBILITY_MOVES = setOf(
        "cat_cow", "child", "cobra", "reach", "ham_stretch", "quad_stretch", "seated_breath",
        "downdog", "sun", "hip_circle", "arm_circles"
    )

    /** Músculos por movimiento animado (1 = principal). */
    private val byMove: Map<String, Map<Muscle, Float>> = mapOf(
        "squat" to w(Muscle.QUADS to 1, Muscle.GLUTES to .7, Muscle.HAMSTRINGS to .3, Muscle.ADDUCTORS to .3, Muscle.LOWER_BACK to .2, Muscle.ABS to .2),
        "wall_sit" to w(Muscle.QUADS to 1, Muscle.GLUTES to .4),
        "jump_squat" to w(Muscle.QUADS to 1, Muscle.GLUTES to .7, Muscle.CALVES to .5, Muscle.HAMSTRINGS to .3),
        "lunge" to w(Muscle.QUADS to 1, Muscle.GLUTES to .8, Muscle.HAMSTRINGS to .4, Muscle.ADDUCTORS to .3, Muscle.CALVES to .2),
        "bulgarian" to w(Muscle.QUADS to 1, Muscle.GLUTES to .9, Muscle.HAMSTRINGS to .3, Muscle.ADDUCTORS to .3),
        "pushup" to w(Muscle.CHEST to 1, Muscle.TRICEPS to .6, Muscle.DELTS to .5, Muscle.ABS to .3),
        "knee_pushup" to w(Muscle.CHEST to 1, Muscle.TRICEPS to .6, Muscle.DELTS to .5, Muscle.ABS to .2),
        "pike" to w(Muscle.DELTS to 1, Muscle.TRICEPS to .6, Muscle.CHEST to .3, Muscle.TRAPS to .3),
        "plank" to w(Muscle.ABS to 1, Muscle.OBLIQUES to .5, Muscle.LOWER_BACK to .4, Muscle.DELTS to .3, Muscle.GLUTES to .3),
        "crunch" to w(Muscle.ABS to 1, Muscle.OBLIQUES to .3),
        "situp" to w(Muscle.ABS to 1, Muscle.OBLIQUES to .4, Muscle.QUADS to .2),
        "leg_raise" to w(Muscle.ABS to 1, Muscle.OBLIQUES to .3, Muscle.QUADS to .2),
        "hanging_leg_raise" to w(Muscle.ABS to 1, Muscle.OBLIQUES to .4, Muscle.FOREARMS to .4, Muscle.LATS to .3),
        "bicycle" to w(Muscle.OBLIQUES to 1, Muscle.ABS to .9),
        "flutter" to w(Muscle.ABS to 1, Muscle.QUADS to .3),
        "hollow" to w(Muscle.ABS to 1, Muscle.OBLIQUES to .4),
        "vup" to w(Muscle.ABS to 1, Muscle.OBLIQUES to .4, Muscle.QUADS to .2),
        "russian" to w(Muscle.OBLIQUES to 1, Muscle.ABS to .6),
        "superman" to w(Muscle.LOWER_BACK to 1, Muscle.GLUTES to .6, Muscle.UPPER_BACK to .4, Muscle.TRAPS to .3, Muscle.HAMSTRINGS to .3),
        "bird_dog" to w(Muscle.LOWER_BACK to .8, Muscle.GLUTES to .8, Muscle.ABS to .5, Muscle.DELTS to .3),
        "cat_cow" to w(Muscle.LOWER_BACK to .5, Muscle.ABS to .3),
        "child" to w(Muscle.LOWER_BACK to .3, Muscle.LATS to .3),
        "cobra" to w(Muscle.LOWER_BACK to .6, Muscle.ABS to .2),
        "bridge" to w(Muscle.GLUTES to 1, Muscle.HAMSTRINGS to .6, Muscle.LOWER_BACK to .4, Muscle.ABS to .2),
        "curl" to w(Muscle.BICEPS to 1, Muscle.FOREARMS to .5),
        "press" to w(Muscle.DELTS to 1, Muscle.TRICEPS to .6, Muscle.TRAPS to .3, Muscle.ABS to .2),
        "lateral_raise" to w(Muscle.DELTS to 1, Muscle.TRAPS to .4),
        "front_raise" to w(Muscle.DELTS to 1, Muscle.CHEST to .2),
        "row" to w(Muscle.UPPER_BACK to 1, Muscle.LATS to .9, Muscle.BICEPS to .5, Muscle.DELTS to .4, Muscle.TRAPS to .4, Muscle.FOREARMS to .3, Muscle.LOWER_BACK to .3),
        "kickback" to w(Muscle.TRICEPS to 1, Muscle.DELTS to .2),
        "deadlift" to w(Muscle.HAMSTRINGS to 1, Muscle.GLUTES to .9, Muscle.LOWER_BACK to .8, Muscle.TRAPS to .4, Muscle.FOREARMS to .4, Muscle.QUADS to .3, Muscle.LATS to .3),
        "swing" to w(Muscle.GLUTES to 1, Muscle.HAMSTRINGS to .8, Muscle.LOWER_BACK to .5, Muscle.DELTS to .3, Muscle.ABS to .3),
        "pullup" to w(Muscle.LATS to 1, Muscle.BICEPS to .7, Muscle.UPPER_BACK to .6, Muscle.FOREARMS to .5, Muscle.TRAPS to .3, Muscle.ABS to .2),
        "hang" to w(Muscle.FOREARMS to 1, Muscle.LATS to .4, Muscle.DELTS to .2),
        "inv_row" to w(Muscle.UPPER_BACK to 1, Muscle.LATS to .8, Muscle.BICEPS to .6, Muscle.DELTS to .3),
        "pulldown" to w(Muscle.LATS to 1, Muscle.BICEPS to .6, Muscle.UPPER_BACK to .5),
        "bench_press" to w(Muscle.CHEST to 1, Muscle.TRICEPS to .6, Muscle.DELTS to .5),
        "oh_ext" to w(Muscle.TRICEPS to 1),
        "dip" to w(Muscle.TRICEPS to 1, Muscle.CHEST to .5, Muscle.DELTS to .4),
        "par_dip" to w(Muscle.TRICEPS to 1, Muscle.CHEST to .7, Muscle.DELTS to .4),
        "walk" to w(Muscle.CALVES to .4, Muscle.QUADS to .3, Muscle.GLUTES to .3),
        "farmer" to w(Muscle.FOREARMS to 1, Muscle.TRAPS to .8, Muscle.ABS to .4, Muscle.CALVES to .3, Muscle.GLUTES to .2),
        "run" to w(Muscle.CALVES to .6, Muscle.QUADS to .5, Muscle.HAMSTRINGS to .4, Muscle.GLUTES to .4),
        "high_knees" to w(Muscle.QUADS to .5, Muscle.CALVES to .5, Muscle.ABS to .4),
        "jumping_jack" to w(Muscle.CALVES to .5, Muscle.ABDUCTORS to .5, Muscle.DELTS to .4, Muscle.ADDUCTORS to .4),
        "burpee" to w(Muscle.QUADS to .7, Muscle.CHEST to .6, Muscle.GLUTES to .5, Muscle.DELTS to .4, Muscle.TRICEPS to .4, Muscle.ABS to .4),
        "mountain" to w(Muscle.ABS to .8, Muscle.DELTS to .5, Muscle.QUADS to .4, Muscle.OBLIQUES to .4),
        "step_up" to w(Muscle.QUADS to 1, Muscle.GLUTES to .8, Muscle.CALVES to .3),
        "box_jump" to w(Muscle.QUADS to .9, Muscle.GLUTES to .8, Muscle.CALVES to .7),
        "thruster" to w(Muscle.QUADS to .9, Muscle.DELTS to .8, Muscle.GLUTES to .7, Muscle.TRICEPS to .5),
        "boxing" to w(Muscle.DELTS to .7, Muscle.OBLIQUES to .5, Muscle.TRICEPS to .3, Muscle.CHEST to .3, Muscle.CALVES to .3),
        "jump_rope" to w(Muscle.CALVES to 1, Muscle.FOREARMS to .3, Muscle.DELTS to .3),
        "cycle" to w(Muscle.QUADS to .8, Muscle.GLUTES to .4, Muscle.CALVES to .4, Muscle.HAMSTRINGS to .3),
        "rower" to w(Muscle.LATS to .6, Muscle.UPPER_BACK to .6, Muscle.QUADS to .6, Muscle.HAMSTRINGS to .4, Muscle.BICEPS to .4, Muscle.LOWER_BACK to .3),
        "swim" to w(Muscle.LATS to .7, Muscle.DELTS to .7, Muscle.TRICEPS to .4, Muscle.ABS to .4, Muscle.GLUTES to .3),
        "calf" to w(Muscle.CALVES to 1, Muscle.TIBIALIS to .2),
        "neck" to w(Muscle.NECK to 1, Muscle.TRAPS to .3),
        "arm_circles" to w(Muscle.DELTS to .6),
        "reach" to w(Muscle.DELTS to .2, Muscle.LATS to .2),
        "ham_stretch" to w(Muscle.HAMSTRINGS to .3),
        "quad_stretch" to w(Muscle.QUADS to .3),
        "seated_breath" to w(),
        "downdog" to w(Muscle.HAMSTRINGS to .3, Muscle.CALVES to .3, Muscle.DELTS to .3),
        "sun" to w(Muscle.LOWER_BACK to .3, Muscle.HAMSTRINGS to .2, Muscle.DELTS to .2, Muscle.ABS to .2),
        "hip_circle" to w(Muscle.ABDUCTORS to .2),
        "cossack" to w(Muscle.ADDUCTORS to 1, Muscle.QUADS to .6, Muscle.GLUTES to .5),
        "side_step" to w(Muscle.ABDUCTORS to 1, Muscle.GLUTES to .6, Muscle.QUADS to .3),
        "side_leg" to w(Muscle.ABDUCTORS to 1, Muscle.GLUTES to .4),
        "leg_curl" to w(Muscle.HAMSTRINGS to 1, Muscle.CALVES to .2),
        "leg_ext" to w(Muscle.QUADS to 1),
        "pelvic_tilt" to w(Muscle.PELVIC to .6, Muscle.ABS to .4, Muscle.LOWER_BACK to .3),
        "heel_slide" to w(Muscle.ABS to .5, Muscle.PELVIC to .5),
        "kegel_supine" to w(Muscle.PELVIC to 1),
        "kegel_seated" to w(Muscle.PELVIC to 1),
        "kegel_standing" to w(Muscle.PELVIC to 1),
        "bridge_kegel" to w(Muscle.PELVIC to 1, Muscle.GLUTES to .8, Muscle.HAMSTRINGS to .4),
        "squat_kegel" to w(Muscle.PELVIC to .8, Muscle.QUADS to .8, Muscle.GLUTES to .6),
        "hipopresivo" to w(Muscle.PELVIC to .8, Muscle.ABS to .6),
        "breath_pelvic" to w(Muscle.PELVIC to .7, Muscle.ABS to .2)
    )

    /** Ajustes por nombre cuando el movimiento compartido no basta. */
    private val byName: List<Pair<List<String>, Map<Muscle, Float>>> = listOf(
        listOf("encogimientos de hombros") to w(Muscle.TRAPS to 1, Muscle.FOREARMS to .3),
        listOf("face pull", "pajaros") to w(Muscle.DELTS to .9, Muscle.UPPER_BACK to .8, Muscle.TRAPS to .4),
        listOf("remo al menton") to w(Muscle.DELTS to .9, Muscle.TRAPS to .8, Muscle.BICEPS to .3),
        listOf("y-t-w") to w(Muscle.UPPER_BACK to .8, Muscle.DELTS to .8, Muscle.TRAPS to .6),
        listOf("patada de gluteo") to w(Muscle.GLUTES to 1, Muscle.HAMSTRINGS to .4),
        listOf("curl de muneca", "handgrip", "pinza", "rodillo", "discos") to w(Muscle.FOREARMS to 1),
        listOf("curl inverso") to w(Muscle.FOREARMS to .9, Muscle.BICEPS to .6),
        listOf("aduccion", "copenhague") to w(Muscle.ADDUCTORS to 1, Muscle.OBLIQUES to .3),
        listOf("abduccion", "almeja", "fire hydrant", "patada lateral") to w(Muscle.ABDUCTORS to 1, Muscle.GLUTES to .5),
        listOf("plancha lateral", "elevacion lateral de cadera") to w(Muscle.OBLIQUES to 1, Muscle.ABDUCTORS to .4, Muscle.ABS to .3),
        listOf("elevacion de puntas") to w(Muscle.TIBIALIS to 1),
        listOf("aperturas", "cruces", "pec deck") to w(Muscle.CHEST to 1, Muscle.DELTS to .3),
        listOf("pullover") to w(Muscle.LATS to .8, Muscle.CHEST to .6, Muscle.TRICEPS to .3),
        listOf("buenos dias") to w(Muscle.HAMSTRINGS to 1, Muscle.LOWER_BACK to .8, Muscle.GLUTES to .5),
        listOf("hip thrust", "frog") to w(Muscle.GLUTES to 1, Muscle.HAMSTRINGS to .4),
        listOf("puente con talones") to w(Muscle.HAMSTRINGS to 1, Muscle.GLUTES to .7),
        listOf("diamante", "agarre cerrado", "cerradas") to w(Muscle.TRICEPS to 1, Muscle.CHEST to .6, Muscle.DELTS to .4),
        listOf("flexiones inclinadas", "press declinado") to w(Muscle.CHEST to 1, Muscle.TRICEPS to .5, Muscle.DELTS to .3),
        listOf("flexiones declinadas", "press inclinado") to w(Muscle.CHEST to 1, Muscle.DELTS to .6, Muscle.TRICEPS to .5),
        listOf("sentadilla sumo") to w(Muscle.QUADS to .9, Muscle.ADDUCTORS to .8, Muscle.GLUTES to .8),
        listOf("plancha con toques de hombro") to w(Muscle.ABS to 1, Muscle.DELTS to .6, Muscle.OBLIQUES to .5)
    )

    /** Músculos propios de cada grupo del catálogo (para asegurar el principal). */
    private val groupMuscles: Map<String, List<Muscle>> = mapOf(
        "Pecho" to listOf(Muscle.CHEST),
        "Espalda y trapecio" to listOf(Muscle.LATS, Muscle.UPPER_BACK, Muscle.TRAPS),
        "Hombros" to listOf(Muscle.DELTS),
        "Bíceps" to listOf(Muscle.BICEPS),
        "Tríceps" to listOf(Muscle.TRICEPS),
        "Antebrazos y agarre" to listOf(Muscle.FOREARMS),
        "Abdomen" to listOf(Muscle.ABS),
        "Oblicuos" to listOf(Muscle.OBLIQUES),
        "Zona lumbar" to listOf(Muscle.LOWER_BACK),
        ExerciseCatalog.PELVIC_GROUP to listOf(Muscle.PELVIC),
        "Glúteos" to listOf(Muscle.GLUTES),
        "Cuádriceps" to listOf(Muscle.QUADS),
        "Isquiotibiales (femoral)" to listOf(Muscle.HAMSTRINGS),
        "Aductores y abductores" to listOf(Muscle.ADDUCTORS, Muscle.ABDUCTORS),
        "Pantorrillas y tibiales" to listOf(Muscle.CALVES, Muscle.TIBIALIS),
        "Cuello" to listOf(Muscle.NECK)
    )

    /** Músculos que trabaja un ejercicio (nombre + grupo). */
    fun weightsFor(name: String, group: String): Map<Muscle, Float> {
        val n = ExerciseCatalog.normalize(name)
        byName.firstOrNull { (keys, _) -> keys.any { n.contains(it) } }?.let { return it.second }
        val base = HashMap(byMove[Moves.keyFor(name, group)] ?: emptyMap())
        val own = groupMuscles[group]
        if (own != null && own.none { (base[it] ?: 0f) >= 0.6f }) base[own[0]] = 1f
        return base
    }

    fun isCardio(name: String, group: String) =
        group == "Cardio y cuerpo completo" || Moves.keyFor(name, group) in CARDIO_MOVES

    fun isMobility(name: String, group: String) =
        group == "Movilidad y estiramientos" || Moves.keyFor(name, group) in MOBILITY_MOVES

    private fun minutesOf(item: RoutineItem): Float {
        val g = ExerciseCatalog.guidedFor(item)
        val sec = when {
            g != null -> item.amount * (g.workSec + g.restSec)
            item.unit == Medida.SEG -> item.amount
            item.unit == Medida.MIN -> item.amount * 60
            else -> item.amount * 4 + 30 // repeticiones + descanso
        }
        return sec / 60f
    }

    /**
     * Analiza la rutina.
     * @param today si no es null, solo cuenta los ejercicios de ese día (1..7) para los colores;
     *              la puntuación siempre es de la semana completa.
     */
    fun analyze(routine: List<RoutineItem>, today: Int? = null): RoutineAnalysis {
        val weekLoad = FloatArray(M.size)
        val viewLoad = FloatArray(M.size)
        val exercises = List(M.size) { mutableListOf<String>() }
        val regionDays = HashMap<Region, MutableSet<Int>>()
        val cardioDays = HashSet<Int>()
        val mobilityDays = HashSet<Int>()
        val hardDays = HashSet<Int>()
        val dayMinutes = FloatArray(8)
        val dayCount = IntArray(8)

        for (item in routine) {
            val ws = weightsFor(item.name, item.group)
            val nDays = item.days.size
            val cardio = isCardio(item.name, item.group)
            val mobility = isMobility(item.name, item.group)
            for ((m, wgt) in ws) {
                weekLoad[m.ordinal] += wgt * nDays
                if (today == null || today in item.days) viewLoad[m.ordinal] += wgt * (if (today == null) nDays else 1)
                if (wgt >= 0.45f && (today == null || today in item.days)) exercises[m.ordinal].add(item.name)
                if (wgt >= 0.6f) m.region?.let { r -> regionDays.getOrPut(r) { HashSet() }.addAll(item.days) }
            }
            val mins = minutesOf(item)
            for (d in item.days) {
                dayMinutes[d] += mins
                if (!mobility || cardio) dayCount[d]++
                if (cardio) cardioDays.add(d)
                if (mobility) mobilityDays.add(d)
                if (!mobility && ws.keys.any { it != Muscle.PELVIC && it != Muscle.NECK }) hardDays.add(d)
            }
        }

        val k = if (today == null) 2.2f else 0.9f
        val intensity = FloatArray(M.size) { (1f - exp(-viewLoad[it] / k)).coerceIn(0f, 1f) }
        val trainingDays = (1..7).count { dayMinutes[it] > 0f }

        // ---------- puntuación ----------
        val tips = mutableListOf<Tip>()
        fun l(m: Muscle) = weekLoad[m.ordinal]
        fun regionLoad(r: Region) = M.filter { it.region == r }.maxOf { l(it) } +
            0.3f * M.filter { it.region == r }.sumOf { l(it).toDouble() }.toFloat()

        // 1. Cobertura (35)
        var cov = 0f
        for (r in Region.values()) {
            val c = (regionLoad(r) / 2.5f).coerceAtMost(1f)
            cov += c
            if (c < 0.5f) tips.add(Tip("Añade ejercicios de ${r.label}: ahora casi no los trabajas", r.catalogGroup, (1 - c) * 35f / 8f))
        }
        val coverage = cov / Region.values().size * 35f

        // 2. Equilibrio (25)
        fun ratio(a: Float, b: Float) = if (a <= 0f && b <= 0f) 0f else (minOf(a, b) / maxOf(a, b))
        val push = l(Muscle.CHEST) + 0.5f * l(Muscle.DELTS) + 0.5f * l(Muscle.TRICEPS)
        val pull = l(Muscle.LATS) + l(Muscle.UPPER_BACK) + 0.5f * l(Muscle.BICEPS) + 0.3f * l(Muscle.TRAPS)
        val pp = ratio(push, pull).pow(0.7f)
        if (push > 0f && push > pull * 1.5f) {
            tips.add(Tip("Haces más empuje que tracción: añade remo o dominadas para cuidar los hombros", "Espalda y trapecio", (1 - pp) * 10f))
        } else if (pull > 0f && pull > push * 1.5f) {
            tips.add(Tip("Equilibra la espalda con flexiones o press de pecho", "Pecho", (1 - pp) * 10f))
        }
        val front = l(Muscle.QUADS)
        val back = l(Muscle.HAMSTRINGS) + 0.5f * l(Muscle.GLUTES)
        val fb = ratio(front, back).pow(0.7f)
        if (front > 0f && front > back * 1.6f) {
            tips.add(Tip("Tus piernas trabajan mucho el cuádriceps: añade femoral (peso muerto rumano, curl)", "Isquiotibiales (femoral)", (1 - fb) * 8f))
        } else if (back > 0f && back > front * 1.6f) {
            tips.add(Tip("Añade sentadillas o zancadas para equilibrar las piernas", "Cuádriceps", (1 - fb) * 8f))
        }
        val upperSet = setOf(Muscle.CHEST, Muscle.DELTS, Muscle.BICEPS, Muscle.TRICEPS, Muscle.LATS, Muscle.UPPER_BACK, Muscle.TRAPS, Muscle.FOREARMS)
        val lowerSet = setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES, Muscle.ADDUCTORS, Muscle.ABDUCTORS, Muscle.TIBIALIS)
        val upper = upperSet.sumOf { l(it).toDouble() }.toFloat()
        val lower = lowerSet.sumOf { l(it).toDouble() }.toFloat() * 1.3f
        val ul = ratio(upper, lower).pow(0.6f)
        if (upper > 0f && upper > lower * 2f) tips.add(Tip("Entrenas mucho más el tren superior: dale más días a las piernas", "Cuádriceps", (1 - ul) * 7f))
        if (lower > 0f && lower > upper * 2f) tips.add(Tip("Entrenas mucho más las piernas: añade tren superior", "Espalda y trapecio", (1 - ul) * 7f))
        val balance = pp * 10f + fb * 8f + ul * 7f

        // 3. Frecuencia (20)
        val daysPts = when (hardDays.size) {
            0 -> 0f
            1 -> 3f
            2 -> 6f
            in 3..6 -> 10f
            else -> 7f
        }
        if (hardDays.size in 1..2) tips.add(Tip("Entrena al menos 3 días por semana para progresar de verdad", null, 10f - daysPts))
        if (hardDays.size == 7) tips.add(Tip("Deja al menos un día de descanso: los músculos crecen mientras descansan", null, 3f))
        val trained = Region.values().filter { (regionDays[it]?.size ?: 0) > 0 }
        val freqRegions = if (trained.isEmpty()) 0f else trained.map { ((regionDays[it]?.size ?: 0) / 2f).coerceAtMost(1f) }.average().toFloat()
        val once = trained.filter { (regionDays[it]?.size ?: 0) == 1 }
        if (once.isNotEmpty()) {
            val names = once.take(3).joinToString(", ") { it.label }
            tips.add(Tip("Reparte $names en al menos 2 días de la semana", once[0].catalogGroup, (1 - freqRegions) * 10f))
        }
        val frequency = daysPts + freqRegions * 10f

        // 4. Cardio y movilidad (10)
        val cardioPts = (cardioDays.size / 2f).coerceAtMost(1f) * 5f
        val mobPts = (mobilityDays.size / 2f).coerceAtMost(1f) * 5f
        if (cardioDays.size < 2) tips.add(Tip("Añade cardio al menos 2 días (correr, saltar la cuerda, burpees…)", "Cardio y cuerpo completo", 5f - cardioPts))
        if (mobilityDays.size < 2) tips.add(Tip("Añade estiramientos o movilidad 2 días para evitar lesiones", "Movilidad y estiramientos", 5f - mobPts))

        // 5. Ejercicios por sesión (10)
        val active = (1..7).filter { dayMinutes[it] > 0f }
        val avg = if (active.isEmpty()) 0f else active.map { dayMinutes[it] }.average().toFloat()
        val workDays = (1..7).filter { dayCount[it] > 0 }
        val perDay = if (workDays.isEmpty()) 0f else workDays.map { dayCount[it] }.average().toFloat()
        val volume = when {
            perDay <= 0f -> 0f
            perDay >= 3.5f && perDay <= 10.5f -> 10f
            perDay >= 2f && perDay <= 14f -> 6f
            else -> 3f
        }
        if (perDay > 0f && perDay < 3.5f) {
            tips.add(Tip("Tus sesiones tienen ${perDay.roundToInt()} ejercicio(s) de media: añade 2 o 3 más", null, 10f - volume))
        }
        if (perDay > 10.5f) {
            tips.add(Tip("Haces unos ${perDay.roundToInt()} ejercicios por sesión: reparte algunos en otros días", null, 10f - volume))
        }

        val parts = listOf(
            ScorePart("Cobertura muscular", coverage.roundToInt(), 35),
            ScorePart("Equilibrio", balance.roundToInt(), 25),
            ScorePart("Frecuencia", frequency.roundToInt(), 20),
            ScorePart("Cardio y movilidad", (cardioPts + mobPts).roundToInt(), 10),
            ScorePart("Ejercicios por sesión", volume.roundToInt(), 10)
        )
        val score = if (routine.isEmpty()) 1 else parts.sumOf { it.points }.coerceIn(1, 100)

        return RoutineAnalysis(
            weekLoad.copyOf().also { if (today != null) viewLoad.copyInto(it) },
            intensity,
            exercises.map { it.distinct() },
            score, parts,
            tips.filter { it.lost > 0.4f }.sortedByDescending { it.lost }.take(4),
            trainingDays, cardioDays.size, mobilityDays.size, avg.roundToInt()
        )
    }
}
