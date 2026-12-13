package com.ddxd.rutina

import android.graphics.Paint
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Tarjetas de los ejercicios del día con su círculo de «hecho» animado. */
class RoutineAdapter(
    private val onToggle: (RoutineItem, Boolean) -> Unit,
    private val onLong: ((RoutineItem) -> Unit)? = null,
    private val onPlay: ((RoutineItem) -> Unit)? = null
) : RecyclerView.Adapter<RoutineAdapter.VH>() {

    private var items: List<RoutineItem> = emptyList()
    private val done = HashSet<String>()

    fun submit(newItems: List<RoutineItem>, newDone: Set<String>) {
        items = newItems
        done.clear()
        done.addAll(newDone)
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val content: View = v.findViewById(R.id.content)
        val amount: TextView = v.findViewById(R.id.txtAmount)
        val unit: TextView = v.findViewById(R.id.txtUnit)
        val name: TextView = v.findViewById(R.id.txtName)
        val group: TextView = v.findViewById(R.id.txtGroup)
        val checkArea: View = v.findViewById(R.id.checkArea)
        val checkBg: View = v.findViewById(R.id.checkBg)
        val checkIcon: ImageView = v.findViewById(R.id.checkIcon)
        val play: View = v.findViewById(R.id.btnPlay)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_routine, parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        h.amount.text = item.amount.toString()
        h.unit.text = item.unit.largo
        h.name.text = item.name
        h.group.text = if (ExerciseCatalog.guidedFor(item) != null) {
            ExerciseCatalog.emojiFor(item.group) + "  Guiado · " + item.group
        } else {
            ExerciseCatalog.emojiFor(item.group) + "  " + item.group
        }
        h.unit.text = if (ExerciseCatalog.guidedFor(item) != null) "series" else item.unit.largo
        applyState(h, item.id in done, false)

        val playCb = onPlay
        if (playCb != null && ExerciseCatalog.hasTimer(item)) {
            h.play.visibility = View.VISIBLE
            h.play.setOnClickListener {
                Anim.pop(it, 1.2f)
                playCb(item)
            }
        } else {
            h.play.visibility = View.GONE
            h.play.setOnClickListener(null)
        }

        val toggle = View.OnClickListener {
            val now = item.id !in done
            if (now) done.add(item.id) else done.remove(item.id)
            applyState(h, now, true)
            h.itemView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onToggle(item, now)
        }
        h.checkArea.setOnClickListener(toggle)
        h.itemView.setOnClickListener(toggle)
        h.itemView.setOnLongClickListener {
            val cb = onLong ?: return@setOnLongClickListener false
            h.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            cb(item)
            true
        }
    }

    private fun applyState(h: VH, isDone: Boolean, animate: Boolean) {
        h.checkIcon.animate().cancel()
        h.checkBg.animate().cancel()
        h.content.animate().cancel()

        h.checkBg.setBackgroundResource(if (isDone) R.drawable.bg_check_on else R.drawable.bg_check_off)
        h.name.paintFlags = if (isDone) {
            h.name.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            h.name.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }
        val alpha = if (isDone) 0.45f else 1f

        if (!animate) {
            h.content.alpha = alpha
            h.checkIcon.visibility = if (isDone) View.VISIBLE else View.INVISIBLE
            h.checkIcon.scaleX = 1f
            h.checkIcon.scaleY = 1f
            h.checkBg.scaleX = 1f
            h.checkBg.scaleY = 1f
            return
        }

        h.content.animate().alpha(alpha).setDuration(260).start()
        if (isDone) {
            h.checkIcon.visibility = View.VISIBLE
            h.checkIcon.scaleX = 0f
            h.checkIcon.scaleY = 0f
            h.checkIcon.animate().scaleX(1f).scaleY(1f).setDuration(380)
                .setInterpolator(OvershootInterpolator(3f)).start()
            Anim.pop(h.checkBg, 1.22f)
        } else {
            h.checkIcon.animate().scaleX(0f).scaleY(0f).setDuration(160)
                .withEndAction { h.checkIcon.visibility = View.INVISIBLE }.start()
        }
    }
}
