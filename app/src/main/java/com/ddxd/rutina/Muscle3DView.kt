package com.ddxd.rutina

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** Cuerpo 3D interactivo: arrastra para girar, toca un músculo para seleccionarlo. */
class Muscle3DView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), BodyDisplay {

    override var onPick: ((Muscle?) -> Unit)? = null

    override fun asView(): View = this

    var yaw = 18f
        private set
    private val pitch = 7f
    private var velocity = 0f            // grados por ms
    private var autoRotate = true
    private var lastTouchAt = 0L
    private var lastFrameAt = 0L
    private var snap: ValueAnimator? = null

    override var highlight: Muscle? = null
        set(value) {
            field = value
            requestFrame()
        }

    private val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    private val skin = if (night) 0xFF9497A6.toInt() else 0xFFE1E3EB.toInt()
    private val neutral = if (night) 0xFF777A8A.toInt() else 0xFFC9CCD9.toInt()
    private val accent = Themes.color(context, R.color.accent)
    private var colors = BodyColors.forIntensities(FloatArray(Muscle.values().size), neutral, accent, BodyColors.HOT)

    // ---------- render en segundo plano (doble búfer) ----------
    private val thread = HandlerThread("cuerpo3d").apply { start() }
    private val bg = Handler(thread.looper)
    private val busy = AtomicBoolean(false)
    @Volatile private var renderer: BodyRenderer? = null
    private var front: Bitmap? = null
    private var back: Bitmap? = null
    private var hasFrame = false

    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val src = Rect()
    private val dst = RectF()

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var dragging = false
    private var tracker: VelocityTracker? = null
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    override fun setIntensities(intensity: FloatArray) {
        colors = BodyColors.forIntensities(intensity, neutral, accent, BodyColors.HOT)
        requestFrame()
    }

    /** Gira suavemente hasta mirar de frente (0) o de espaldas (180). */
    override fun turnTo(target: Float) {
        snap?.cancel()
        velocity = 0f
        autoRotate = false
        lastTouchAt = SystemClock.uptimeMillis()
        var from = yaw % 360f
        if (from < 0) from += 360f
        var diff = target - from
        while (diff > 180f) diff -= 360f
        while (diff < -180f) diff += 360f
        snap = ValueAnimator.ofFloat(from, from + diff).apply {
            duration = 650
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { yaw = it.animatedValue as Float; requestFrame() }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val rw = minOf(w, 420)
        val rh = (rw.toFloat() * h / w).toInt().coerceAtLeast(1)
        val r = BodyRenderer(rw, rh)
        val b1 = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
        val b2 = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
        bg.post {
            renderer = r
            post {
                front = b1
                back = b2
                hasFrame = false
                busy.set(false)
                requestFrame()
            }
        }
        shadowPaint.shader = RadialGradient(
            w / 2f, h * 0.94f, w * 0.28f,
            intArrayOf(if (night) 0x55000000 else 0x33000000, 0x00000000),
            null, Shader.TileMode.CLAMP
        )
    }

    private fun requestFrame() {
        val r = renderer ?: return
        val target = back ?: return
        if (!busy.compareAndSet(false, true)) return
        val y = yaw
        val cols = colors
        val hl = highlight?.ordinal ?: -1
        val pulse = (sin(SystemClock.uptimeMillis() / 230.0) * 0.5 + 0.5).toFloat()
        bg.post {
            r.render(y, pitch, cols, skin, hl, pulse)
            if (target.width == r.w && target.height == r.h) target.setPixels(r.pixels, 0, r.w, 0, 0, r.w, r.h)
            post {
                if (back === target) {
                    back = front
                    front = target
                    hasFrame = true
                }
                busy.set(false)
                invalidate()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrameAt == 0L) 16f else (now - lastFrameAt).coerceAtMost(50L).toFloat()
        lastFrameAt = now

        // inercia y giro automático
        var moved = false
        if (!dragging && velocity != 0f) {
            yaw += velocity * dt
            velocity *= exp(-dt / 380f)
            if (abs(velocity) < 0.003f) velocity = 0f
            moved = true
        }
        if (!autoRotate && !dragging && snap?.isRunning != true && now - lastTouchAt > 4000L) autoRotate = true
        if (autoRotate && !dragging && velocity == 0f && snap?.isRunning != true) {
            yaw += 0.014f * dt
            moved = true
        }
        if (moved || highlight != null) requestFrame()

        canvas.drawOval(width * 0.25f, height * 0.915f, width * 0.75f, height * 0.965f, shadowPaint)
        val f = front
        if (f != null && hasFrame) {
            src.set(0, 0, f.width, f.height)
            dst.set(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawBitmap(f, src, dst, bmpPaint)
        }
        if (isShown) postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                snap?.cancel()
                downX = e.x; downY = e.y; lastX = e.x
                dragging = false
                velocity = 0f
                autoRotate = false
                lastTouchAt = SystemClock.uptimeMillis()
                tracker?.recycle()
                tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(e)
                val dx = e.x - downX
                val dy = e.y - downY
                if (!dragging) {
                    if (abs(dy) > slop && abs(dy) > abs(dx)) {
                        // gesto vertical: deja desplazar la pantalla
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return false
                    }
                    if (abs(dx) > slop) dragging = true
                }
                if (dragging) {
                    yaw += (e.x - lastX) * 0.45f
                    lastX = e.x
                    requestFrame()
                }
                lastTouchAt = SystemClock.uptimeMillis()
            }
            MotionEvent.ACTION_UP -> {
                tracker?.addMovement(e)
                if (dragging) {
                    tracker?.computeCurrentVelocity(1)
                    velocity = ((tracker?.xVelocity ?: 0f) * 0.45f).coerceIn(-1.2f, 1.2f)
                } else {
                    pick(e.x, e.y)
                    performClick()
                }
                dragging = false
                lastTouchAt = SystemClock.uptimeMillis()
                tracker?.recycle(); tracker = null
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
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
        val r = renderer ?: return
        val rx = (x * r.w / width).toInt()
        val ry = (y * r.h / height).toInt()
        val m = r.pick(rx, ry, 5)
        if (m != null) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        highlight = m
        onPick?.invoke(m)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        snap?.cancel()
        thread.quitSafely()
    }
}
