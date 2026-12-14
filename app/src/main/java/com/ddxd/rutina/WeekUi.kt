package com.ddxd.rutina

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.progressindicator.CircularProgressIndicator

/** Dibuja la tira de 7 días con su anillo de progreso. */
object WeekUi {

    fun bindStrip(
        container: LinearLayout,
        rec: WeekRecord,
        selected: Int? = null,
        animate: Boolean = true,
        onClick: ((Int) -> Unit)? = null
    ) {
        val ctx = container.context
        val keys = Week.dayKeys(rec.start)
        val today = Week.dayOfWeek()
        val isCurrent = rec.start == Week.currentStartKey()
        if (container.childCount != 7) {
            container.removeAllViews()
            val inf = LayoutInflater.from(ctx)
            repeat(7) { container.addView(inf.inflate(R.layout.item_day, container, false)) }
        }
        for (i in 0 until 7) {
            val day = i + 1
            val v = container.getChildAt(i)
            val letter = v.findViewById<TextView>(R.id.dayLetter)
            val num = v.findViewById<TextView>(R.id.dayNum)
            val ring = v.findViewById<CircularProgressIndicator>(R.id.dayRing)

            val planned = rec.planned[i]
            val done = rec.done[i]
            val pct = if (planned == 0) 0 else done * 100 / planned
            val isToday = isCurrent && day == today
            val isFuture = isCurrent && day > today

            letter.text = Week.LETTERS[i]
            num.text = Week.dayNumber(keys[i]).toString()
            letter.setTextColor(ContextCompat.getColor(ctx, if (isToday) R.color.accent else R.color.text2))
            num.setTypeface(null, if (isToday || day == selected) Typeface.BOLD else Typeface.NORMAL)
            num.setTextColor(
                ContextCompat.getColor(
                    ctx, when {
                        day == selected -> R.color.accent
                        planned == 0 || isFuture -> R.color.text2
                        else -> R.color.text
                    }
                )
            )
            ring.setIndicatorColor(ContextCompat.getColor(ctx, if (pct >= 100) R.color.done else R.color.accent))
            ring.setProgressCompat(pct, animate)
            num.background = if (day == selected) {
                ContextCompat.getDrawable(ctx, R.drawable.bg_circle_soft)
            } else {
                null
            }
            if (onClick != null) {
                v.setOnClickListener {
                    Anim.pop(it, 1.1f)
                    onClick(day)
                }
            } else {
                v.isClickable = false
                v.background = null
            }
        }
    }

    /** Barras verticales por día para el historial. */
    fun bindBars(container: LinearLayout, rec: WeekRecord, animate: Boolean) {
        val ctx = container.context
        if (container.childCount != 7) {
            container.removeAllViews()
            val inf = LayoutInflater.from(ctx)
            repeat(7) { container.addView(inf.inflate(R.layout.item_bar, container, false)) }
        }
        val d = ctx.resources.displayMetrics.density
        val full = (56 * d).toInt()
        for (i in 0 until 7) {
            val v = container.getChildAt(i)
            v.findViewById<TextView>(R.id.barLabel).text = Week.LETTERS[i]
            val fill = v.findViewById<View>(R.id.barFill)
            val planned = rec.planned[i]
            val frac = if (planned == 0) 0f else (rec.done[i].toFloat() / planned).coerceIn(0f, 1f)
            val target = (full * frac).toInt()
            fill.alpha = if (frac >= 1f) 1f else 0.75f
            fill.background = ContextCompat.getDrawable(ctx, R.drawable.bg_bar_fill)
            if (frac >= 1f) fill.background?.setTint(ContextCompat.getColor(ctx, R.color.done))
            val lp = fill.layoutParams
            if (!animate) {
                lp.height = target
                fill.layoutParams = lp
            } else {
                lp.height = 0
                fill.layoutParams = lp
                android.animation.ValueAnimator.ofInt(0, target).apply {
                    duration = 600
                    startDelay = i * 50L
                    addUpdateListener {
                        val p = fill.layoutParams
                        p.height = it.animatedValue as Int
                        fill.layoutParams = p
                    }
                    start()
                }
            }
        }
    }
}
