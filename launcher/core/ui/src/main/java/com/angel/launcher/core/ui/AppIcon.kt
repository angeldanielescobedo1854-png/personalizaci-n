package com.angel.launcher.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.FolderItem

/** Icono de una app, recortado con la forma elegida. El tamaño lo decide quien lo llama. */
@Composable
fun AppIconImage(appKey: String, shape: Shape, modifier: Modifier = Modifier) {
    val source = LocalIconSource.current
    val bitmap by produceState(initialValue = source.cached(appKey), appKey) {
        if (value == null) value = source.load(appKey)
    }
    Box(modifier.clip(shape).background(Color.White.copy(alpha = 0.06f))) {
        val bmp = bitmap
        if (bmp != null) {
            val image = remember(bmp) { bmp.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Carpeta: baldosa translúcida con una vista previa 2x2 de sus apps. */
@Composable
fun FolderIcon(
    folder: FolderItem,
    apps: Map<String, AppInfo>,
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val tint = FolderPalette[folder.colorIndex.coerceIn(0, FolderPalette.lastIndex)]
    val previews = folder.appKeys.filter { apps.containsKey(it) }.take(4)
    val inner = RoundedCornerShape(percent = 28)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(tint.copy(alpha = 0.34f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .padding(size * 0.13f),
    ) {
        val gap = size * 0.05f
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in 0..1) {
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    for (col in 0..1) {
                        val key = previews.getOrNull(row * 2 + col)
                        Box(Modifier.weight(1f).aspectRatio(1f)) {
                            if (key != null) AppIconImage(key, inner, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun dpToPx(dp: Dp): Float = with(LocalDensity.current) { dp.toPx() }
