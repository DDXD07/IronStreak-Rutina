package com.ddxd.rutina

import java.text.Normalizer

enum class Medida(val key: String, val corto: String, val largo: String) {
    REPS("reps", "rep", "repeticiones"),
    SEG("seg", "seg", "segundos"),
    MIN("min", "min", "minutos");

    companion object {
        fun fromKey(k: String?): Medida = values().firstOrNull { it.key == k } ?: REPS
    }
}

data class Exercise(val id: String, val name: String, val group: String, val unit: Medida) {
    val defaultAmount: Int
        get() = when (unit) {
            Medida.REPS -> 10
            Medida.SEG -> 30
            Medida.MIN -> 10
        }
}

object ExerciseCatalog {
    const val CUSTOM_GROUP = "Mis ejercicios"

    /** Grupos musculares / partes del cuerpo, en el orden en que se muestran. */
    val groups: List<Pair<String, String>> = listOf(
        "Pecho" to "🏋️",
        "Espalda y trapecio" to "🦾",
        "Hombros" to "🤸",
        "Bíceps" to "💪",
        "Tríceps" to "💪",
        "Antebrazos y agarre" to "✊",
        "Abdomen" to "🔥",
        "Oblicuos" to "🌀",
        "Zona lumbar" to "🧍",
        "Glúteos" to "🍑",
        "Cuádriceps" to "🦵",
        "Isquiotibiales (femoral)" to "🦵",
        "Aductores y abductores" to "🦿",
        "Pantorrillas y tibiales" to "🦶",
        "Cuello" to "🙆",
        "Cardio y cuerpo completo" to "❤️",
        "Movilidad y estiramientos" to "🧘",
        CUSTOM_GROUP to "⭐"
    )

