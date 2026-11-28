package com.angel.launcher.feature.widgets

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.angel.launcher.core.ui.BottomPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

private class WidgetEntry(
    val info: AppWidgetProviderInfo,
    val appLabel: String,
    val label: String,
    val preview: Bitmap?,
)

private fun Drawable.toPreviewBitmap(maxSide: Int = 420): Bitmap? = runCatching {
    val w0 = if (intrinsicWidth > 0) intrinsicWidth else maxSide
    val h0 = if (intrinsicHeight > 0) intrinsicHeight else maxSide
    val scale = min(1f, maxSide.toFloat() / max(w0, h0))
    toBitmap(max(1, (w0 * scale).toInt()), max(1, (h0 * scale).toInt()))
}.getOrNull()

private fun loadEntries(context: Context, controller: WidgetHostController, appLabelOf: (String) -> String?): List<WidgetEntry> {
    val pm = context.packageManager
    return controller.providers().map { info ->
        val preview = runCatching { info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0) }
            .getOrNull()?.toPreviewBitmap()
        val label = runCatching { info.loadLabel(pm) }.getOrNull() ?: info.provider.shortClassName
        WidgetEntry(
            info = info,
            appLabel = appLabelOf(info.provider.packageName) ?: info.provider.packageName,
            label = label,
            preview = preview,
        )
    }
}

/** Lista de widgets instalados agrupados por app. Al elegir uno se llama a [onPick]. */
@Composable
fun WidgetPickerPanel(
    visible: Boolean,
    controller: WidgetHostController,
    appLabelOf: (String) -> String?,
    spanFor: (AppWidgetProviderInfo) -> Pair<Int, Int>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val entries by produceState(initialValue = emptyList<WidgetEntry>(), visible) {
        if (visible && value.isEmpty()) {
            value = withContext(Dispatchers.Default) { loadEntries(context, controller, appLabelOf) }
        }
    }
    BottomPanel(visible = visible, onDismiss = onDismiss, heightFraction = 0.72f) {
        Text(
            "Widgets",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        if (entries.isEmpty()) {
            Text(
                "Cargando widgets…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        } else {
            val groups = remember(entries) { entries.groupBy { it.appLabel }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                groups.forEach { (app, list) ->
                    item(key = "h_$app") {
                        Text(
                            app,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                        )
                    }
                    items(list, key = { it.info.provider.flattenToString() }) { entry ->
                        val (sx, sy) = spanFor(entry.info)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onPick(entry.info) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .width(96.dp)
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bmp = entry.preview
                                if (bmp != null) {
                                    val image = remember(bmp) { bmp.asImageBitmap() }
                                    Image(
                                        bitmap = image,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.padding(4.dp),
                                    )
                                }
                            }
                            Column(Modifier.padding(start = 14.dp)) {
                                Text(
                                    entry.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "$sx × $sy",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
