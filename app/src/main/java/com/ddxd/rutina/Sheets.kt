package com.ddxd.rutina

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** Paneles deslizables desde abajo. */
object Sheets {

    /** Elegir cuántas repeticiones / segundos / minutos hacer cada día. */
    fun amount(
        act: Activity,
        title: String,
        subtitle: String,
        amount: Int,
        unit: Medida,
        days: Set<Int>,
        onSave: (Int, Medida, Set<Int>) -> Unit,
        onRemove: (() -> Unit)? = null
    ) {
        val dialog = BottomSheetDialog(act)
        val v = act.layoutInflater.inflate(R.layout.sheet_amount, null)
        dialog.setContentView(v)

        v.findViewById<TextView>(R.id.txtTitle).text = title
        v.findViewById<TextView>(R.id.txtSubtitle).text = subtitle

        val edt = v.findViewById<EditText>(R.id.edtAmount)
        edt.setText(amount.toString())

        val chips = v.findViewById<ChipGroup>(R.id.chipUnit)
        chips.check(
            when (unit) {
                Medida.REPS -> R.id.chipReps
                Medida.SEG -> R.id.chipSeg
                Medida.MIN -> R.id.chipMin
            }
        )

        fun selectedUnit(): Medida = when (chips.checkedChipId) {
            R.id.chipSeg -> Medida.SEG
            R.id.chipMin -> Medida.MIN
            else -> Medida.REPS
        }

        fun bump(dir: Int) {
            val step = if (selectedUnit() == Medida.SEG) 5 else 1
            val n = ((edt.text.toString().toIntOrNull() ?: 0) + dir * step).coerceIn(1, 99999)
            edt.setText(n.toString())
            Anim.pop(edt, 1.08f)
        }

        val dayGroup = v.findViewById<ChipGroup>(R.id.chipDays)
        val dayChips = (1..7).map { d ->
            val chip = act.layoutInflater.inflate(R.layout.item_day_chip, dayGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = Week.LETTERS[d - 1]
            chip.isChecked = d in days
            chip.setOnCheckedChangeListener { c, _ -> Anim.pop(c, 1.12f) }
            dayGroup.addView(chip)
            chip
        }
        fun selectedDays(): Set<Int> = (1..7).filter { dayChips[it - 1].isChecked }.toSet()

        repeatWhileHeld(v.findViewById(R.id.btnMinus)) { bump(-1) }
        repeatWhileHeld(v.findViewById(R.id.btnPlus)) { bump(1) }

        v.findViewById<Button>(R.id.btnSave).setOnClickListener {
            val n = edt.text.toString().toIntOrNull() ?: 0
            if (n <= 0) {
                Toast.makeText(act, "Pon una cantidad mayor que 0", Toast.LENGTH_SHORT).show()
                Anim.pop(edt, 1.2f)
                return@setOnClickListener
            }
            val ds = selectedDays()
            if (ds.isEmpty()) {
                Toast.makeText(act, "Elige al menos un día", Toast.LENGTH_SHORT).show()
                Anim.pop(dayGroup, 1.05f)
                return@setOnClickListener
            }
            onSave(n, selectedUnit(), ds)
            dialog.dismiss()
        }

        val btnRemove = v.findViewById<Button>(R.id.btnRemove)
        if (onRemove != null) {
            btnRemove.visibility = View.VISIBLE
            btnRemove.setOnClickListener {
                onRemove()
                dialog.dismiss()
            }
        }

        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.show()
    }

    /** Crear un ejercicio propio. */
    fun custom(act: Activity, onCreate: (String, String) -> Unit) {
        val dialog = BottomSheetDialog(act)
        val v = act.layoutInflater.inflate(R.layout.sheet_custom, null)
        dialog.setContentView(v)

        val edt = v.findViewById<EditText>(R.id.edtName)
        val group = v.findViewById<ChipGroup>(R.id.chipGroups)
        val names = ExerciseCatalog.groups.map { it.first }
        for ((i, pair) in ExerciseCatalog.groups.withIndex()) {
            val chip = act.layoutInflater.inflate(R.layout.item_chip, group, false) as Chip
            chip.id = View.generateViewId()
            chip.tag = i
            chip.text = pair.second + "  " + pair.first
            group.addView(chip)
            if (pair.first == ExerciseCatalog.CUSTOM_GROUP) chip.isChecked = true
        }

        v.findViewById<Button>(R.id.btnCreate).setOnClickListener {
            val name = edt.text.toString().trim()
            if (name.isEmpty()) {
                edt.error = "Escribe un nombre"
                return@setOnClickListener
            }
            val chip = group.findViewById<Chip>(group.checkedChipId)
            val idx = (chip?.tag as? Int) ?: names.indexOf(ExerciseCatalog.CUSTOM_GROUP)
            dialog.dismiss()
            onCreate(name, names[idx.coerceIn(0, names.size - 1)])
        }

        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.show()
    }

    /** Selector de tema de color. */
    fun theme(act: Activity, onPicked: () -> Unit) {
        val dialog = BottomSheetDialog(act)
        val v = act.layoutInflater.inflate(R.layout.sheet_theme, null)
        dialog.setContentView(v)
        val pro = Pro.isPro(act)
        v.findViewById<TextView>(R.id.txtThemeSub).text =
            if (pro) "Elige el color de acento de la app" else "Índigo es gratis · el resto se desbloquea con Pro 🔒"
        val grid = v.findViewById<android.widget.GridLayout>(R.id.grid)
        val current = Themes.current(act).key
        for (t in Themes.all) {
            val item = act.layoutInflater.inflate(R.layout.item_swatch, grid, false)
            val sw = item.findViewById<View>(R.id.swatch)
            sw.background = androidx.core.content.ContextCompat.getDrawable(act, R.drawable.bg_check_on)?.mutate()
            sw.background?.setTint(androidx.core.content.ContextCompat.getColor(act, t.swatch))
            item.findViewById<TextView>(R.id.swatchMark).text = when {
                t.key == current -> "✓"
                !t.free && !pro -> "🔒"
                else -> ""
            }
            item.findViewById<TextView>(R.id.swatchName).text = t.name
            item.setOnClickListener {
                Anim.pop(sw, 1.15f)
                if (!t.free && !pro) {
                    dialog.dismiss()
                    ProActivity.require(act)
                    return@setOnClickListener
                }
                Store.setAccent(act, t.key)
                dialog.dismiss()
                onPicked()
            }
            grid.addView(item)
        }
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.show()
    }

    /** Toque = un paso; mantener pulsado = repetir rápido. */
    @SuppressLint("ClickableViewAccessibility")
    private fun repeatWhileHeld(btn: View, action: () -> Unit) {
        val handler = Handler(Looper.getMainLooper())
        var runner: Runnable? = null
        btn.setOnClickListener { action() }
        btn.setOnLongClickListener {
            val r = object : Runnable {
                override fun run() {
                    action()
                    handler.postDelayed(this, 70)
                }
            }
            runner = r
            handler.post(r)
            true
        }
        btn.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) {
                runner?.let { handler.removeCallbacks(it) }
                runner = null
            }
            false
        }
    }
}
