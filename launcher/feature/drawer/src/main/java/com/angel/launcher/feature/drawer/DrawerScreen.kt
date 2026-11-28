package com.angel.launcher.feature.drawer

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.ui.AppIconImage
import com.angel.launcher.core.ui.LocalMotion
import com.angel.launcher.core.ui.toShape
import java.text.Normalizer
import java.util.Locale

private val AccentMarks = Regex("\\p{InCombiningDiacriticalMarks}+")

private fun normalize(text: String): String =
    AccentMarks.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase(Locale.getDefault())

/** Puntaje de coincidencia: menor es mejor; null = no coincide. */
private fun matchRank(label: String, query: String): Int? {
    val name = normalize(label)
    return when {
        name.startsWith(query) -> 0
        name.split(' ', '-', '.').any { it.startsWith(query) } -> 1
        name.contains(query) -> 2
        else -> null
    }
}

/**
 * Cajón de aplicaciones: todas las apps ordenadas A-Z con buscador. Se cierra con atrás o
 * arrastrando hacia abajo cuando la lista está arriba del todo.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    visible: Boolean,
    apps: List<AppInfo>,
    settings: LauncherSettings,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onAddToHome: (AppInfo) -> Unit,
    onInfo: (AppInfo, Rect?) -> Unit,
    onUninstall: (AppInfo) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotion.current
    var query by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    LaunchedEffect(visible) {
        if (!visible) {
            query = ""
            focus.clearFocus()
        }
    }
    val shape = remember(settings.iconShape) { settings.iconShape.toShape() }

    val normalizedQuery = remember(query) { normalize(query.trim()) }
    val results = remember(apps, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            apps
        } else {
            apps.mapNotNull { app -> matchRank(app.label, normalizedQuery)?.let { it to app } }
                .sortedBy { it.first }
                .map { it.second }
        }
    }
    val grouped = remember(results, normalizedQuery) {
        if (normalizedQuery.isNotEmpty()) {
            emptyList<Pair<String, List<AppInfo>>>()
        } else {
            results.groupBy { app ->
                val first = normalize(app.label).firstOrNull()
                if (first != null && first.isLetter()) first.uppercaseChar().toString() else "#"
            }.toSortedMap { a, b ->
                when {
                    a == "#" -> 1
                    b == "#" -> -1
                    else -> a.compareTo(b)
                }
            }.toList()
        }
    }

    // Arrastrar hacia abajo estando arriba del todo cierra el cajón.
    val closeConnection = remember(onClose) {
        object : NestedScrollConnection {
            private var pulled = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f) {
                    pulled += available.y
                    if (pulled > 260f) {
                        pulled = 0f
                        onClose()
                    }
                } else {
                    pulled = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxSize(),
        enter = fadeIn(motion.fadeSpec()) + slideInVertically(motion.springSpec()) { it / 5 },
        exit = fadeOut(motion.fadeSpec()) + slideOutVertically(motion.springSpec()) { it / 5 },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = settings.drawerOpacity)),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding(),
            ) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    onSubmit = {
                        results.firstOrNull()?.let { onLaunch(it, null) }
                    },
                )
                if (results.isEmpty()) {
                    Text(
                        "Sin resultados",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(settings.drawerColumns),
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(closeConnection),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (normalizedQuery.isNotEmpty()) {
                        items(results, key = { it.key }) { app ->
                            DrawerApp(app, settings, shape, onLaunch, onAddToHome, onInfo, onUninstall)
                        }
                    } else {
                        grouped.forEach { (letter, list) ->
                            item(key = "h_$letter", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    letter,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 12.dp, top = 12.dp),
                                )
                            }
                            items(list, key = { it.key }) { app ->
                                DrawerApp(app, settings, shape, onLaunch, onAddToHome, onInfo, onUninstall)
                            }
                        }
                    }
                    item(key = "end", span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(Modifier.navigationBarsPadding().height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onSubmit: () -> Unit) {
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (query.isEmpty()) {
                Text(
                    "Buscar apps",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    onSubmit()
                    focus.clearFocus()
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(requester),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Borrar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .combinedClickableNoRipple { onQueryChange("") },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableNoRipple(onClick: () -> Unit): Modifier =
    this.combinedClickable(onClick = onClick)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerApp(
    app: AppInfo,
    settings: LauncherSettings,
    shape: androidx.compose.ui.graphics.Shape,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onAddToHome: (AppInfo) -> Unit,
    onInfo: (AppInfo, Rect?) -> Unit,
    onUninstall: (AppInfo) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    bounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                }
                .combinedClickable(
                    onClick = { onLaunch(app, bounds) },
                    onLongClick = { menu = true },
                )
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconImage(app.key, shape, Modifier.size(54.dp * settings.iconScale))
            if (settings.showLabels) {
                Spacer(Modifier.height(6.dp))
                Text(
                    app.label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 90.dp).padding(horizontal = 2.dp),
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Añadir a inicio") },
                onClick = { menu = false; onAddToHome(app) },
            )
            DropdownMenuItem(
                text = { Text("Información de la app") },
                onClick = { menu = false; onInfo(app, bounds) },
            )
            DropdownMenuItem(
                text = { Text("Desinstalar") },
                onClick = { menu = false; onUninstall(app) },
            )
        }
    }
}
