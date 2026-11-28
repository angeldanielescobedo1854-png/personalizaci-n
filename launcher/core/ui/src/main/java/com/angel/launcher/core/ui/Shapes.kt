package com.angel.launcher.core.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import com.angel.launcher.core.model.IconShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Superelipse (esquinas continuas, estilo "squircle"). */
val SquircleShape: Shape = GenericShape { size, _ ->
    val n = 4.5
    val steps = 72
    val a = size.width / 2f
    val b = size.height / 2f
    for (i in 0..steps) {
        val t = 2.0 * PI * i / steps
        val c = cos(t)
        val s = sin(t)
        val x = a + a * (sign(c) * abs(c).pow(2.0 / n)).toFloat()
        val y = b + b * (sign(s) * abs(s).pow(2.0 / n)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

fun IconShape.toShape(): Shape = when (this) {
    IconShape.Circle -> CircleShape
    IconShape.Squircle -> SquircleShape
    IconShape.RoundedSquare -> RoundedCornerShape(percent = 28)
    IconShape.Square -> RoundedCornerShape(percent = 10)
    IconShape.Teardrop -> RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomEndPercent = 12,
        bottomStartPercent = 50,
    )
}
