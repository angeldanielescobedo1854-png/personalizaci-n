package com.angel.launcher.feature.home

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import com.angel.launcher.core.model.HomeItem
import com.angel.launcher.core.model.WidgetItem
import kotlin.math.abs

internal class HomeHit(
    val item: HomeItem,
    val origin: Offset,
    val size: Size,
    val inDock: Boolean,
)

internal interface GestureHost {
    val enabled: Boolean
    val swipeThresholdPx: Float
    fun hitTest(position: Offset): HomeHit?
    fun onTap(hit: HomeHit)
    fun onDragStart(hit: HomeHit, pointer: Offset)
    fun onDragMove(pointer: Offset)
    fun onDragEnd(cancelled: Boolean)
    fun onEmptyLongPress()
    fun onSwipeUp()
    fun haptic()
}

private enum class Phase { Tap, Moved, Cancelled }

/**
 * Un único detector de gestos para toda la pantalla de inicio (observa en la fase Initial sin
 * consumir hasta que empieza un arrastre): toque, pulsación larga para arrastrar, deslizar hacia
 * arriba para abrir el cajón y deslizar de lado (lo atiende el paginador).
 */
internal suspend fun AwaitPointerEventScope.detectHomeGesture(host: GestureHost) {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!host.enabled) return
    val hit = host.hitTest(down.position)
    val slop = viewConfiguration.touchSlop
    var lastPosition = down.position

    val phase: Phase? = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var outcome: Phase? = null
        while (outcome == null) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            outcome = when {
                change == null -> Phase.Cancelled
                change.changedToUpIgnoreConsumed() -> Phase.Tap
                (change.position - down.position).getDistance() > slop -> {
                    lastPosition = change.position
                    Phase.Moved
                }
                else -> null
            }
        }
        outcome ?: Phase.Cancelled
    }

    when (phase) {
        Phase.Tap -> {
            if (hit != null) host.onTap(hit)
            return
        }
        Phase.Cancelled -> return
        Phase.Moved -> {
            if (hit?.item is WidgetItem) return
            val dx = lastPosition.x - down.position.x
            val dy = lastPosition.y - down.position.y
            if (dy < 0f && abs(dy) > abs(dx)) {
                var fired = false
                if (-dy > host.swipeThresholdPx) {
                    host.onSwipeUp()
                    fired = true
                }
                while (!fired) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (down.position.y - change.position.y > host.swipeThresholdPx) {
                        host.onSwipeUp()
                        fired = true
                    }
                }
            }
            return
        }
        null -> Unit // pulsación larga
    }

    host.haptic()
    if (hit == null) {
        host.onEmptyLongPress()
        return
    }
    host.onDragStart(hit, down.position)
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed) break
            host.onDragMove(change.position)
        }
        host.onDragEnd(cancelled = false)
    } finally {
        host.onDragEnd(cancelled = true)
    }
}
