package com.angel.launcher.feature.widgets

import android.appwidget.AppWidgetHostView
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.angel.launcher.core.model.WidgetItem

/** Muestra un widget real de Android dentro de Compose. */
@Composable
fun WidgetView(controller: WidgetHostController, item: WidgetItem, modifier: Modifier = Modifier) {
    val available = remember(item.appWidgetId) { controller.infoFor(item.appWidgetId) != null }
    if (!available) {
        Box(
            modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("Widget no disponible", style = MaterialTheme.typography.labelMedium)
        }
        return
    }
    BoxWithConstraints(modifier) {
        val widthDp = maxWidth.value.toInt()
        val heightDp = maxHeight.value.toInt()
        AndroidView(
            factory = { ctx -> controller.createView(ctx, item.appWidgetId) ?: View(ctx) },
            update = { view ->
                (view as? AppWidgetHostView)?.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
