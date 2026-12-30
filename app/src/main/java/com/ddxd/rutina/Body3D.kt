package com.ddxd.rutina

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Cuerpo 3D (sin dependencias de Android): modelo anatómico hecho de elipsoides
 * y un renderizador por software con z-buffer, iluminación y selección por píxel.
 * Ejes: x a la izquierda de la figura, y arriba, z hacia el espectador. Altura ≈ 1,76.
 */

private class V(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V(x * k, y * k, z * k)
    fun len() = sqrt(x * x + y * y + z * z)
    fun norm(): V { val l = len(); return if (l < 1e-6f) V(0f, 1f, 0f) else V(x / l, y / l, z / l) }
    fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun mirror() = V(-x, y, z)
}

private fun v(x: Number, y: Number, z: Number) = V(x.toFloat(), y.toFloat(), z.toFloat())
private fun lerpV(a: V, b: V, t: Float) = a + (b - a) * t

/** Malla lista para dibujar. */
class BodyMesh(
    val px: FloatArray, val py: FloatArray, val pz: FloatArray,
    val nx: FloatArray, val ny: FloatArray, val nz: FloatArray,
    val vPart: IntArray,
    val tris: IntArray,
    /** Músculo de cada pieza (ordinal) o -1 si es «piel». */
    val partMuscle: IntArray,
    val partOverlay: BooleanArray,
    /** Oclusión ambiental por vértice (0..1), o null. */
    val ao: FloatArray? = null,
    /** Primer triángulo de la superposición (suelo pélvico); los anteriores son el cuerpo. */
    val overlayStart: Int = Int.MAX_VALUE
)

/** Carga el modelo detallado (assets/body.bin) generado a partir de la anatomía esculpida. */
object BodyHD {
    fun load(input: java.io.InputStream): BodyMesh {
        val bytes = input.readBytes()
        val bb = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val magic = ByteArray(4); bb.get(magic)
        require(String(magic) == "IRB1") { "modelo no válido" }
        val nv = bb.int; val nt = bb.int; val pelvicStart = bb.int
        val mn = FloatArray(3) { bb.float }; val mx = FloatArray(3) { bb.float }
        val px = FloatArray(nv); val py = FloatArray(nv); val pz = FloatArray(nv)
        val nx = FloatArray(nv); val ny = FloatArray(nv); val nz = FloatArray(nv)
        val vp = IntArray(nv); val ao = FloatArray(nv)
        val skinPart = Muscle.values().size
        for (i in 0 until nv) {
            px[i] = mn[0] + (bb.short + 32768) / 65535f * (mx[0] - mn[0])
            py[i] = mn[1] + (bb.short + 32768) / 65535f * (mx[1] - mn[1])
            pz[i] = mn[2] + (bb.short + 32768) / 65535f * (mx[2] - mn[2])
            nx[i] = bb.get() / 127f; ny[i] = bb.get() / 127f; nz[i] = bb.get() / 127f
            val id = bb.get().toInt() and 255
            vp[i] = if (id == 255) skinPart else id
            ao[i] = (bb.get().toInt() and 255) / 255f
            bb.get()
        }
        val tris = IntArray(nt * 3) { bb.int }
        val pm = IntArray(skinPart + 1) { if (it < skinPart) it else -1 }
        val po = BooleanArray(skinPart + 1) { it == Muscle.PELVIC.ordinal }
        return BodyMesh(px, py, pz, nx, ny, nz, vp, tris, pm, po, ao, pelvicStart)
    }
}

object BodyModel {

    private class Part(
        val muscle: Muscle?, val c: V, val r: V, val axis: V,
        val stacks: Int, val slices: Int, val overlay: Boolean = false
    )

    private val parts = ArrayList<Part>()

    private fun res(r: V): Pair<Int, Int> {
        val m = max(r.x, max(r.y, r.z))
        return when {
            m > 0.15f -> 16 to 22
            m > 0.12f -> 14 to 20
            m > 0.07f -> 12 to 16
            m > 0.04f -> 9 to 12
            else -> 7 to 10
        }
    }

