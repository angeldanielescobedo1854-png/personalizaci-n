package com.angel.launcher.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.FolderItem
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.ui.AppIconImage
import com.angel.launcher.core.ui.BottomPanel
import com.angel.launcher.core.ui.FolderPalette
import com.angel.launcher.core.ui.LocalMotion

interface FolderActions {
    fun launch(appKey: String, bounds: android.graphics.Rect?)
    fun rename(folderId: String, name: String)
    fun setColor(folderId: String, index: Int)
    fun removeApp(folderId: String, appKey: String)
    fun moveApp(folderId: String, appKey: String, delta: Int)
    fun appInfo(appKey: String, bounds: android.graphics.Rect?)
    fun delete(folderId: String)
    fun addApps(folderId: String)
    fun close()
}

/** Carpeta abierta: tarjeta centrada sobre un fondo atenuado. `folder == null` la oculta. */
@Composable
fun FolderOverlay(
    folder: FolderItem?,
    apps: Map<String, AppInfo>,
    settings: LauncherSettings,
    actions: FolderActions,
) {
    val motion = LocalMotion.current
    val last = remember { mutableStateOf<FolderItem?>(null) }
    if (folder != null) last.value = folder
    val shown = last.value
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = folder != null,
            enter = fadeIn(motion.fadeSpec()),
            exit = fadeOut(motion.fadeSpec()),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .pointerInput(Unit) { detectTapGestures { actions.close() } },
            )
        }
        AnimatedVisibility(
            visible = folder != null,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(motion.fadeSpec()) + scaleIn(motion.springSpec(), initialScale = 0.6f),
            exit = fadeOut(motion.fadeSpec()) + scaleOut(motion.springSpec(), targetScale = 0.6f),
        ) {
            if (shown != null) FolderCard(shown, apps, settings, actions)
        }
    }
}

@Composable
private fun FolderCard(
    folder: FolderItem,
    apps: Map<String, AppInfo>,
    settings: LauncherSettings,
    actions: FolderActions,
) {
    val shape = remember(settings.iconShape) { shapeFor(settings) }
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    val focus = LocalFocusManager.current
    val members = folder.appKeys.mapNotNull { apps[it] }
    Surface(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures { } },
        shape = RoundedCornerShape(34.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    ) {
        Column(Modifier.padding(20.dp)) {
            BasicTextField(
                value = name,
                onValueChange = {
                    name = it.take(24)
                    actions.rename(folder.id, name)
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            if (members.isEmpty()) {
                Text(
                    "Carpeta vacía",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    textAlign = TextAlign.Center,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.heightIn(max = 340.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    gridItems(members, key = { it.key }) { app ->
                        FolderAppCell(
                            app = app,
                            index = members.indexOf(app),
                            count = members.size,
                            folderId = folder.id,
                            shape = shape,
                            actions = actions,
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FolderPalette.forEachIndexed { index, color ->
                    val selected = index == folder.colorIndex
                    Box(
                        Modifier
                            .padding(end = 8.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                            .clickable { actions.setColor(folder.id, index) },
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { actions.addApps(folder.id) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Add, contentDescription = "Añadir apps") }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { actions.delete(folder.id) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Delete, contentDescription = "Eliminar carpeta", tint = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderAppCell(
    app: AppInfo,
    index: Int,
    count: Int,
    folderId: String,
    shape: Shape,
    actions: FolderActions,
) {
    var menu by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf<android.graphics.Rect?>(null) }
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    bounds = android.graphics.Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                }
                .combinedClickable(
                    onClick = { actions.launch(app.key, bounds) },
                    onLongClick = { menu = true },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconImage(app.key, shape, Modifier.size(54.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                app.label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Sacar de la carpeta") },
                onClick = { menu = false; actions.removeApp(folderId, app.key) },
            )
            if (index > 0) {
                DropdownMenuItem(
                    text = { Text("Mover antes") },
                    onClick = { menu = false; actions.moveApp(folderId, app.key, -1) },
                )
            }
            if (index < count - 1) {
                DropdownMenuItem(
                    text = { Text("Mover después") },
                    onClick = { menu = false; actions.moveApp(folderId, app.key, 1) },
                )
            }
            DropdownMenuItem(
                text = { Text("Información de la app") },
                onClick = { menu = false; actions.appInfo(app.key, bounds) },
            )
        }
    }
}

/** Selector de apps para añadir a una carpeta. */
@Composable
fun FolderAppPicker(
    visible: Boolean,
    apps: List<AppInfo>,
    alreadyIn: Set<String>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(visible) { mutableStateOf(setOf<String>()) }
    val candidates = remember(apps, alreadyIn) { apps.filter { it.key !in alreadyIn } }
    BottomPanel(visible = visible, onDismiss = onDismiss, heightFraction = 0.75f) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Añadir a la carpeta", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Button(
                onClick = { onConfirm(selected.toList()) },
                enabled = selected.isNotEmpty(),
            ) { Text(if (selected.isEmpty()) "Añadir" else "Añadir (${selected.size})") }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(candidates, key = { it.key }) { app ->
                val checked = app.key in selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { selected = if (checked) selected - app.key else selected + app.key }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconImage(app.key, RoundedCornerShape(14.dp), Modifier.size(42.dp))
                    Text(
                        app.label,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 14.dp).weight(1f),
                    )
                    Checkbox(checked = checked, onCheckedChange = null)
                }
            }
        }
    }
}
