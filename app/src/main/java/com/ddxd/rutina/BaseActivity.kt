package com.ddxd.rutina

import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Base de todas las pantallas:
 *  - aplica el color de acento elegido (tema);
 *  - dibuja de borde a borde (obligatorio en Android 15+) dejando espacio a las barras del sistema.
 */
abstract class BaseActivity : AppCompatActivity() {

    /** true en pantallas con fondo oscuro fijo (alarma). */
    protected open val darkBars = false
    private var appliedAccent = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        appliedAccent = Themes.current(this).key
        theme.applyStyle(Themes.current(this).style, true)
        if (darkBars) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
            )
        } else {
            enableEdgeToEdge()
        }
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        // si se cambió el tema en otra pantalla, se redibuja
        if (Themes.current(this).key != appliedAccent) recreate()
    }

    override fun setContentView(layoutResID: Int) {
        super.setContentView(layoutResID)
        applyInsets()
    }

    private fun applyInsets() {
        val root = (findViewById<ViewGroup>(android.R.id.content)).getChildAt(0) ?: return
        val l = root.paddingLeft
        val t = root.paddingTop
        val r = root.paddingRight
        val b = root.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + maxOf(bars.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.requestApplyInsets(root)
    }
}
