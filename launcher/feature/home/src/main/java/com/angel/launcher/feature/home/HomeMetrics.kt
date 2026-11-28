package com.angel.launcher.feature.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import kotlin.math.max

/** Geometría (en píxeles) de la pantalla de inicio: cuadrícula, dock, indicadores y zonas de arrastre. */
@Immutable
class HomeMetrics(
    val width: Float,
    val height: Float,
    val cols: Int,
    val rows: Int,
    val gridLeft: Float,
    val gridTop: Float,
    val gridWidth: Float,
    val gridHeight: Float,
    val dockLeft: Float,
    val dockTop: Float,
    val dockWidth: Float,
    val dockHeight: Float,
    val dockSlots: Int,
    val indicatorTop: Float,
    val indicatorHeight: Float,
    val zoneTop: Float,
    val zoneHeight: Float,
    val density: Float,
) {
    val cellW: Float get() = gridWidth / cols
    val cellH: Float get() = gridHeight / rows
    val dockSlotW: Float get() = dockWidth / dockSlots

    fun cellOrigin(x: Int, y: Int): Offset = Offset(gridLeft + x * cellW, gridTop + y * cellH)
    fun dockOrigin(slot: Int): Offset = Offset(dockLeft + slot * dockSlotW, dockTop)

    companion object {
        fun compute(
            widthPx: Float,
            heightPx: Float,
            cols: Int,
            rows: Int,
            dockSlots: Int,
            topInsetPx: Float,
            bottomInsetPx: Float,
            density: Float,
        ): HomeMetrics {
            fun dp(v: Float) = v * density
            val hPad = dp(10f)
            val dockHeight = dp(88f)
            val indicatorHeight = dp(30f)
            val bottomPad = max(bottomInsetPx, dp(10f)) + dp(6f)
            val dockTop = heightPx - bottomPad - dockHeight
            val indicatorTop = dockTop - indicatorHeight
            val gridTop = topInsetPx + dp(14f)
            val gridHeight = max(indicatorTop - gridTop, dp(120f))
            return HomeMetrics(
                width = widthPx,
                height = heightPx,
                cols = cols,
                rows = rows,
                gridLeft = hPad,
                gridTop = gridTop,
                gridWidth = widthPx - 2 * hPad,
                gridHeight = gridHeight,
                dockLeft = hPad + dp(6f),
                dockTop = dockTop,
                dockWidth = widthPx - 2 * (hPad + dp(6f)),
                dockHeight = dockHeight,
                dockSlots = dockSlots,
                indicatorTop = indicatorTop,
                indicatorHeight = indicatorHeight,
                zoneTop = topInsetPx + dp(6f),
                zoneHeight = dp(64f),
                density = density,
            )
        }
    }
}
