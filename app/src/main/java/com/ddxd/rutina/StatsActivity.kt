package com.ddxd.rutina

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import com.google.android.material.progressindicator.LinearProgressIndicator

/** Estadísticas (Pro). */
class StatsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Pro.isPro(this)) {
            ProActivity.require(this)
            finish()
            return
        }
        setContentView(R.layout.activity_stats)
        Store.checkWeekRollover(this)

        findViewById<View>(R.id.btnBack).setOnClickListener { finishWithSlide() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })

        val history = Store.history(this)
        count(R.id.valStreak, Store.currentStreak(this))
        count(R.id.valBest, Store.bestStreak(this))
        count(R.id.valTotal, Store.totalDone(this))
        count(R.id.valWeeks, history.size)
        val avg = if (history.isEmpty()) Store.currentWeek(this).percent else history.map { it.percent }.average().toInt()
        count(R.id.valAvg, avg, "%")

        val sec = Store.totalSeconds(this)
        findViewById<TextView>(R.id.valTime).text = when {
            sec >= 3600 -> "${sec / 3600} h ${(sec % 3600) / 60} min"
            else -> "${sec / 60} min"
        }

        val list = findViewById<LinearLayout>(R.id.groupsList)
        val groups = Store.groupCounts(this).take(6)
        findViewById<View>(R.id.txtGroupsEmpty).visibility = if (groups.isEmpty()) View.VISIBLE else View.GONE
        val max = groups.firstOrNull()?.second ?: 1
        groups.forEachIndexed { i, (name, n) ->
            val row = layoutInflater.inflate(R.layout.item_group_stat, list, false)
            row.findViewById<TextView>(R.id.txtGroup).text = ExerciseCatalog.emojiFor(name) + "  " + name
            row.findViewById<TextView>(R.id.txtCount).text = "$n"
            val bar = row.findViewById<LinearProgressIndicator>(R.id.bar)
            list.addView(row)
            bar.postDelayed({ bar.setProgressCompat(n * 100 / max, true) }, 300L + i * 80L)
        }

        if (savedInstanceState == null) {
            val content = findViewById<ViewGroup>(R.id.statsContent)
            for (i in 0 until content.childCount) Anim.enter(content.getChildAt(i), i * 60L)
        }
    }

    private fun count(id: Int, value: Int, suffix: String = "") {
        val tv = findViewById<TextView>(id)
        ValueAnimator.ofInt(0, value).apply {
            duration = 900
            addUpdateListener { tv.text = "${it.animatedValue}$suffix" }
            start()
        }
    }
}
