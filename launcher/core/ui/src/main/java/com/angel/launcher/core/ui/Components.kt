package com.angel.launcher.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance

/** Fondo "cristal": relleno translúcido + borde fino, con el tinte que contrasta con el fondo actual. */
@Composable
fun Modifier.glass(shape: Shape, fill: Float = 0.14f, stroke: Float = 0.2f): Modifier {
    val tint = LocalContentOnWallpaper.current
    return this
        .clip(shape)
        .background(tint.copy(alpha = fill))
        .border(1.dp, tint.copy(alpha = stroke), shape)
}

/** Estilo de las etiquetas que se dibujan directamente sobre el fondo. */
@Composable
fun wallpaperLabelStyle(): TextStyle {
    val color = LocalContentOnWallpaper.current
    val light = color.luminance() > 0.5f
    return MaterialTheme.typography.labelSmall.copy(
        color = color,
        shadow = if (light) Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f), 6f) else null,
    )
}

/**
 * Panel inferior con fondo atenuado. Se usa para ajustes, widgets, menú de inicio, etc.
 * [heightFraction] null = altura según el contenido.
 */
@Composable
fun BottomPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    heightFraction: Float? = null,
    scrimAlpha: Float = 0.4f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalMotion.current
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(motion.fadeSpec()),
            exit = fadeOut(motion.fadeSpec()),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(motion.springSpec()) { it } + fadeIn(motion.fadeSpec()),
            exit = slideOutVertically(motion.springSpec()) { it } + fadeOut(motion.fadeSpec()),
        ) {
            val sizeModifier = if (heightFraction != null) Modifier.fillMaxHeight(heightFraction) else Modifier
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(sizeModifier)
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                tonalElevation = 0.dp,
            ) {
                Column(Modifier.navigationBarsPadding()) {
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 10.dp, bottom = 6.dp)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline),
                    )
                    content()
                }
            }
        }
    }
}

@Composable
fun SingleLineLabel(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.labelMedium) {
    androidx.compose.material3.Text(
        text = text,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
