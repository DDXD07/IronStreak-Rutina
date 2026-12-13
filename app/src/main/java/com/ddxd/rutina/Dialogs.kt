package com.ddxd.rutina

import android.app.Activity
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object Dialogs {

    /** Diálogo para elegir cuántas repeticiones / segundos / minutos hacer cada día. */
    fun amount(
        act: Activity,
        title: String,
        amount: Int,
        unit: Medida,
        onSave: (Int, Medida) -> Unit,
        onRemove: (() -> Unit)? = null
    ) {
        val v = act.layoutInflater.inflate(R.layout.dialog_amount, null)
        val edt = v.findViewById<EditText>(R.id.edtAmount)
        val rg = v.findViewById<RadioGroup>(R.id.rgUnit)
        edt.setText(amount.toString())
        edt.setSelection(edt.text.length)
        rg.check(
            when (unit) {
                Medida.REPS -> R.id.rbReps
                Medida.SEG -> R.id.rbSeg
                Medida.MIN -> R.id.rbMin
            }
        )

        fun selectedUnit(): Medida = when (rg.checkedRadioButtonId) {
            R.id.rbSeg -> Medida.SEG
            R.id.rbMin -> Medida.MIN
            else -> Medida.REPS
        }

        fun step(): Int = if (selectedUnit() == Medida.SEG) 5 else 1

        v.findViewById<Button>(R.id.btnMinus).setOnClickListener {
            val n = (edt.text.toString().toIntOrNull() ?: 0) - step()
            edt.setText(maxOf(1, n).toString())
        }
        v.findViewById<Button>(R.id.btnPlus).setOnClickListener {
            val n = (edt.text.toString().toIntOrNull() ?: 0) + step()
            edt.setText(minOf(99999, n).toString())
        }

        val b = MaterialAlertDialogBuilder(act)
            .setTitle(title)
            .setView(v)
            .setPositiveButton("Guardar") { _, _ ->
                val n = edt.text.toString().toIntOrNull() ?: 0
                if (n > 0) {
                    onSave(n, selectedUnit())
                } else {
                    Toast.makeText(act, "Pon una cantidad mayor que 0", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
        if (onRemove != null) {
            b.setNeutralButton("Quitar") { _, _ -> onRemove() }
        }
        b.show()
    }
}