    private fun add(m: Muscle?, c: V, r: V, axis: V = v(0, 1, 0), overlay: Boolean = false, both: Boolean = true) {
        val (st, sl) = res(r)
        parts.add(Part(m, c, r, axis.norm(), st, sl, overlay))
        if (both && c.x != 0f) parts.add(Part(m, c.mirror(), r, axis.norm().mirror(), st, sl, overlay))
    }

    /** Elipsoide a lo largo de un segmento a→b. */
    private fun seg(m: Muscle?, a: V, b: V, rx: Number, rz: Number, at: Float = 0.5f, lenK: Float = 0.5f, off: V = v(0, 0, 0)) {
        val d = b - a
        add(m, lerpV(a, b, at) + off, v(rx, d.len() * lenK, rz), d)
    }

    val mesh: BodyMesh by lazy { build() }

    private fun build(): BodyMesh {
        parts.clear()
        // articulaciones (lado izquierdo; se reflejan solas)
        val shoulder = v(0.205, 1.385, 0)
        val elbow = v(0.262, 1.105, -0.012)
        val wrist = v(0.296, 0.862, 0.018)
        val hip = v(0.093, 0.88, 0)
        val knee = v(0.105, 0.49, 0.012)
        val ankle = v(0.11, 0.09, -0.012)
        val arm = elbow - shoulder
        val fore = wrist - elbow
        val thigh = knee - hip
        val shin = ankle - knee

        // ----- piel / base (relleno) -----
        add(null, v(0, 1.64, 0.004), v(0.09, 0.115, 0.1))                 // cabeza
        seg(null, v(0, 1.44, -0.006), v(0, 1.56, 0.0), 0.05, 0.048, lenK = 0.6f) // cuello
        add(null, v(0, 1.31, -0.008), v(0.178, 0.125, 0.094))            // pecho / hombros
        add(null, v(0, 1.17, -0.004), v(0.152, 0.14, 0.09))              // costillas
        add(null, v(0, 1.03, 0), v(0.128, 0.19, 0.082))                  // cintura
        add(null, v(0, 0.885, -0.004), v(0.158, 0.1, 0.093))              // pelvis
        seg(null, shoulder, elbow, 0.036, 0.036, lenK = 0.5f)             // brazo
        add(null, elbow, v(0.036, 0.04, 0.036))                           // codo
        seg(null, elbow, wrist, 0.03, 0.028, lenK = 0.52f)                // antebrazo
        val fdir = fore.norm()
        add(null, wrist + fdir * 0.068f + v(0, 0, 0.004), v(0.025, 0.06, 0.033), fdir) // mano
        seg(null, hip, knee, 0.058, 0.058, lenK = 0.5f)                   // muslo
        add(null, knee + v(0, 0, 0.012), v(0.046, 0.05, 0.048))           // rodilla
        seg(null, knee, ankle, 0.04, 0.042, lenK = 0.53f)                 // pierna
        add(null, ankle + v(0, -0.05, 0.055), v(0.04, 0.032, 0.094))      // pie

        // ----- músculos (forman la silueta) -----
        seg(Muscle.NECK, v(0.04, 1.45, 0.012), v(0.012, 1.548, 0.028), 0.016, 0.014, lenK = 0.55f)
        add(Muscle.DELTS, shoulder + v(0.012, -0.03, 0), v(0.062, 0.082, 0.064), arm.norm() + v(0, 1.4, 0))
        add(Muscle.CHEST, v(0.082, 1.29, 0.056), v(0.098, 0.078, 0.042), v(0.32, 1, 0))
        add(Muscle.TRAPS, v(0.074, 1.432, -0.02), v(0.078, 0.04, 0.046), v(-0.6, 1, 0))
        add(Muscle.TRAPS, v(0, 1.31, -0.078), v(0.052, 0.1, 0.026), both = false)
        add(Muscle.UPPER_BACK, v(0.064, 1.272, -0.074), v(0.046, 0.076, 0.026))
        add(Muscle.LATS, v(0.122, 1.14, -0.05), v(0.068, 0.155, 0.042), v(0.35, 1, 0))
        add(Muscle.LOWER_BACK, v(0.04, 0.985, -0.066), v(0.037, 0.105, 0.026))
        for (y in listOf(1.13, 1.055, 0.98)) add(Muscle.ABS, v(0.034, y, 0.066), v(0.035, 0.038, 0.018))
        add(Muscle.ABS, v(0, 0.905, 0.068), v(0.064, 0.05, 0.02), both = false)
        add(Muscle.OBLIQUES, v(0.108, 1.02, 0.026), v(0.042, 0.115, 0.058), v(-0.2, 1, 0))
        add(Muscle.BICEPS, lerpV(shoulder, elbow, 0.55f) + v(0.002, 0, 0.012), v(0.04, arm.len() * 0.43f, 0.036), arm)
        add(Muscle.TRICEPS, lerpV(shoulder, elbow, 0.47f) + v(0.006, 0, -0.012), v(0.043, arm.len() * 0.48f, 0.038), arm)
        add(Muscle.FOREARMS, lerpV(elbow, wrist, 0.42f) + v(0.002, 0, 0.002), v(0.041, fore.len() * 0.47f, 0.037), fore)
        add(Muscle.GLUTES, v(0.078, 0.852, -0.06), v(0.088, 0.094, 0.06))
        add(Muscle.ABDUCTORS, v(0.146, 0.92, -0.016), v(0.042, 0.064, 0.055))
        add(Muscle.QUADS, lerpV(hip, knee, 0.5f) + v(0.006, 0, 0.018), v(0.068, thigh.len() * 0.47f, 0.06), thigh)
        add(Muscle.HAMSTRINGS, lerpV(hip, knee, 0.52f) + v(0, 0, -0.02), v(0.064, thigh.len() * 0.45f, 0.056), thigh)
        add(Muscle.ADDUCTORS, lerpV(hip, knee, 0.34f) + v(-0.03, 0, 0.002), v(0.042, thigh.len() * 0.36f, 0.05), thigh)
        add(Muscle.CALVES, lerpV(knee, ankle, 0.3f) + v(0, 0, -0.02), v(0.05, shin.len() * 0.28f, 0.048), shin)
        add(Muscle.TIBIALIS, lerpV(knee, ankle, 0.4f) + v(0.01, 0, 0.022), v(0.028, shin.len() * 0.33f, 0.026), shin)
        add(Muscle.PELVIC, v(0, 0.83, 0.0), v(0.055, 0.02, 0.05), overlay = true)

        // ----- teselado -----
        val px = ArrayList<Float>(); val py = ArrayList<Float>(); val pz = ArrayList<Float>()
        val nx = ArrayList<Float>(); val ny = ArrayList<Float>(); val nz = ArrayList<Float>()
        val vp = ArrayList<Int>(); val tris = ArrayList<Int>()
        val pm = IntArray(parts.size); val po = BooleanArray(parts.size)
        for ((pi, p) in parts.withIndex()) {
            pm[pi] = p.muscle?.ordinal ?: -1
            po[pi] = p.overlay
            val yA = p.axis
            var xA = yA.cross(v(0, 0, 1))
            if (xA.len() < 1e-3f) xA = v(1, 0, 0)
            xA = xA.norm()
            val zA = xA.cross(yA).norm()
            val base = px.size
            for (i in 0..p.stacks) {
                val th = PI * i / p.stacks
                for (j in 0..p.slices) {
                    val ph = 2 * PI * j / p.slices
                    val ux = (sin(th) * cos(ph)).toFloat()
                    val uy = cos(th).toFloat()
                    val uz = (sin(th) * sin(ph)).toFloat()
                    val lx = ux * p.r.x; val ly = uy * p.r.y; val lz = uz * p.r.z
                    val pos = p.c + xA * lx + yA * ly + zA * lz
                    val ln = V(ux / p.r.x, uy / p.r.y, uz / p.r.z).norm()
                    val n = (xA * ln.x + yA * ln.y + zA * ln.z).norm()
                    px.add(pos.x); py.add(pos.y); pz.add(pos.z)
                    nx.add(n.x); ny.add(n.y); nz.add(n.z)
                    vp.add(pi)
                }
            }
            val row = p.slices + 1
            for (i in 0 until p.stacks) for (j in 0 until p.slices) {
                val a = base + i * row + j
                val b = a + row
                if (i != 0) { tris.add(a); tris.add(b); tris.add(a + 1) }
                if (i != p.stacks - 1) { tris.add(a + 1); tris.add(b); tris.add(b + 1) }
            }
        }
        return BodyMesh(
            px.toFloatArray(), py.toFloatArray(), pz.toFloatArray(),
            nx.toFloatArray(), ny.toFloatArray(), nz.toFloatArray(),
            vp.toIntArray(), tris.toIntArray(), pm, po
        )
    }
}

