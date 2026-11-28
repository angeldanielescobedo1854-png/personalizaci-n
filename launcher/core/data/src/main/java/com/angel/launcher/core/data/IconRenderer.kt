package com.angel.launcher.core.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable

/**
 * Convierte el icono de una app en un bitmap cuadrado SIN máscara del sistema:
 * la forma final (círculo, squircle, etc.) la aplica la interfaz al dibujarlo.
 */
internal object IconRenderer {
    private const val BACKING = 0xFF2A2D33L

    fun render(drawable: Drawable, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (drawable is AdaptiveIconDrawable) {
            // Cada capa mide 108dp y solo 72dp son visibles: se dibuja 1.5x centrada.
            val extra = (size * 0.25f).toInt()
            val bg = drawable.background
            if (bg == null) canvas.drawColor(BACKING.toInt())
            bg?.let {
                it.setBounds(-extra, -extra, size + extra, size + extra)
                it.draw(canvas)
            }
            drawable.foreground?.let {
                it.setBounds(-extra, -extra, size + extra, size + extra)
                it.draw(canvas)
            }
        } else {
            canvas.drawColor(BACKING.toInt())
            val inset = (size * 0.16f).toInt()
            drawable.setBounds(inset, inset, size - inset, size - inset)
            drawable.draw(canvas)
        }
        return bitmap
    }
}
