package com.angel.launcher.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.AppItem
import com.angel.launcher.core.model.FolderItem
import com.angel.launcher.core.model.HomeItem
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.model.WidgetItem
import com.angel.launcher.core.ui.AppIconImage
import com.angel.launcher.core.ui.FolderIcon
import com.angel.launcher.core.ui.toShape
import com.angel.launcher.core.ui.wallpaperLabelStyle
import com.angel.launcher.feature.widgets.WidgetHostController
import com.angel.launcher.feature.widgets.WidgetView

/** Dibuja un elemento de inicio (app, carpeta o widget) ocupando el espacio que le den. */
@Composable
internal fun HomeItemContent(
    item: HomeItem,
    apps: Map<String, AppInfo>,
    settings: LauncherSettings,
    showLabel: Boolean,
    widgetHost: WidgetHostController,
    modifier: Modifier = Modifier,
    ghost: Boolean = false,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val shape = remember(settings.iconShape) { settings.iconShape.toShape() }
        val labelVisible = showLabel && settings.showLabels
        val iconSize = minOf(
            56.dp * settings.iconScale,
            maxWidth * 0.84f,
            maxHeight * (if (labelVisible) 0.6f else 0.82f),
        )
        when (item) {
            is AppItem -> {
                val app = apps[item.appKey]
                if (app != null) {
                    IconWithLabel(app.label, labelVisible, maxWidth) {
                        AppIconImage(app.key, shape, Modifier.size(iconSize))
                    }
                }
            }
            is FolderItem -> IconWithLabel(item.name, labelVisible, maxWidth) {
                FolderIcon(item, apps, iconSize, shape)
            }
            is WidgetItem -> {
                if (ghost) {
                    val outline = RoundedCornerShape(24.dp)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(outline)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, outline),
                    )
                } else {
                    WidgetView(widgetHost, item, Modifier.fillMaxSize().padding(4.dp))
                }
            }
        }
    }
}

@Composable
private fun IconWithLabel(
    label: String,
    showLabel: Boolean,
    maxLabelWidth: Dp,
    icon: @Composable () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        icon()
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = wallpaperLabelStyle(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = maxLabelWidth).padding(horizontal = 2.dp),
            )
        }
    }
}

internal fun shapeFor(settings: LauncherSettings): Shape = settings.iconShape.toShape()