    // ":S" = se mide en segundos, ":M" = en minutos, sin sufijo = repeticiones.
    private val raw: Map<String, String> = linkedMapOf(
        "Pecho" to "Flexiones|Flexiones con rodillas apoyadas|Flexiones inclinadas (manos elevadas)|" +
            "Flexiones declinadas (pies elevados)|Flexiones abiertas|Flexiones arqueras|Flexiones con palmada|" +
            "Flexiones a una mano|Press de banca con barra|Press de banca con mancuernas|" +
            "Press inclinado con mancuernas|Press declinado|Aperturas con mancuernas|Cruces en polea|" +
            "Fondos en paralelas (pecho)|Pullover con mancuerna|Press de pecho en máquina|Pec deck (contractor)|" +
            "Flexiones isométricas abajo:S",
        "Espalda y trapecio" to "Dominadas|Dominadas supinas (chin-ups)|Dominadas negativas|Remo invertido (australianas)|" +
            "Jalón al pecho|Remo con barra|Remo con mancuerna a una mano|Remo en polea baja|Remo en máquina|" +
            "Remo con banda elástica|Peso muerto convencional|Pullover en polea|Encogimientos de hombros (trapecio)|" +
            "Remo con toalla en puerta|Colgado activo de la barra:S",
        "Hombros" to "Press militar con barra|Press de hombros con mancuernas|Press Arnold|Elevaciones laterales|" +
            "Elevaciones frontales|Pájaros (deltoide posterior)|Face pull|Remo al mentón|Flexiones pike|" +
            "Flexiones en pino (handstand)|Pino contra la pared:S|Círculos de brazos:S|Plancha con toques de hombro|" +
            "Elevaciones Y-T-W",
        "Bíceps" to "Curl con barra|Curl con mancuernas|Curl martillo|Curl concentrado|Curl en banco Scott|" +
            "Curl en polea|Curl con banda elástica|Curl inclinado con mancuernas|Curl 21s|Curl con mochila o garrafa",
        "Tríceps" to "Fondos en banco o silla|Fondos en paralelas (tríceps)|Flexiones diamante|Press francés|" +
            "Extensión de tríceps sobre la cabeza|Patada de tríceps|Extensión en polea (pushdown)|" +
            "Press de banca agarre cerrado|Flexiones cerradas",
        "Antebrazos y agarre" to "Curl de muñeca|Curl de muñeca inverso|Curl inverso con barra|Paseo del granjero:S|" +
            "Colgarse de la barra:S|Apretar pinza / pelota (handgrip)|Rodillo de muñeca|Sujetar discos con pinza:S",
        "Abdomen" to "Abdominales (crunch)|Encogimientos inversos|Elevación de piernas tumbado|" +
            "Elevación de piernas colgado|Plancha:S|Plancha con brazos extendidos:S|Bicho muerto (dead bug)|" +
            "Hollow hold:S|Abdominales en V (V-ups)|Sit-ups|Rueda abdominal|Tijeras|Patadas de aleteo (flutter kicks):S|" +
            "Toques de punta de pie|Abdominales en L (L-sit):S",
        "Oblicuos" to "Plancha lateral:S|Giros rusos|Crunch bicicleta|Toques de talones|Crunch oblicuo|" +
            "Leñador con polea o banda|Limpiaparabrisas|Plancha con giro de cadera|Elevación lateral de cadera",
        "Zona lumbar" to "Superman|Superman isométrico:S|Hiperextensiones|Bird dog (perro de caza)|Buenos días|" +
            "Natación en el suelo:S|Puente de espalda",
        "Glúteos" to "Puente de glúteo|Puente de glúteo a una pierna|Hip thrust|Patada de glúteo en cuadrupedia|" +
            "Sentadilla sumo|Zancadas hacia atrás|Step-up (subir al banco)|Peso muerto rumano con mancuernas|" +
            "Patada de glúteo en polea|Frog pumps",
        "Cuádriceps" to "Sentadillas|Sentadilla con barra|Sentadilla goblet|Sentadilla búlgara|Sentadilla con salto|" +
            "Sentadilla en pared (isométrica):S|Zancadas|Zancadas caminando|Zancadas con salto|Prensa de piernas|" +
            "Extensión de cuádriceps|Sentadilla pistol|Sissy squat|Sentadilla frontal",
        "Isquiotibiales (femoral)" to "Peso muerto rumano|Curl femoral tumbado|Curl femoral sentado|Curl nórdico|" +
            "Peso muerto a una pierna|Puente con talones en silla|Kettlebell swing|Curl femoral con toalla o fitball",
        "Aductores y abductores" to "Abducción en máquina|Aducción en máquina|Patada lateral tumbado|" +
            "Almeja (clamshell)|Fire hydrant|Plancha Copenhague:S|Caminata lateral con banda|Sentadilla cosaca",
        "Pantorrillas y tibiales" to "Elevación de talones de pie|Elevación de talones a una pierna|" +
            "Elevación de talones sentado|Elevación de talones en escalón|Elevación de puntas (tibial)|" +
            "Saltos de tobillo (pogo)|Caminar de puntillas:S",
        "Cuello" to "Flexión de cuello|Extensión de cuello|Inclinación lateral de cuello|Isometría de cuello:S|" +
            "Retracción de mentón",
        "Cardio y cuerpo completo" to "Burpees|Jumping jacks|Escaladores (mountain climbers)|Rodillas al pecho:S|" +
            "Saltar la cuerda:M|Correr:M|Caminar:M|Bicicleta:M|Nadar:M|Boxeo de sombra:M|Saltos al cajón|" +
            "Sprints:S|Elíptica:M|Remo ergómetro:M|Subir escaleras:M|Thrusters|Paso del oso:S|Saltos de estrella|" +
            "Baile / aeróbicos:M|Comba doble (double unders)",
        "Movilidad y estiramientos" to "Estiramiento de isquiotibiales:S|Estiramiento de cuádriceps:S|" +
            "Estiramiento de pecho:S|Estiramiento de hombros:S|Estiramiento de tríceps:S|Gato-camello|" +
            "Postura del niño:S|Cobra:S|Postura de la paloma:S|Mariposa:S|Rotaciones de cadera|Círculos de tobillo|" +
            "Rotación torácica|Saludo al sol|Estiramiento de pantorrillas:S|Estiramiento de cuello:S|Perro boca abajo:S"
    )

    val all: List<Exercise> by lazy {
        val list = mutableListOf<Exercise>()
        for ((group, items) in raw) {
            for (token in items.split("|")) {
                val t = token.trim()
                if (t.isEmpty()) continue
                val (name, unit) = when {
                    t.endsWith(":S") -> t.dropLast(2) to Medida.SEG
                    t.endsWith(":M") -> t.dropLast(2) to Medida.MIN
                    else -> t to Medida.REPS
                }
                list.add(Exercise(slug(group) + "__" + slug(name), name.trim(), group, unit))
            }
        }
        list
    }

    fun emojiFor(group: String): String = groups.firstOrNull { it.first == group }?.second ?: "⭐"

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    fun slug(s: String): String = normalize(s).replace(Regex("[^a-z0-9]+"), "_").trim('_')
}
