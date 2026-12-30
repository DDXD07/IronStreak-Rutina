package com.ddxd.rutina

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** Lo que el panel necesita de cualquier vista del cuerpo (OpenGL o por software). */
interface BodyDisplay {
    var onPick: ((Muscle?) -> Unit)?
    var highlight: Muscle?
    fun setIntensities(intensity: FloatArray)
    fun turnTo(target: Float)
    fun asView(): View
    fun pause() {}
    fun resume() {}
}

/**
 * Cuerpo 3D detallado (~200 000 triángulos) dibujado con OpenGL ES 3 y antialiasing.
 * Arrastra para girar, pellizca para acercar, doble toque para volver, toca un músculo.
 */
class MuscleGLView(context: Context, private val onFail: () -> Unit) : GLSurfaceView(context), BodyDisplay {

    companion object {
        private const val TAG = "MuscleGLView"
        @Volatile private var cached: BodyMesh? = null

        fun mesh(ctx: Context): BodyMesh =
            cached ?: synchronized(this) {
                cached ?: ctx.assets.open("body.bin").use { BodyHD.load(it) }.also { cached = it }
            }

        private const val BODY_VS = """
#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aExtra;
layout(location = 3) in vec3 aColor;
uniform mat4 uMvp;
uniform mat3 uRot;
out vec3 vNormal;
out vec3 vColor;
out float vAo;
out float vId;
void main() {
    vNormal = uRot * aNormal;
    vColor = aColor;
    vAo = aExtra.x;
    vId = aExtra.y;
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""
        private const val BODY_FS = """
#version 300 es
precision mediump float;
in vec3 vNormal;
in vec3 vColor;
in float vAo;
in float vId;
uniform float uHighlight;
uniform float uPulse;
uniform float uAlpha;
uniform float uOverlay;
out vec4 fragColor;
void main() {
    vec3 n = normalize(vNormal);
    vec3 L = normalize(vec3(-0.45, 0.55, 0.70));
    vec3 F = normalize(vec3(0.65, 0.15, 0.45));
    vec3 Hh = normalize(L + vec3(0.0, 0.0, 1.0));
    float wrap = max((dot(n, L) + 0.3) / 1.3, 0.0);
    float fill = max(dot(n, F), 0.0) * 0.22;
    float spec = pow(max(dot(n, Hh), 0.0), 32.0) * 0.16;
    float rim = pow(1.0 - max(n.z, 0.0), 3.0) * 0.2;
    float hl = 1.0 - smoothstep(0.15, 0.45, abs(vId - uHighlight));
    vec3 base = mix(vColor, vec3(1.0), hl * (0.16 + 0.3 * uPulse));
    float ao = mix(0.45, 1.0, vAo);
    vec3 col = base * (0.28 + 0.66 * wrap + fill) * ao + vec3(spec + rim * 0.55);
    float a = uAlpha;
    if (uOverlay > 0.5) {
        a *= 0.35 + 0.65 * abs(n.z);
        col = base * (0.75 + 0.25 * wrap);
    }
    fragColor = vec4(col, a);
}
"""
        private const val SHADOW_VS = """
#version 300 es
layout(location = 0) in vec2 aCorner;
uniform mat4 uMvp;
out vec2 vUv;
void main() {
    vUv = aCorner;
    gl_Position = uMvp * vec4(aCorner.x * 0.34, 0.0, aCorner.y * 0.22, 1.0);
}
"""
        private const val SHADOW_FS = """
#version 300 es
precision mediump float;
in vec2 vUv;
uniform float uStrength;
out vec4 fragColor;
void main() {
    float d = length(vUv);
    float a = 1.0 - smoothstep(0.0, 1.0, d);
    fragColor = vec4(0.0, 0.0, 0.0, a * a * uStrength);
}
"""
    }

    override var onPick: ((Muscle?) -> Unit)? = null

    override var highlight: Muscle? = null
        set(value) {
            field = value
            requestRender()
        }

    // estado de la cámara (se lee en el hilo de OpenGL)
    @Volatile private var yaw = 18f
    @Volatile private var zoom = 1f
    @Volatile private var panY = 0f
    private val pitch = 6f
    private var velocity = 0f
    private var autoRotate = true
    private var lastTouchAt = 0L
    private var lastFrameAt = 0L
    private var anim: ValueAnimator? = null

    private val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    private val skin = if (night) 0xFF9497A6.toInt() else 0xFFE1E3EB.toInt()
    private val neutral = if (night) 0xFF777A8A.toInt() else 0xFFC9CCD9.toInt()
    private val accent = Themes.color(context, R.color.accent)
    private val bg = Themes.color(context, R.color.surface)
    @Volatile private var muscleColors = BodyColors.forIntensities(FloatArray(Muscle.values().size), neutral, accent, BodyColors.HOT)
    @Volatile private var colorsDirty = true
    @Volatile private var meshRef: BodyMesh? = null

    private val renderer = Renderer()

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(MsaaChooser())
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    override fun asView(): View = this
    override fun pause() = onPause()
    override fun resume() = onResume()

    override fun setIntensities(intensity: FloatArray) {
        muscleColors = BodyColors.forIntensities(intensity, neutral, accent, BodyColors.HOT)
        colorsDirty = true
        requestRender()
    }

    private fun stopAuto() {
        anim?.cancel()
        velocity = 0f
        autoRotate = false
        lastTouchAt = SystemClock.uptimeMillis()
    }

    override fun turnTo(target: Float) {
        stopAuto()
        var from = yaw % 360f
        if (from < 0) from += 360f
        var diff = target - from
        while (diff > 180f) diff -= 360f
        while (diff < -180f) diff += 360f
        val z0 = zoom; val p0 = panY
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 650
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener {
                val f = it.animatedValue as Float
                yaw = from + diff * f
                zoom = z0 + (1f - z0) * f
                panY = p0 * (1f - f)
                requestRender()
            }
            start()
        }
    }

    private fun zoomTo(target: Float, pan: Float) {
        stopAuto()
        val z0 = zoom; val p0 = panY
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener {
                val f = it.animatedValue as Float
                zoom = z0 + (target - z0) * f
                panY = p0 + (pan - p0) * f
                requestRender()
            }
            start()
        }
    }

    private fun clampPan(p: Float): Float {
        val lim = 0.92f * (1f - 1f / zoom)
        return p.coerceIn(-lim, lim)
    }

    // ---------- bucle de animación en el hilo de la interfaz ----------
    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            val dt = if (lastFrameAt == 0L) 16f else (now - lastFrameAt).coerceAtMost(50L).toFloat()
            lastFrameAt = now
            if (!dragging && velocity != 0f) {
                yaw += velocity * dt
                velocity *= exp(-dt / 380f)
                if (abs(velocity) < 0.003f) velocity = 0f
            }
            if (!autoRotate && !dragging && anim?.isRunning != true && zoom < 1.05f && now - lastTouchAt > 4000L) autoRotate = true
            if (autoRotate && !dragging && velocity == 0f && anim?.isRunning != true) yaw += 0.014f * dt
            requestRender()
            if (isAttachedToWindow) postOnAnimation(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lastFrameAt = 0L
        postOnAnimation(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    // ---------- gestos ----------
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var scaling = false
    private var tracker: VelocityTracker? = null
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(d: ScaleGestureDetector): Boolean {
            stopAuto(); scaling = true
            return true
        }

        override fun onScale(d: ScaleGestureDetector): Boolean {
            zoom = (zoom * d.scaleFactor).coerceIn(1f, 3.4f)
            panY = clampPan(panY)
            requestRender()
            return true
        }
    })

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (zoom > 1.2f) {
                zoomTo(1f, 0f)
            } else {
                // acercar hacia la altura tocada
                val ny = 1f - 2f * e.y / height
                val worldY = ny * Camera3D.tanHalf(zoom) * Camera3D.DIST + panY
                zoomTo(2.4f, (worldY).coerceIn(-0.92f * (1 - 1 / 2.4f), 0.92f * (1 - 1 / 2.4f)))
            }
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            pick(e.x, e.y)
            return true
        }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaler.onTouchEvent(e)
        gestures.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stopAuto()
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                dragging = false; scaling = false
                tracker?.recycle()
                tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                scaling = true
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(e)
                if (scaling || e.pointerCount > 1) {
                    lastX = e.x; lastY = e.y
                    return true
                }
                val dx = e.x - downX
                val dy = e.y - downY
                if (!dragging) {
                    if (zoom < 1.05f && abs(dy) > slop && abs(dy) > abs(dx)) {
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return false
                    }
                    if (abs(dx) > slop || abs(dy) > slop) dragging = true
                }
                if (dragging) {
                    yaw += (e.x - lastX) * 0.45f / zoom.coerceAtMost(1.6f)
                    if (zoom >= 1.05f) {
                        val worldPerPx = 2f * Camera3D.tanHalf(zoom) * Camera3D.DIST / height
                        panY = clampPan(panY + (e.y - lastY) * worldPerPx)
                    }
                    lastX = e.x; lastY = e.y
                    requestRender()
                }
                lastTouchAt = SystemClock.uptimeMillis()
            }
            MotionEvent.ACTION_UP -> {
                tracker?.addMovement(e)
                if (dragging && !scaling) {
                    tracker?.computeCurrentVelocity(1)
                    velocity = ((tracker?.xVelocity ?: 0f) * 0.45f).coerceIn(-1.2f, 1.2f)
                }
                dragging = false; scaling = false
                lastTouchAt = SystemClock.uptimeMillis()
                tracker?.recycle(); tracker = null
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false; scaling = false
                tracker?.recycle(); tracker = null
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun pick(x: Float, y: Float) {
        val mesh = meshRef ?: return
        val ray = Camera3D.ray(x, y, width, height, yaw, pitch, zoom, panY)
        val pelvicVisible = ((muscleColors[Muscle.PELVIC.ordinal] ushr 24) and 255) > 8 || highlight == Muscle.PELVIC
        val m = Camera3D.pick(mesh, ray, pelvicVisible)
        if (m != null) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        highlight = m
        onPick?.invoke(m)
    }

    // ---------- OpenGL ----------
    private class MsaaChooser : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val es3 = 0x40 // EGL_OPENGL_ES3_BIT_KHR
            fun pick(samples: Int): EGLConfig? {
                val base = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, es3
                )
                val ms = if (samples > 0) intArrayOf(EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, samples) else intArrayOf()
                val attrs = base + ms + intArrayOf(EGL10.EGL_NONE)
                val num = IntArray(1)
                val cfgs = arrayOfNulls<EGLConfig>(1)
                if (!egl.eglChooseConfig(display, attrs, cfgs, 1, num) || num[0] == 0) return null
                return cfgs[0]
            }
            return pick(4) ?: pick(2) ?: pick(0) ?: throw IllegalStateException("Sin configuración EGL")
        }
    }

    private inner class Renderer : GLSurfaceView.Renderer {
        private var prog = 0
        private var shadowProg = 0
        private var vao = 0
        private var shadowVao = 0
        private var colorVbo = 0
        private var bodyCount = 0
        private var overlayStart = 0
        private var overlayCount = 0
        private var colorBuf: FloatBuffer? = null
        private var vPart: IntArray = IntArray(0)
        private var partMuscle: IntArray = IntArray(0)
        private var aspect = 1f
        private var ok = false

        private fun fbuf(n: Int): FloatBuffer =
            ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

        private fun shader(type: Int, src: String): Int {
            val s = GLES30.glCreateShader(type)
            GLES30.glShaderSource(s, src)
            GLES30.glCompileShader(s)
            val st = IntArray(1)
            GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, st, 0)
            if (st[0] == 0) throw IllegalStateException("shader: " + GLES30.glGetShaderInfoLog(s))
            return s
        }

        private fun program(vs: String, fs: String): Int {
            val p = GLES30.glCreateProgram()
            GLES30.glAttachShader(p, shader(GLES30.GL_VERTEX_SHADER, vs))
            GLES30.glAttachShader(p, shader(GLES30.GL_FRAGMENT_SHADER, fs))
            GLES30.glLinkProgram(p)
            val st = IntArray(1)
            GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, st, 0)
            if (st[0] == 0) throw IllegalStateException("link: " + GLES30.glGetProgramInfoLog(p))
            return p
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            try {
                val mesh = mesh(context)
                meshRef = mesh
                prog = program(BODY_VS.trimIndent(), BODY_FS.trimIndent())
                shadowProg = program(SHADOW_VS.trimIndent(), SHADOW_FS.trimIndent())

                val n = mesh.px.size
                val inter = fbuf(n * 8)
                for (i in 0 until n) {
                    inter.put(mesh.px[i]); inter.put(mesh.py[i]); inter.put(mesh.pz[i])
                    inter.put(mesh.nx[i]); inter.put(mesh.ny[i]); inter.put(mesh.nz[i])
                    inter.put(mesh.ao?.get(i) ?: 1f)
                    val m = mesh.partMuscle[mesh.vPart[i]]
                    inter.put(if (m >= 0) m.toFloat() else 99f)
                }
                inter.position(0)
                val idx = ByteBuffer.allocateDirect(mesh.tris.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
                idx.put(mesh.tris); idx.position(0)
                vPart = mesh.vPart; partMuscle = mesh.partMuscle
                overlayStart = minOf(mesh.overlayStart, mesh.tris.size / 3)
                bodyCount = overlayStart * 3
                overlayCount = mesh.tris.size - bodyCount
                colorBuf = fbuf(n * 3)

                val ids = IntArray(4)
                GLES30.glGenBuffers(4, ids, 0)
                val vbo = ids[0]; val ibo = ids[1]; colorVbo = ids[2]; val shadowVbo = ids[3]
                val vaos = IntArray(2)
                GLES30.glGenVertexArrays(2, vaos, 0)
                vao = vaos[0]; shadowVao = vaos[1]

                GLES30.glBindVertexArray(vao)
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, n * 32, inter, GLES30.GL_STATIC_DRAW)
                GLES30.glEnableVertexAttribArray(0)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 32, 0)
                GLES30.glEnableVertexAttribArray(1)
                GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 32, 12)
                GLES30.glEnableVertexAttribArray(2)
                GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 32, 24)
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, colorVbo)
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, n * 12, null, GLES30.GL_DYNAMIC_DRAW)
                GLES30.glEnableVertexAttribArray(3)
                GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, 12, 0)
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
                GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.tris.size * 4, idx, GLES30.GL_STATIC_DRAW)
                GLES30.glBindVertexArray(0)

                GLES30.glBindVertexArray(shadowVao)
                val quad = fbuf(8).apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, shadowVbo)
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 32, quad, GLES30.GL_STATIC_DRAW)
                GLES30.glEnableVertexAttribArray(0)
                GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
                GLES30.glBindVertexArray(0)

                colorsDirty = true
                ok = true
            } catch (t: Throwable) {
                Log.e(TAG, "No se pudo iniciar el cuerpo 3D", t)
                ok = false
                post { onFail() }
            }
        }

        override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
            GLES30.glViewport(0, 0, w, h)
            aspect = if (h > 0) w.toFloat() / h else 1f
        }

        private fun uploadColors() {
            val buf = colorBuf ?: return
            val cols = muscleColors
            val sr = ((skin shr 16) and 255) / 255f; val sg = ((skin shr 8) and 255) / 255f; val sb = (skin and 255) / 255f
            buf.position(0)
            for (i in vPart.indices) {
                val m = partMuscle[vPart[i]]
                if (m < 0) {
                    buf.put(sr); buf.put(sg); buf.put(sb)
                } else {
                    val c = cols[m]
                    buf.put(((c shr 16) and 255) / 255f); buf.put(((c shr 8) and 255) / 255f); buf.put((c and 255) / 255f)
                }
            }
            buf.position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, colorVbo)
            GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, vPart.size * 12, buf)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES30.glClearColor(((bg shr 16) and 255) / 255f, ((bg shr 8) and 255) / 255f, (bg and 255) / 255f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            if (!ok) return
            if (colorsDirty) {
                colorsDirty = false
                uploadColors()
            }
            val mvp = Camera3D.mvp(yaw, pitch, zoom, panY, aspect)
            val rot = Camera3D.rot3(yaw, pitch)

            // sombra en el suelo
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glUseProgram(shadowProg)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(shadowProg, "uMvp"), 1, false, mvp, 0)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(shadowProg, "uStrength"), if (night) 0.45f else 0.22f)
            GLES30.glBindVertexArray(shadowVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

            // cuerpo
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glDepthFunc(GLES30.GL_LEQUAL)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glUseProgram(prog)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(prog, "uMvp"), 1, false, mvp, 0)
            GLES30.glUniformMatrix3fv(GLES30.glGetUniformLocation(prog, "uRot"), 1, false, rot, 0)
            val hl = highlight
            GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uHighlight"), hl?.ordinal?.toFloat() ?: -100f)
            val pulse = (sin(SystemClock.uptimeMillis() / 230.0) * 0.5 + 0.5).toFloat()
            GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uPulse"), pulse)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uAlpha"), 1f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uOverlay"), 0f)
            GLES30.glBindVertexArray(vao)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, bodyCount, GLES30.GL_UNSIGNED_INT, 0)

            // suelo pélvico «a través» del cuerpo
            val pa = ((muscleColors[Muscle.PELVIC.ordinal] ushr 24) and 255) / 255f
            val alpha = if (hl == Muscle.PELVIC) maxOf(pa, 0.8f) else pa
            if (overlayCount > 0 && alpha > 0.03f) {
                GLES30.glDisable(GLES30.GL_DEPTH_TEST)
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uAlpha"), alpha)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uOverlay"), 1f)
                GLES30.glDrawElements(GLES30.GL_TRIANGLES, overlayCount, GLES30.GL_UNSIGNED_INT, bodyCount * 4)
            }
            GLES30.glBindVertexArray(0)
        }
    }
}
