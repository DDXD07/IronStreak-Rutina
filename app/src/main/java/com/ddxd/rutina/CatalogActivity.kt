package com.ddxd.rutina

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Catálogo de ejercicios clasificados por músculo / parte del cuerpo. */
class CatalogActivity : AppCompatActivity() {

    private lateinit var adapter: CatalogAdapter
    private lateinit var btnDone: Button
    private var query = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_catalog)
        title = "Elige tus ejercicios"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        adapter = CatalogAdapter { ex -> onPick(ex) }
        val recycler = findViewById<RecyclerView>(R.id.recyclerCatalog)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<EditText>(R.id.edtSearch).doAfterTextChanged {
            query = it?.toString() ?: ""
            refresh()
        }
        btnDone = findViewById(R.id.btnDone)
        btnDone.setOnClickListener { finish() }
        refresh()
    }

    private fun refresh() {
        val routine = Store.getRoutine(this).associateBy { it.id }
        val all = ExerciseCatalog.all + Store.getCustom(this)
        val q = ExerciseCatalog.normalize(query.trim())
        val filtered = if (q.isEmpty()) all else all.filter {
            ExerciseCatalog.normalize(it.name).contains(q) || ExerciseCatalog.normalize(it.group).contains(q)
        }
        val rows = mutableListOf<CatalogAdapter.Row>()
        for ((group, emoji) in ExerciseCatalog.groups) {
            val inGroup = filtered.filter { it.group == group }
            if (inGroup.isEmpty()) continue
            val count = inGroup.count { it.id in routine }
            val suffix = if (count > 0) "  ($count elegidos)" else ""
            rows.add(CatalogAdapter.Row.Header("$emoji  $group$suffix"))
            inGroup.forEach { rows.add(CatalogAdapter.Row.Item(it)) }
        }
        adapter.submit(rows, routine)
        btnDone.text = "Listo · ${routine.size} ejercicios en tu rutina"
    }

    private fun onPick(ex: Exercise) {
        val existing = Store.getRoutine(this).firstOrNull { it.id == ex.id }
        Dialogs.amount(
            this, ex.name,
            existing?.amount ?: ex.defaultAmount,
            existing?.unit ?: ex.unit,
            onSave = { n, u ->
                Store.upsert(this, RoutineItem(ex.id, ex.name, ex.group, n, u))
                refresh()
            },
            onRemove = if (existing != null) {
                {
                    Store.remove(this, ex.id)
                    refresh()
                }
            } else {
                null
            }
        )
    }

    private fun createCustom() {
        val v = layoutInflater.inflate(R.layout.dialog_custom, null)
        val edt = v.findViewById<EditText>(R.id.edtName)
        val sp = v.findViewById<Spinner>(R.id.spGroup)
        val names = ExerciseCatalog.groups.map { it.first }
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        sp.setSelection(names.indexOf(ExerciseCatalog.CUSTOM_GROUP).coerceAtLeast(0))

        MaterialAlertDialogBuilder(this)
            .setTitle("Crear ejercicio")
            .setView(v)
            .setPositiveButton("Siguiente") { _, _ ->
                val name = edt.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(this, "Escribe un nombre", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val group = names[sp.selectedItemPosition.coerceIn(0, names.size - 1)]
                val ex = Exercise("custom_" + System.currentTimeMillis(), name, group, Medida.REPS)
                Store.addCustom(this, ex)
                refresh()
                onPick(ex)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.catalog, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_custom) {
            createCustom()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}

class CatalogAdapter(
    private val onClick: (Exercise) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    sealed class Row {
        data class Header(val title: String) : Row()
        data class Item(val ex: Exercise) : Row()
    }

    private var rows: List<Row> = emptyList()
    private var routine: Map<String, RoutineItem> = emptyMap()

    fun submit(newRows: List<Row>, newRoutine: Map<String, RoutineItem>) {
        rows = newRows
        routine = newRoutine
        notifyDataSetChanged()
    }

    class HeaderVH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.txtHeader)
    }

    class ItemVH(v: View) : RecyclerView.ViewHolder(v) {
        val name: TextView = v.findViewById(R.id.txtName)
        val state: TextView = v.findViewById(R.id.txtState)
    }

    override fun getItemViewType(position: Int): Int =
        if (rows[position] is Row.Header) 0 else 1

    override fun getItemCount(): Int = rows.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inf = LayoutInflater.from(parent.context)
        return if (viewType == 0) {
            HeaderVH(inf.inflate(R.layout.item_header, parent, false))
        } else {
            ItemVH(inf.inflate(R.layout.item_catalog, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is Row.Header -> (holder as HeaderVH).title.text = row.title
            is Row.Item -> {
                val h = holder as ItemVH
                val ctx = h.itemView.context
                h.name.text = row.ex.name
                val r = routine[row.ex.id]
                if (r != null) {
                    h.state.text = "✓ ${r.amount} ${r.unit.corto}"
                    h.state.setTextColor(ContextCompat.getColor(ctx, R.color.hecho))
                } else {
                    h.state.text = "+ Añadir"
                    h.state.setTextColor(ContextCompat.getColor(ctx, R.color.naranja))
                }
                h.itemView.setOnClickListener { onClick(row.ex) }
            }
        }
    }
}
