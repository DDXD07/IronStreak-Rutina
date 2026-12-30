package com.ddxd.rutina

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Cámara del cuerpo 3D (matrices en orden de columnas, como OpenGL). Sin dependencias de Android. */
object Camera3D {
    const val FOV = 20f
    const val DIST = 5.6f
    const val CENTER_Y = 0.88f
    private const val NEAR = 0.5f
    private const val FAR = 20f

    fun tanHalf(zoom: Float) = tan(Math.toRadians(FOV / 2.0)).toFloat() / zoom

    /** Rotación (pitch sobre x) · (yaw sobre y), 3×3 en columnas. */
    fun rot3(yawDeg: Float, pitchDeg: Float): FloatArray {
        val y = Math.toRadians(yawDeg.toDouble()); val p = Math.toRadians(pitchDeg.toDouble())
        val cy = cos(y).toFloat(); val sy = sin(y).toFloat()
        val cp = cos(p).toFloat(); val sp = sin(p).toFloat()
        // R = Rx(p) * Ry(y)
        // filas: [cy, 0, sy], [sp*sy, cp, -sp*cy], [-cp*sy, sp, cp*cy]
        return floatArrayOf(
            cy, sp * sy, -cp * sy,      // columna 0
            0f, cp, sp,                 // columna 1
            sy, -sp * cy, cp * cy       // columna 2
        )
    }

    /** proyección · vista · modelo. */
    fun mvp(yawDeg: Float, pitchDeg: Float, zoom: Float, panY: Float, aspect: Float): FloatArray {
        val r = rot3(yawDeg, pitchDeg)
        // modelo: R · T(0, -CENTER_Y, 0); vista: T(0, -panY, -DIST)
        val mv = FloatArray(16)
        mv[0] = r[0]; mv[1] = r[1]; mv[2] = r[2]
        mv[4] = r[3]; mv[5] = r[4]; mv[6] = r[5]
        mv[8] = r[6]; mv[9] = r[7]; mv[10] = r[8]
        mv[12] = -CENTER_Y * r[3]
        mv[13] = -CENTER_Y * r[4] - panY
        mv[14] = -CENTER_Y * r[5] - DIST
        mv[15] = 1f
        val f = 1f / tanHalf(zoom)
        val p = FloatArray(16)
        p[0] = f / aspect; p[5] = f
        p[10] = (FAR + NEAR) / (NEAR - FAR); p[11] = -1f
        p[14] = 2f * FAR * NEAR / (NEAR - FAR)
        return mul(p, mv)
    }

    fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val o = FloatArray(16)
        for (c in 0 until 4) for (rr in 0 until 4) {
            var s = 0f
            for (k in 0 until 4) s += a[k * 4 + rr] * b[c * 4 + k]
            o[c * 4 + rr] = s
        }
        return o
    }

    /** Rayo en espacio del modelo para el píxel (x, y) de una vista w×h: [ox, oy, oz, dx, dy, dz]. */
    fun ray(x: Float, y: Float, w: Int, h: Int, yawDeg: Float, pitchDeg: Float, zoom: Float, panY: Float): FloatArray {
        val aspect = w.toFloat() / h
        val th = tanHalf(zoom)
        val nx = 2f * x / w - 1f
        val ny = 1f - 2f * y / h
        val dvx = nx * th * aspect; val dvy = ny * th; val dvz = -1f
        val ovx = 0f; val ovy = panY; val ovz = DIST
        val r = rot3(yawDeg, pitchDeg)
        // inversa de la rotación = traspuesta: v_model = R^T · v
        fun inv(vx: Float, vy: Float, vz: Float) = floatArrayOf(
            r[0] * vx + r[1] * vy + r[2] * vz,
            r[3] * vx + r[4] * vy + r[5] * vz,
            r[6] * vx + r[7] * vy + r[8] * vz
        )
        val o = inv(ovx, ovy, ovz); val d = inv(dvx, dvy, dvz)
        return floatArrayOf(o[0], o[1] + CENTER_Y, o[2], d[0], d[1], d[2])
    }

    /** Músculo bajo un rayo (el suelo pélvico se ve a través del cuerpo si [pelvicVisible]). */
    fun pick(mesh: BodyMesh, ray: FloatArray, pelvicVisible: Boolean): Muscle? {
        val ox = ray[0]; val oy = ray[1]; val oz = ray[2]
        val dx = ray[3]; val dy = ray[4]; val dz = ray[5]
        val t = mesh.tris
        var best = Float.MAX_VALUE
        var bestTri = -1
        var bestOverlay = -1
        var k = 0
        val total = t.size / 3
        for (tri in 0 until total) {
            val a = t[k]; val b = t[k + 1]; val c = t[k + 2]
            k += 3
            val overlay = tri >= mesh.overlayStart
            if (overlay && !pelvicVisible) continue
            val e1x = mesh.px[b] - mesh.px[a]; val e1y = mesh.py[b] - mesh.py[a]; val e1z = mesh.pz[b] - mesh.pz[a]
            val e2x = mesh.px[c] - mesh.px[a]; val e2y = mesh.py[c] - mesh.py[a]; val e2z = mesh.pz[c] - mesh.pz[a]
            val px = dy * e2z - dz * e2y; val py = dz * e2x - dx * e2z; val pz = dx * e2y - dy * e2x
            val det = e1x * px + e1y * py + e1z * pz
            if (det > -1e-9f && det < 1e-9f) continue
            val inv = 1f / det
            val sx = ox - mesh.px[a]; val sy = oy - mesh.py[a]; val sz = oz - mesh.pz[a]
            val u = (sx * px + sy * py + sz * pz) * inv
            if (u < 0f || u > 1f) continue
            val qx = sy * e1z - sz * e1y; val qy = sz * e1x - sx * e1z; val qz = sx * e1y - sy * e1x
            val vv = (dx * qx + dy * qy + dz * qz) * inv
            if (vv < 0f || u + vv > 1f) continue
            val tt = (e2x * qx + e2y * qy + e2z * qz) * inv
            if (tt <= 0f) continue
            if (overlay) {
                bestOverlay = tri
            } else if (tt < best) {
                best = tt; bestTri = tri
            }
        }
        if (bestOverlay >= 0) return Muscle.PELVIC
        if (bestTri < 0) return null
        for (j in 0 until 3) {
            val m = mesh.partMuscle[mesh.vPart[t[bestTri * 3 + j]]]
            if (m >= 0) return Muscle.values()[m]
        }
        return null
    }
}