/** Renderizador por software: escribe en [pixels] (ARGB) y guarda qué músculo hay en cada píxel. */
class BodyRenderer(val w: Int, val h: Int, private val mesh: BodyMesh = BodyModel.mesh) {
    val pixels = IntArray(w * h)
    private val depth = FloatArray(w * h)
    private val ids = ByteArray(w * h)
    private val n = mesh.px.size
    private val sx = FloatArray(n); private val sy = FloatArray(n); private val sz = FloatArray(n)
    private val vr = FloatArray(n); private val vg = FloatArray(n); private val vb = FloatArray(n)
    private val vnz = FloatArray(n)

    /**
     * @param colors color base de cada músculo (ARGB; el alfa se usa en piezas de superposición)
     * @param skin color de la piel/base
     * @param highlight músculo resaltado (ordinal) o -1; [pulse] 0..1
     */
    fun render(yawDeg: Float, pitchDeg: Float, colors: IntArray, skin: Int, highlight: Int, pulse: Float) {
        java.util.Arrays.fill(pixels, 0)
        java.util.Arrays.fill(depth, -1e9f)
        java.util.Arrays.fill(ids, 0)

        val yaw = Math.toRadians(yawDeg.toDouble())
        val pitch = Math.toRadians(pitchDeg.toDouble())
        val cy = cos(yaw).toFloat(); val syw = sin(yaw).toFloat()
        val cp = cos(pitch).toFloat(); val sp = sin(pitch).toFloat()
        val scale = h * 0.9f / 1.8f
        val ox = w / 2f
        val oy = h / 2f
        val dist = 5f

        // luz fija respecto a la cámara
        val lx = -0.45f; val ly = 0.55f; val lz = 0.70f
        val ll = sqrt(lx * lx + ly * ly + lz * lz)
        val Lx = lx / ll; val Ly = ly / ll; val Lz = lz / ll
        var hx = Lx; var hy = Ly; var hz = Lz + 1f
        val hl = sqrt(hx * hx + hy * hy + hz * hz); hx /= hl; hy /= hl; hz /= hl

        for (i in 0 until n) {
            // giro (yaw sobre y, luego pitch sobre x), centrado en la cadera
            val x0 = mesh.px[i]; val y0 = mesh.py[i] - 0.88f; val z0 = mesh.pz[i]
            val x1 = x0 * cy + z0 * syw
            val z1 = -x0 * syw + z0 * cy
            val y2 = y0 * cp - z1 * sp
            val z2 = y0 * sp + z1 * cp
            val f = dist / (dist - z2)
            sx[i] = ox + x1 * scale * f
            sy[i] = oy - y2 * scale * f
            sz[i] = z2

            val a0 = mesh.nx[i]; val b0 = mesh.ny[i]; val c0 = mesh.nz[i]
            val a1 = a0 * cy + c0 * syw
            val c1 = -a0 * syw + c0 * cy
            val b2 = b0 * cp - c1 * sp
            val c2 = b0 * sp + c1 * cp
            vnz[i] = c2

            val part = mesh.vPart[i]
            val m = mesh.partMuscle[part]
            var col = if (m >= 0) colors[m] else skin
            var rr = ((col shr 16) and 255).toFloat()
            var gg = ((col shr 8) and 255).toFloat()
            var bb = (col and 255).toFloat()
            if (m >= 0 && m == highlight) {
                val k = 0.18f + 0.32f * pulse
                rr += (255 - rr) * k; gg += (255 - gg) * k; bb += (255 - bb) * k
            }
            val diff = max(0f, a1 * Lx + b2 * Ly + c2 * Lz)
            val occ = mesh.ao?.get(i) ?: 1f
            val shade = (0.40f + 0.60f * diff) * (0.5f + 0.5f * occ)
            val spec = (if (m >= 0) 0.16f else 0.08f) * max(0f, a1 * hx + b2 * hy + c2 * hz).pow(16)
            val rim = (1f - max(0f, c2)).pow(3) * 0.16f
            vr[i] = min(255f, rr * shade + 255f * (spec + rim * 0.6f))
            vg[i] = min(255f, gg * shade + 255f * (spec + rim * 0.6f))
            vb[i] = min(255f, bb * shade + 255f * (spec + rim * 0.7f))
            col = 0
        }

        val t = mesh.tris
        // pasada principal (con z-buffer)
        var k = 0
        while (k < t.size) {
            val a = t[k]; val b = t[k + 1]; val c = t[k + 2]
            k += 3
            val part = mesh.vPart[a]
            if (mesh.partOverlay[part]) continue
            if (vnz[a] + vnz[b] + vnz[c] < -0.25f) continue // cara trasera
            raster(a, b, c, (mesh.partMuscle[part] + 1).toByte(), 255)
        }
        // pasada de superposición (suelo pélvico: se ve «a través» del cuerpo)
        k = 0
        while (k < t.size) {
            val a = t[k]; val b = t[k + 1]; val c = t[k + 2]
            k += 3
            val part = mesh.vPart[a]
            if (!mesh.partOverlay[part]) continue
            if (vnz[a] + vnz[b] + vnz[c] < -0.25f) continue
            val m = mesh.partMuscle[part]
            var alpha = if (m >= 0) (colors[m] ushr 24) and 255 else 0
            if (m == highlight) alpha = max(alpha, 200)
            if (alpha < 8) continue
            raster(a, b, c, (m + 1).toByte(), alpha)
        }
    }

