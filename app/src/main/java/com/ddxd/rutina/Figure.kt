package com.ddxd.rutina

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Motor de la figura animada (sin dependencias de Android).
 * Unidades «de cuerpo»: altura ≈ 1,75; x hacia delante (la figura mira a la derecha),
 * y hacia arriba, suelo en y = 0.
 */

data class P(val x: Float, val y: Float) {
    operator fun plus(o: P) = P(x + o.x, y + o.y)
    operator fun minus(o: P) = P(x - o.x, y - o.y)
    operator fun times(k: Float) = P(x * k, y * k)
    fun len() = sqrt(x * x + y * y)
    fun norm(): P {
        val l = len()
        return if (l < 1e-5f) P(0f, 1f) else P(x / l, y / l)
    }

    /** Gira en sentido antihorario (radianes). */
    fun rot(a: Float): P {
        val c = cos(a)
        val s = sin(a)
        return P(x * c - y * s, x * s + y * c)
    }
}

fun p(x: Number, y: Number) = P(x.toFloat(), y.toFloat())

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerp(a: P, b: P, t: Float) = P(lerp(a.x, b.x, t), lerp(a.y, b.y, t))

/** Pose clave: puntos principales; codos y rodillas se calculan solos. */
data class Pose(
    val hip: P,
    val shoulder: P,
    val handN: P,           // mano cercana
    val handF: P,           // mano lejana
    val footN: P,
    val footF: P,
    val head: Float = 0f,   // inclinación de la cabeza en grados (+ = hacia el pecho)
    val glow: Float = 0f    // activación del suelo pélvico 0..1
) {
    fun lerpTo(o: Pose, t: Float) = Pose(
        lerp(hip, o.hip, t), lerp(shoulder, o.shoulder, t),
        lerp(handN, o.handN, t), lerp(handF, o.handF, t),
        lerp(footN, o.footN, t), lerp(footF, o.footF, t),
        lerp(head, o.head, t), lerp(glow, o.glow, t)
    )
}

sealed class Prop {
    /** Banco / cajón: rectángulo desde el suelo. */
    data class Box(val x1: Float, val x2: Float, val h: Float) : Prop()

    /** Barra horizontal (dominadas, paralelas). */
    data class Bar(val x1: Float, val x2: Float, val y: Float) : Prop()

    /** Pared vertical. */
    data class Wall(val x: Float, val h: Float) : Prop()
}

class Move(
    val frames: List<Pose>,
    /** Duración (ms) de cada transición: frame i → i+1; la última vuelve al primero. */
    val durations: List<Int>,
    val cues: List<String>,
    val props: List<Prop> = emptyList(),
    val dumbbells: Boolean = false,
    val front: Boolean = false,
    val pelvic: Boolean = false,
    val toes: Boolean = false
) {
    val total: Int = durations.sum().coerceAtLeast(1)

    fun poseAt(ms: Long): Pose {
        if (frames.size == 1) return frames[0]
        var t = (ms % total).toInt()
        for (i in frames.indices) {
            val d = durations[i]
            if (t < d) {
                val f = t.toFloat() / d
                val e = f * f * (3f - 2f * f) // suavizado
                return frames[i].lerpTo(frames[(i + 1) % frames.size], e)
            }
            t -= d
        }
        return frames[0]
    }
}

/** Esqueleto resuelto, listo para dibujar. */
class Skel(
    val hip: P, val shoulder: P, val headC: P, val neckEnd: P,
    val armRootN: P, val elbowN: P, val handN: P,
    val armRootF: P, val elbowF: P, val handF: P,
    val legRootN: P, val kneeN: P, val footN: P,
    val legRootF: P, val kneeF: P, val footF: P,
    val glow: Float
) {
    fun points() = listOf(
        hip, shoulder, headC, armRootN, elbowN, handN, armRootF, elbowF, handF,
        legRootN, kneeN, footN, legRootF, kneeF, footF
    )
}

object Body {
    const val THIGH = 0.45f
    const val SHIN = 0.45f
    const val TORSO = 0.55f
    const val NECK = 0.08f
    const val HEAD = 0.12f
    const val UPPER = 0.30f
    const val FORE = 0.28f

    /** Cinemática inversa de dos segmentos. bend: +1 antihorario, -1 horario. */
    fun ik(root: P, target: P, l1: Float, l2: Float, bend: Float): Pair<P, P> {
        val v = target - root
        val dist = v.len()
        val u = if (dist < 1e-4f) P(0f, -1f) else v * (1f / dist)
        val d = dist.coerceIn(abs(l1 - l2) + 0.002f, l1 + l2 - 0.002f)
        val end = root + u * d
        val c = ((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f)
        val joint = root + u.rot(acos(c) * bend) * l1
        return joint to end
    }

    fun solve(pose: Pose, front: Boolean): Skel {
        val dir = (pose.shoulder - pose.hip).norm()
        val shoulder = pose.hip + dir * TORSO
        val headDir = dir.rot(Math.toRadians(-pose.head.toDouble()).toFloat())
        val neckEnd = shoulder + headDir * NECK
        val headC = neckEnd + headDir * HEAD

        val perp = P(dir.y, -dir.x) // hacia la derecha de la figura vista de frente
        val armN: P
        val armF: P
        val legN: P
        val legF: P
        val elbowBendN: Float
        val elbowBendF: Float
        val kneeBendN: Float
        val kneeBendF: Float
        if (front) {
            armN = shoulder + perp * 0.19f
            armF = shoulder - perp * 0.19f
            legN = pose.hip + perp * 0.10f
            legF = pose.hip - perp * 0.10f
            elbowBendN = 1f; elbowBendF = -1f
            kneeBendN = 1f; kneeBendF = -1f
        } else {
            armN = shoulder; armF = shoulder
            legN = pose.hip; legF = pose.hip
            elbowBendN = -1f; elbowBendF = -1f
            kneeBendN = 1f; kneeBendF = 1f
        }
        val (eN, hN) = ik(armN, pose.handN, UPPER, FORE, elbowBendN)
        val (eF, hF) = ik(armF, pose.handF, UPPER, FORE, elbowBendF)
        val (kN, fN) = ik(legN, pose.footN, THIGH, SHIN, kneeBendN)
        val (kF, fF) = ik(legF, pose.footF, THIGH, SHIN, kneeBendF)
        return Skel(
            pose.hip, shoulder, headC, neckEnd,
            armN, eN, hN, armF, eF, hF,
            legN, kN, fN, legF, kF, fF, pose.glow
        )
    }
}
