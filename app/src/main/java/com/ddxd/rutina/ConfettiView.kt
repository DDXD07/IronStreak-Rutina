package com.ddxd.rutina

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.animation.doOnEnd
import java.util.Random

/** Lluvia de confeti para celebrar la rutina completada. */
class ConfettiView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Piece(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var rot: Float, val vr: Float,
        val color: Int, val w: Float, val h: Float,
        val sway: Float, val phase: Float
    )

    private val pieces = mutableListOf<Piece>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animator: ValueAnimator? = null
    private var lastNs = 0L
    private var elapsed = 0f
    private var fade = 1f

    private val colors = intArrayOf(
        0xFF5B5BF0.toInt(), 0xFF22C55E.toInt(), 0xFFFFB020.toInt(),
        0xFFFF5A7A.toInt(), 0xFF38BDF8.toInt(), 0xFFA78BFA.toInt()
    )

    fun burst() {
        if (width == 0 || height == 0) return
        val d = resources.displayMetrics.density
        val r = Random()
        pieces.clear()
        repeat(160) {
            pieces.add(
                Piece(
                    x = r.nextFloat() * width,
                    y = -r.nextFloat() * height * 0.5f - 20f * d,
                    vx = (r.nextFloat() - 0.5f) * 120f * d,
                    vy = (180f + r.nextFloat() * 260f) * d,
                    rot = r.nextFloat() * 360f,
                    vr = (r.nextFloat() - 0.5f) * 720f,
                    color = colors[r.nextInt(colors.size)],
                    w = (6f + r.nextFloat() * 6f) * d,
                    h = (3f + r.nextFloat() * 4f) * d,
                    sway = (20f + r.nextFloat() * 40f) * d,
                    phase = r.nextFloat() * 6.28f
                )
            )
        }
        animator?.cancel()
        lastNs = 0L
        elapsed = 0f
        fade = 1f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3200
            addUpdateListener {
                val f = it.animatedFraction
                fade = if (f > 0.75f) (1f - f) / 0.25f else 1f
                step()
                invalidate()
            }
            doOnEnd {
                pieces.clear()
                invalidate()
            }
            start()
        }
    }

    private fun step() {
        val now = System.nanoTime()
        if (lastNs == 0L) {
            lastNs = now
            return
        }
        val dt = ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
        lastNs = now
        elapsed += dt
        val g = 420f * resources.displayMetrics.density
        for (p in pieces) {
            p.vy += g * dt * 0.35f
            p.x += (p.vx + kotlin.math.sin(elapsed * 3f + p.phase) * p.sway) * dt
            p.y += p.vy * dt
            p.rot += p.vr * dt
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pieces.isEmpty()) return
        val a = (fade * 255).toInt().coerceIn(0, 255)
        for (p in pieces) {
            paint.color = p.color
            paint.alpha = a
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rot)
            canvas.drawRoundRect(-p.w / 2, -p.h / 2, p.w / 2, p.h / 2, p.h / 3, p.h / 3, paint)
            canvas.restore()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
