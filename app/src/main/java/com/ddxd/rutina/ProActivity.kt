package com.ddxd.rutina

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import android.widget.TextView

/** Pantalla de IronStreak Pro: sin ventanas emergentes, solo se abre cuando el usuario la busca. */
class ProActivity : BaseActivity() {

    companion object {
        /** Devuelve true si es Pro; si no, abre esta pantalla. */
        fun require(act: Activity): Boolean {
            if (Pro.isPro(act)) return true
            act.openWithSlide(Intent(act, ProActivity::class.java))
            return false
        }
    }

    private lateinit var btnBuy: MaterialButton
    private val tips = listOf(
        Triple(R.id.tip1, Billing.TIPS[0], "☕"),
        Triple(R.id.tip2, Billing.TIPS[1], "🥤"),
        Triple(R.id.tip3, Billing.TIPS[2], "🍕")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pro)

        findViewById<View>(R.id.btnClose).setOnClickListener { finishWithSlide() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishWithSlide()
        })

        btnBuy = findViewById(R.id.btnBuy)
        btnBuy.setOnClickListener {
            Anim.pop(it, 1.04f)
            if (!Pro.isPro(this) && !Billing.buy(this, Billing.PRO)) notAvailable()
        }
        findViewById<View>(R.id.btnRestore).setOnClickListener { Billing.restore(true) }

        for ((id, product, _) in tips) {
            findViewById<View>(id).setOnClickListener {
                Anim.pop(it)
                if (!Billing.buy(this, product)) notAvailable()
            }
        }

        val sw = findViewById<MaterialSwitch>(R.id.swDebug)
        if (BuildConfig.DEBUG) {
            sw.visibility = View.VISIBLE
            sw.isChecked = Pro.isDebugOn(this)
            sw.setOnCheckedChangeListener { _, on ->
                Pro.setDebug(this, on)
                render()
            }
        }

        if (savedInstanceState == null) {
            val content = findViewById<ViewGroup>(R.id.proContent)
            for (i in 0 until content.childCount) Anim.enter(content.getChildAt(i), i * 45L)
            Anim.float(findViewById(R.id.hero))
        }
    }

    override fun onResume() {
        super.onResume()
        Billing.onChange = { render() }
        render()
    }

    override fun onPause() {
        Billing.onChange = null
        super.onPause()
    }

    private fun notAvailable() {
        Toast.makeText(
            this,
            "Las compras estarán disponibles cuando instales IronStreak desde Google Play",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun render() {
        val pro = Pro.isPro(this)
        val price = Billing.price(Billing.PRO)
        btnBuy.text = when {
            pro -> "Ya eres Pro ✓  ¡Gracias!"
            price != null -> "Obtener Pro · $price"
            else -> "Obtener Pro · pago único"
        }
        btnBuy.isEnabled = !pro
        findViewById<TextView>(R.id.txtProSub).text = if (pro) {
            "Tienes todas las funciones desbloqueadas.\nGracias por apoyar IronStreak 💜"
        } else {
            "Un solo pago. Tuyo para siempre.\nSin anuncios, sin suscripciones."
        }
        val fallback = listOf("Pequeña", "Mediana", "Grande")
        tips.forEachIndexed { i, (id, product, emoji) ->
            findViewById<MaterialButton>(id).text = "$emoji  ${Billing.price(product) ?: fallback[i]}"
        }
    }
}
