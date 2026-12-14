package com.ddxd.rutina

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Semanas anteriores con su porcentaje y barras por día. */
class HistoryActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)
        Store.checkWeekRollover(this)

        findViewById<View>(R.id.btnBack).setOnClickListener { finishWithSlide() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })

        val weeks = Store.history(this)
        val recycler = findViewById<RecyclerView>(R.id.recyclerHistory)
        recycler.layoutManager = LinearLayoutManager(this)
        val free = 4
        val pro = Pro.isPro(this)
        val visible = if (pro) weeks else weeks.take(free)
        val hidden = weeks.size - visible.size
        recycler.adapter = Adapter(visible, hidden) { ProActivity.require(this) }
        findViewById<View>(R.id.txtEmpty).visibility = if (weeks.isEmpty()) View.VISIBLE else View.GONE

        val summary = findViewById<TextView>(R.id.txtSummary)
        if (weeks.isNotEmpty()) {
            val avg = weeks.map { it.percent }.average().toInt()
            val best = weeks.maxOf { it.percent }
            var streak = 0
            for (w in weeks) if (w.percent >= 70) streak++ else break
            summary.text = "${weeks.size} semanas · media $avg% · mejor $best%" +
                if (streak > 1) " · racha de $streak semanas ≥70% 🔥" else ""
        } else {
            summary.visibility = View.GONE
        }
    }

    private class Adapter(
        val weeks: List<WeekRecord>,
        val hidden: Int,
        val onLocked: () -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val range: TextView = v.findViewById(R.id.txtRange)
            val detail: TextView = v.findViewById(R.id.txtDetail)
            val pct: TextView = v.findViewById(R.id.txtPct)
            val bars: LinearLayout = v.findViewById(R.id.bars)
        }

        class LockVH(v: View) : RecyclerView.ViewHolder(v)

        private val animated = HashSet<Int>()

        override fun getItemViewType(position: Int) = if (position >= weeks.size) 1 else 0

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inf = LayoutInflater.from(parent.context)
            return if (viewType == 1) {
                LockVH(inf.inflate(R.layout.item_locked, parent, false))
            } else {
                VH(inf.inflate(R.layout.item_history, parent, false))
            }
        }

        override fun getItemCount() = weeks.size + if (hidden > 0) 1 else 0

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (holder is LockVH) {
                holder.itemView.findViewById<TextView>(R.id.txtLocked).text =
                    "$hidden semanas más en tu historial · desbloquéalas con Pro"
                holder.itemView.setOnClickListener { onLocked() }
                return
            }
            val h = holder as VH
            val w = weeks[position]
            val ctx = h.itemView.context
            h.range.text = Week.rangeLabel(w.start)
            h.detail.text = "${w.totalDone} de ${w.totalPlanned} ejercicios · ${w.perfectDays} días completos"
            h.pct.text = "${w.percent}%"
            h.pct.setTextColor(
                Themes.color(
                    ctx, when {
                        w.percent >= 100 -> R.color.done
                        w.percent >= 50 -> R.color.accent
                        else -> R.color.text2
                    }
                )
            )
            val anim = animated.add(position)
            WeekUi.bindBars(h.bars, w, anim)
        }
    }
}
