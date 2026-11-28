package com.angel.launcher.core.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import com.angel.launcher.core.model.AnimationSpeed

/** Especificaciones de animación centralizadas: respetan el ajuste "velocidad de animaciones". */
@Immutable
class Motion(val enabled: Boolean, val speed: Float) {

    fun <T> springSpec(): FiniteAnimationSpec<T> =
        if (enabled) spring(dampingRatio = 0.8f, stiffness = 420f * speed) else snap()

    fun <T> fadeSpec(durationMs: Int = 220): FiniteAnimationSpec<T> =
        if (enabled) tween((durationMs / speed).toInt(), easing = FastOutSlowInEasing) else snap()

    companion object {
        val Default = Motion(enabled = true, speed = 1f)

        fun from(speed: AnimationSpeed): Motion = when (speed) {
            AnimationSpeed.Smooth -> Motion(true, 1f)
            AnimationSpeed.Fast -> Motion(true, 1.8f)
            AnimationSpeed.Off -> Motion(false, 1f)
        }
    }
}