    private fun raster(a: Int, b: Int, c: Int, id: Byte, alpha: Int) {
        val x0 = sx[a]; val y0 = sy[a]; val x1 = sx[b]; val y1 = sy[b]; val x2 = sx[c]; val y2 = sy[c]
        val area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
        if (area > -1e-4f && area < 1e-4f) return
        val minX = max(0, kotlin.math.floor(min(x0, min(x1, x2))).toInt())
        val maxX = min(w - 1, kotlin.math.ceil(max(x0, max(x1, x2))).toInt())
        val minY = max(0, kotlin.math.floor(min(y0, min(y1, y2))).toInt())
        val maxY = min(h - 1, kotlin.math.ceil(max(y0, max(y1, y2))).toInt())
        if (minX > maxX || minY > maxY) return
        val inv = 1f / area
        // pesos baricéntricos como funciones lineales de (x, y)
        val w0dx = (y1 - y2) * inv; val w0dy = (x2 - x1) * inv
        val w1dx = (y2 - y0) * inv; val w1dy = (x0 - x2) * inv
        val za = sz[a]; val zb = sz[b]; val zc = sz[c]
        val ra = vr[a]; val rb = vr[b]; val rc = vr[c]
        val ga = vg[a]; val gb = vg[b]; val gc = vg[c]
        val ba = vb[a]; val bbv = vb[b]; val bc = vb[c]
        val overlay = alpha < 255
        for (py in minY..maxY) {
            val fy = py + 0.5f
            val fx0 = minX + 0.5f
            var w0 = ((x1 - fx0) * (y2 - fy) - (x2 - fx0) * (y1 - fy)) * inv
            var w1 = ((x2 - fx0) * (y0 - fy) - (x0 - fx0) * (y2 - fy)) * inv
            var idx = py * w + minX
            for (px in minX..maxX) {
                val w2 = 1f - w0 - w1
                if (w0 >= -1e-4f && w1 >= -1e-4f && w2 >= -1e-4f) {
                    val z = w0 * za + w1 * zb + w2 * zc
                    if (overlay) {
                        val r = (w0 * ra + w1 * rb + w2 * rc).toInt()
                        val g = (w0 * ga + w1 * gb + w2 * gc).toInt()
                        val bl = (w0 * ba + w1 * bbv + w2 * bc).toInt()
                        val dst = pixels[idx]
                        val da = (dst ushr 24) and 255
                        if (da == 0) {
                            pixels[idx] = (alpha shl 24) or (r shl 16) or (g shl 8) or bl
                        } else {
                            val k1 = alpha / 255f; val k0 = 1f - k1
                            val nr = (((dst shr 16) and 255) * k0 + r * k1).toInt()
                            val ng = (((dst shr 8) and 255) * k0 + g * k1).toInt()
                            val nb = ((dst and 255) * k0 + bl * k1).toInt()
                            pixels[idx] = (255 shl 24) or (nr shl 16) or (ng shl 8) or nb
                        }
                        if (alpha > 70) ids[idx] = id
                    } else if (z > depth[idx]) {
                        depth[idx] = z
                        val r = (w0 * ra + w1 * rb + w2 * rc).toInt()
                        val g = (w0 * ga + w1 * gb + w2 * gc).toInt()
                        val bl = (w0 * ba + w1 * bbv + w2 * bc).toInt()
                        pixels[idx] = (255 shl 24) or (r shl 16) or (g shl 8) or bl
                        ids[idx] = id
                    }
                }
                w0 += w0dx; w1 += w1dx
                idx++
            }
        }
    }

