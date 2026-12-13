package com.ddxd.rutina

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.animation.OvershootInterpolator

/** Pequeñas utilidades de animación usadas en toda la app. */
object Anim {

    /** Rebote corto (para números, botones, pastillas). */
    fun pop(v: View, scale: Float = 1.15f) {
        v.animate().cancel()
        v.animate().scaleX(scale).scaleY(scale).setDuration(110).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(OvershootInterpolator(2.5f)).start()
        }.start()
    }

    /** Aparece desde abajo con desvanecido. */
    fun enter(v: View, delay: Long = 0L) {
        v.alpha = 0f
        v.translationY = 40f * v.resources.displayMetrics.density
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(450)
            .setInterpolator(android.view.animation.DecelerateInterpolator(2f)).start()
    }

    /** Flota suavemente arriba y abajo (para el estado vacío). */
    fun float(v: View) {
        val d = v.resources.displayMetrics.density
        ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, 0f, -10f * d, 0f).apply {
            duration = 2200
            repeatCount = ObjectAnimator.INFINITE
            start()
        }
    }

    /** Onda que se expande y desvanece en bucle. */
    fun pulse(v: View, delay: Long) {
        ObjectAnimator.ofPropertyValuesHolder(
            v,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 2.3f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 2.3f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.45f, 0f)
        ).apply {
            duration = 1800
            startDelay = delay
            repeatCount = ObjectAnimator.INFINITE
            start()
        }
    }

    /** Campana que tiembla. */
    fun ring(v: View) {
        ObjectAnimator.ofFloat(v, View.ROTATION, 0f, -16f, 16f, -12f, 12f, -6f, 6f, 0f, 0f, 0f).apply {
            duration = 1400
            repeatCount = ObjectAnimator.INFINITE
            start()
        }
    }
}

@Suppress("DEPRECATION")
fun Activity.openWithSlide(intent: Intent) {
    startActivity(intent)
    overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
}

@Suppress("DEPRECATION")
fun Activity.finishWithSlide() {
    finish()
    overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
}
