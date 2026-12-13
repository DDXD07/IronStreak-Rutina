package com.ddxd.rutina

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Lista de ejercicios del día con su casilla de «hecho». */
class RoutineAdapter(
    private val onToggle: (RoutineItem, Boolean) -> Unit,
    private val onLong: ((RoutineItem) -> Unit)? = null
) : RecyclerView.Adapter<RoutineAdapter.VH>() {

    private var items: List<RoutineItem> = emptyList()
    private var done: Set<String> = emptySet()

    fun submit(newItems: List<RoutineItem>, newDone: Set<String>) {
        items = newItems
        done = newDone
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val amount: TextView = v.findViewById(R.id.txtAmount)
        val unit: TextView = v.findViewById(R.id.txtUnit)
        val name: TextView = v.findViewById(R.id.txtName)
        val group: TextView = v.findViewById(R.id.txtGroup)
        val check: CheckBox = v.findViewById(R.id.chkDone)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_routine, parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        val isDone = item.id in done
        h.amount.text = item.amount.toString()
        h.unit.text = item.unit.largo
        h.name.text = item.name
        h.group.text = ExerciseCatalog.emojiFor(item.group) + " " + item.group

        h.name.paintFlags = if (isDone) {
            h.name.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            h.name.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }
        h.itemView.alpha = if (isDone) 0.55f else 1f

        h.check.setOnCheckedChangeListener(null)
        h.check.isChecked = isDone
        h.check.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }

        h.itemView.setOnClickListener { h.check.toggle() }
        h.itemView.setOnLongClickListener {
            val cb = onLong
            if (cb != null) {
                cb(item)
                true
            } else {
                false
            }
        }
    }
}
