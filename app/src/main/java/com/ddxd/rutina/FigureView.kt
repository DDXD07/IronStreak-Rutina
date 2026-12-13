package com.ddxd.rutina

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

/** Dibuja y anima en bucle la figura de un movimiento. */
class FigureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var move: Move? = null
        set(value) {
            field = value
            computeBounds()
            start = SystemClock.uptimeMillis()
            invalidate()
        }

    /** Si no es null, controla el brillo pélvico (lo usa el cronómetro guiado). */
    var glowTarget: Float? = null

    private var glowNow = 0f
    private var start = SystemClock.uptimeMillis()
    private var bx0 = -1f
    private var bx1 = 1f
    private var by0 = 0f
    private var by1 = 2f

    private val accent = ContextCompat.getColor(context, R.color.accent)
    private val lineColor = ContextCompat.getColor(context, R.color.line)
    private val propColor = ContextCompat.getColor(context, R.color.text2)
    private val glowColor = 0xFFFF5FA2.toInt()

    private val limb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = accent
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val prop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = propColor
        alpha = 140
    }
    private val rect = RectF()

    private fun computeBounds() {
        val mv = move ?: return
        var x0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE
        var y0 = 0f
        var y1 = -Float.MAX_VALUE
        val steps = 24
        for (i in 0 until steps) {
            val s = Body.solve(mv.poseAt(mv.total.toLong() * i / steps), mv.front)
            for (pt in s.points()) {
                x0 = minOf(x0, pt.x); x1 = maxOf(x1, pt.x)
                y0 = minOf(y0, pt.y); y1 = maxOf(y1, pt.y)
            }
        }
        for (pr in mv.props) {
            when (pr) {
                is Prop.Box -> { x0 = minOf(x0, pr.x1); x1 = maxOf(x1, pr.x2); y1 = maxOf(y1, pr.h) }
                is Prop.Bar -> { x0 = minOf(x0, pr.x1); x1 = maxOf(x1, pr.x2); y1 = maxOf(y1, pr.y) }
                is Prop.Wall -> { x0 = minOf(x0, pr.x); x1 = maxOf(x1, pr.x); y1 = maxOf(y1, pr.h) }
            }
        }
        // margen para cabeza y grosor, y tamaño mínimo para que todas se vean a escala parecida
        x0 -= 0.2f; x1 += 0.2f; y1 += 0.15f; y0 -= 0.05f
        val minW = 1.7f
        val minH = 1.3f
        if (x1 - x0 < minW) { val c = (x0 + x1) / 2; x0 = c - minW / 2; x1 = c + minW / 2 }
        if (y1 - y0 < minH) { y1 = y0 + minH }
        bx0 = x0; bx1 = x1; by0 = y0; by1 = y1
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val mv = move ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = 12f * resources.displayMetrics.density
        val sc = minOf((w - 2 * pad) / (bx1 - bx0), (h - 2 * pad) / (by1 - by0))
        val ox = (w - (bx1 - bx0) * sc) / 2f - bx0 * sc
        val oy = (h + (by1 - by0) * sc) / 2f + by0 * sc
        fun X(x: Float) = ox + x * sc
        fun Y(y: Float) = oy - y * sc

        val pose = mv.poseAt(SystemClock.uptimeMillis() - start)
        val s = Body.solve(pose, mv.front)

        // suelo
        prop.strokeWidth = 2f * resources.displayMetrics.density
        prop.color = lineColor
        prop.alpha = 255
        canvas.drawLine(X(bx0 + 0.05f), Y(0f), X(bx1 - 0.05f), Y(0f), prop)

        // sombra
        fill.color = lineColor
        fill.alpha = 200
        val cx = (s.footN.x + s.footF.x + s.hip.x) / 3f
        rect.set(X(cx - 0.35f), Y(0f) - 0.03f * sc, X(cx + 0.35f), Y(0f) + 0.03f * sc)
        canvas.drawOval(rect, fill)

        // accesorios
        prop.color = propColor
        prop.alpha = 150
        prop.strokeWidth = 0.035f * sc
        for (pr in mv.props) {
            when (pr) {
                is Prop.Box -> {
                    rect.set(X(pr.x1), Y(pr.h), X(pr.x2), Y(0f))
                    canvas.drawRoundRect(rect, 0.04f * sc, 0.04f * sc, prop)
                }
                is Prop.Bar -> canvas.drawLine(X(pr.x1), Y(pr.y), X(pr.x2), Y(pr.y), prop)
                is Prop.Wall -> canvas.drawLine(X(pr.x), Y(0f), X(pr.x), Y(pr.h), prop)
            }
        }

        limb.strokeWidth = 0.075f * sc
        fun line(alpha: Int, vararg pts: P) {
            limb.alpha = alpha
            for (i in 0 until pts.size - 1) {
                canvas.drawLine(X(pts[i].x), Y(pts[i].y), X(pts[i + 1].x), Y(pts[i + 1].y), limb)
            }
        }
        val far = if (mv.front) 255 else 105

        // extremidades lejanas
        line(far, s.armRootF, s.elbowF, s.handF)
        line(far, s.legRootF, s.kneeF, s.footF)
        // tronco
        line(255, s.hip, s.shoulder, s.neckEnd)
        if (mv.front) {
            line(255, s.armRootN, s.armRootF)
            line(255, s.legRootN, s.legRootF)
        }
        fill.color = accent
        fill.alpha = 255
        canvas.drawCircle(X(s.headC.x), Y(s.headC.y), Body.HEAD * sc, fill)
        // extremidades cercanas
        line(255, s.legRootN, s.kneeN, s.footN)
        line(255, s.armRootN, s.elbowN, s.handN)

        // puntas de los pies (gemelos, saltos)
        if (mv.toes) {
            for ((foot, a) in listOf(s.footN to 255, s.footF to far)) {
                val dy = foot.y.coerceIn(0f, 0.11f)
                val dx = kotlin.math.sqrt(0.12f * 0.12f - dy * dy)
                line(a, foot, P(foot.x + dx, foot.y - dy))
            }
        }

        // mancuernas
        if (mv.dumbbells) {
            fill.color = propColor
            fill.alpha = 230
            for (hp in listOf(s.handN, s.handF)) {
                canvas.drawCircle(X(hp.x), Y(hp.y), 0.055f * sc, fill)
            }
        }

        // suelo pélvico
        if (mv.pelvic) {
            val target = glowTarget ?: s.glow
            glowNow += (target - glowNow) * 0.12f
            fill.color = glowColor
            fill.alpha = (60 + 170 * glowNow).toInt().coerceIn(0, 255)
            canvas.drawCircle(X(s.hip.x), Y(s.hip.y), (0.07f + 0.06f * glowNow) * sc, fill)
            fill.alpha = (40 * glowNow).toInt()
            canvas.drawCircle(X(s.hip.x), Y(s.hip.y), (0.13f + 0.12f * glowNow) * sc, fill)
        }

        if (isShown) postInvalidateOnAnimation()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) invalidate()
    }
}