    /** Músculo bajo (x, y) en coordenadas del renderizador, buscando en un radio pequeño. */
    fun pick(x: Int, y: Int, radius: Int = 6): Muscle? {
        var best = -1
        var bestD = Int.MAX_VALUE
        for (dy in -radius..radius) for (dx in -radius..radius) {
            val xx = x + dx; val yy = y + dy
            if (xx !in 0 until w || yy !in 0 until h) continue
            val id = ids[yy * w + xx].toInt()
            if (id > 0) {
                val d = dx * dx + dy * dy
                if (d < bestD) { bestD = d; best = id - 1 }
            }
        }
        return if (best >= 0) Muscle.values()[best] else null
    }

    /** ¿Hay cuerpo en (x, y)? (para saber si un toque cayó sobre la figura) */
    fun covered(x: Int, y: Int): Boolean = x in 0 until w && y in 0 until h && (pixels[y * w + x] ushr 24) != 0
}

/** Colores del mapa de calor: neutro → acento → intenso. */
object BodyColors {
    const val HOT = 0xFFFF5A4E.toInt()
    const val PELVIC_COLOR = 0xFFFF5FA2.toInt()

    private fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        fun ch(s: Int) = ((((a shr s) and 255) * (1 - k) + ((b shr s) and 255) * k).toInt() and 255) shl s
        return (255 shl 24) or ch(16) or ch(8) or ch(0)
    }

    fun heat(t: Float, neutral: Int, accent: Int, hot: Int): Int = when {
        t <= 0.02f -> neutral
        t < 0.55f -> mix(neutral, accent, 0.25f + 0.75f * (t / 0.55f))
        else -> mix(accent, hot, (t - 0.55f) / 0.45f)
    }

    /** Colores de los 20 músculos; el suelo pélvico lleva alfa (se ve a través del cuerpo). */
    fun forIntensities(intensity: FloatArray, neutral: Int, accent: Int, hot: Int): IntArray =
        IntArray(Muscle.values().size) { i ->
            if (i == Muscle.PELVIC.ordinal) {
                // brillo rosa, como en la animación de los Kegel
                val a = if (intensity[i] <= 0.02f) 0 else (110 + 120 * intensity[i]).toInt().coerceAtMost(230)
                (a shl 24) or (PELVIC_COLOR and 0xFFFFFF)
            } else heat(intensity[i], neutral, accent, hot)
        }
}
