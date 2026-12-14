package com.ddxd.rutina

import android.content.Context
import androidx.core.content.ContextCompat
import com.google.android.material.color.MaterialColors

/** Temas de color (acento). Índigo es gratis; el resto, con Pro. */
data class AccentTheme(val key: String, val name: String, val style: Int, val swatch: Int, val free: Boolean)

object Themes {
    val all = listOf(
        AccentTheme("indigo", "Índigo", R.style.Accent_Indigo, R.color.th_indigo, true),
        AccentTheme("coral", "Coral", R.style.Accent_Coral, R.color.th_coral, false),
        AccentTheme("mint", "Menta", R.style.Accent_Mint, R.color.th_mint, false),
        AccentTheme("rose", "Rosa", R.style.Accent_Rose, R.color.th_rose, false),
        AccentTheme("amber", "Ámbar", R.style.Accent_Amber, R.color.th_amber, false),
        AccentTheme("blue", "Azul", R.style.Accent_Blue, R.color.th_blue, false),
        AccentTheme("graphite", "Grafito", R.style.Accent_Graphite, R.color.th_graphite, false)
    )

    fun current(ctx: Context): AccentTheme {
        val t = all.firstOrNull { it.key == Store.accent(ctx) } ?: all[0]
        return if (t.free || Pro.isPro(ctx)) t else all[0]
    }

    /** Como ContextCompat.getColor, pero el acento sale del tema elegido. */
    fun color(ctx: Context, res: Int): Int = when (res) {
        R.color.accent -> MaterialColors.getColor(ctx, androidx.appcompat.R.attr.colorPrimary, ContextCompat.getColor(ctx, res))
        R.color.accent_soft -> MaterialColors.getColor(
            ctx, com.google.android.material.R.attr.colorPrimaryContainer, ContextCompat.getColor(ctx, res)
        )
        else -> ContextCompat.getColor(ctx, res)
    }
}
