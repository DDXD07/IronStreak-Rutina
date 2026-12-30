package com.ddxd.rutina

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** Catálogo de ejercicios clasificados por músculo / parte del cuerpo. */
class CatalogActivity : BaseActivity() {

    companion object {
        const val EXTRA_DAY = "day"
        const val EXTRA_GROUP = "group"
    }

    /** Día (1..7) desde el que se abrió el catálogo en «Mi semana», o 0. */
    private var forDay = 0

    private lateinit var adapter: CatalogAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var btnDone: Button
    private var query = ""
    private var groupFilter: String? = null
    private var lastCount = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_catalog)
        forDay = intent.getIntExtra(EXTRA_DAY, 0)

        adapter = CatalogAdapter { ex -> onPick(ex) }
        recycler = findViewById(R.id.recyclerCatalog)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<View>(R.id.btnBack).setOnClickListener { finishWithSlide() }
        findViewById<View>(R.id.btnCreate).setOnClickListener {
            Anim.pop(it)
            createCustom()
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })

        findViewById<EditText>(R.id.edtSearch).doAfterTextChanged {
            query = it?.toString() ?: ""
            refresh()
        }
        btnDone = findViewById(R.id.btnDone)
        btnDone.setOnClickListener { finishWithSlide() }

        buildFilterChips()
        refresh()
    }

    private fun buildFilterChips() {
        val group = findViewById<ChipGroup>(R.id.chipFilter)
        val inflater = layoutInflater
        fun add(label: String, value: String?) {
            val chip = inflater.inflate(R.layout.item_chip, group, false) as Chip
            chip.id = View.generateViewId()
            chip.text = label
            chip.tag = value
            group.addView(chip)
            if (value == null) chip.isChecked = true
        }
        add("Todos", null)
        for ((name, emoji) in ExerciseCatalog.groups) add("$emoji  $name", name)

        group.setOnCheckedStateChangeListener { g, ids ->
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            val chip = g.findViewById<Chip>(id)
            groupFilter = chip?.tag as? String
            refresh()
            recycler.scrollToPosition(0)
            recycler.scheduleLayoutAnimation()
        }
        intent.getStringExtra(EXTRA_GROUP)?.let { wanted ->
            for (i in 0 until group.childCount) {
                val c = group.getChildAt(i) as? Chip ?: continue
                if (c.tag == wanted) {
                    c.isChecked = true
                    groupFilter = wanted
                    group.post { (group.parent as? android.widget.HorizontalScrollView)?.smoothScrollTo(c.left - 40, 0) }
                }
            }
        }
    }

    private fun refresh() {
        val routine = Store.getRoutine(this).associateBy { it.id }
        val all = ExerciseCatalog.all + Store.getCustom(this)
        val q = ExerciseCatalog.normalize(query.trim())
        val filtered = all.filter {
            (groupFilter == null || it.group == groupFilter) &&
                (q.isEmpty() || ExerciseCatalog.normalize(it.name).contains(q) ||
                    ExerciseCatalog.normalize(it.group).contains(q))
        }
        val rows = mutableListOf<CatalogAdapter.Row>()
        for ((group, emoji) in ExerciseCatalog.groups) {
            val inGroup = filtered.filter { it.group == group }
            if (inGroup.isEmpty()) continue
            val chosen = inGroup.count { it.id in routine }
            val suffix = if (chosen > 0) "  ·  $chosen elegidos" else ""
            rows.add(CatalogAdapter.Row.Header("$emoji  $group$suffix"))
            inGroup.forEach { rows.add(CatalogAdapter.Row.Item(it)) }
        }
        adapter.submit(rows, routine)

        val n = routine.size
        btnDone.text = if (n == 0) "Listo" else "Listo  ·  $n en tu rutina"
        if (lastCount >= 0 && n != lastCount) Anim.pop(btnDone, 1.04f)
        lastCount = n
    }

    private fun onPick(ex: Exercise) {
        val existing = Store.getRoutine(this).firstOrNull { it.id == ex.id }
        Sheets.amount(
            this, ex.name,
            ExerciseCatalog.emojiFor(ex.group) + "  " + ex.group,
            existing?.amount ?: ex.defaultAmount,
            existing?.unit ?: ex.unit,
            when {
                existing != null && forDay in 1..7 -> existing.days + forDay
                existing != null -> existing.days
                forDay in 1..7 -> setOf(forDay)
                else -> Week.ALL
            },
            onSave = { n, u, days ->
                Store.upsert(this, RoutineItem(ex.id, ex.name, ex.group, n, u, days))
                adapter.highlight = ex.id
                refresh()
            },
            onRemove = if (existing != null) {
                {
                    Store.remove(this, ex.id)
                    adapter.highlight = ex.id
                    refresh()
                }
            } else {
                null
            }
        )
    }

    private fun createCustom() {
        Sheets.custom(this) { name, group ->
            val ex = Exercise("custom_" + System.currentTimeMillis(), name, group, Medida.REPS)
            Store.addCustom(this, ex)
            refresh()
            onPick(ex)
        }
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

    /** Id del ejercicio recién cambiado, para animar su pastilla. */
    var highlight: String? = null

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
        val sub: TextView = v.findViewById(R.id.txtSub)
        val state: TextView = v.findViewById(R.id.txtState)
    }

    override fun getItemViewType(position: Int): Int =
        if (rows[position] is Row.Header) 0 else 1

    override fun getItemCount(): Int = rows.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inf = LayoutInflater.from(parent.context)
        return if (viewType == 0) {
            HeaderVH(inf.inflate(R.layout.item_section, parent, false))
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
                val g = row.ex.guided
                h.sub.text = if (g != null) "Guiado · ${g.workSec} s / ${g.restSec} s por serie ⏱" else when (row.ex.unit) {
                    Medida.REPS -> if (row.ex.group == ExerciseCatalog.PELVIC_GROUP) "Guiado · 5 s / 5 s por serie ⏱" else "Repeticiones"
                    Medida.SEG -> "Por tiempo · segundos ⏱"
                    Medida.MIN -> "Por tiempo · minutos ⏱"
                }
                val r = routine[row.ex.id]
                if (r != null) {
                    h.state.text = "✓  ${r.amount} ${r.unit.corto}"
                    h.state.setBackgroundResource(R.drawable.bg_pill_done)
                    h.state.setTextColor(Themes.color(ctx, R.color.done))
                } else {
                    h.state.text = "Añadir"
                    h.state.setBackgroundResource(R.drawable.bg_pill_add)
                    h.state.setTextColor(Themes.color(ctx, R.color.accent))
                }
                h.state.scaleX = 1f
                h.state.scaleY = 1f
                if (highlight == row.ex.id) {
                    highlight = null
                    Anim.pop(h.state, 1.25f)
                }
                h.itemView.setOnClickListener { onClick(row.ex) }
            }
        }
    }
}
