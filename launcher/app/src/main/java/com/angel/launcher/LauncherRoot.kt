package com.angel.launcher

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.angel.launcher.core.model.AppIconSource
import com.angel.launcher.core.model.BackgroundMode
import com.angel.launcher.core.model.DropTarget
import com.angel.launcher.core.model.FolderItem
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.model.LayoutEngine
import com.angel.launcher.core.ui.GradientPalette
import com.angel.launcher.core.ui.LauncherTheme
import com.angel.launcher.core.ui.LocalContentOnWallpaper
import com.angel.launcher.core.ui.LocalIconSource
import com.angel.launcher.core.ui.LocalMotion
import com.angel.launcher.core.ui.BottomPanel
import com.angel.launcher.core.ui.SolidPalette
import com.angel.launcher.feature.drawer.DrawerScreen
import com.angel.launcher.feature.home.FolderActions
import com.angel.launcher.feature.home.FolderAppPicker
import com.angel.launcher.feature.home.FolderOverlay
import com.angel.launcher.feature.home.HomeCallbacks
import com.angel.launcher.feature.home.HomeScreen
import com.angel.launcher.feature.home.HomeViewModel
import com.angel.launcher.feature.home.Overlay
import com.angel.launcher.feature.settings.SettingsActions
import com.angel.launcher.feature.settings.SettingsPanel
import com.angel.launcher.feature.widgets.WidgetHostController
import com.angel.launcher.feature.widgets.WidgetPickerPanel
import kotlinx.coroutines.launch

/** Lo que necesita del sistema/actividad y no pertenece a la interfaz. */
interface PlatformActions {
    val isDefaultHome: State<Boolean>
    fun startWidgetAdd(info: AppWidgetProviderInfo, spanX: Int, spanY: Int)
    fun openSystemWallpaper()
    fun requestDefaultHome()
}

@Composable
fun LauncherRoot(
    vm: HomeViewModel,
    widgetHost: WidgetHostController,
    iconSource: AppIconSource,
    platform: PlatformActions,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()

    val lightBackground = when (settings.backgroundMode) {
        BackgroundMode.Solid -> SolidPalette[settings.solidColorIndex.coerceIn(0, SolidPalette.lastIndex)].luminance() > 0.5f
        BackgroundMode.Gradient -> {
            val (a, b) = GradientPalette[settings.gradientIndex.coerceIn(0, GradientPalette.lastIndex)]
            (a.luminance() + b.luminance()) / 2f > 0.5f
        }
        else -> false
    }
    val contentColor = if (lightBackground) Color(0xFF14171B) else Color.White

    LauncherTheme(settings) {
        CompositionLocalProvider(
            LocalIconSource provides iconSource,
            LocalContentOnWallpaper provides contentColor,
        ) {
            LauncherContent(vm, widgetHost, platform, settings, lightBackground)
        }
    }
}

@Composable
private fun LauncherContent(
    vm: HomeViewModel,
    widgetHost: WidgetHostController,
    platform: PlatformActions,
    settings: LauncherSettings,
    lightBackground: Boolean,
) {
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val appMap by vm.appMap.collectAsStateWithLifecycle()
    val appList by vm.appList.collectAsStateWithLifecycle()
    val overlay by vm.overlay.collectAsStateWithLifecycle()
    val isDefaultHome by platform.isDefaultHome

    val pagerState = rememberPagerState(pageCount = { layout?.pages?.size ?: 1 })
    val cellSize = remember { floatArrayOf(0f, 0f) }
    var confirmRemovePage by remember { mutableStateOf(false) }

    val backgroundImage by produceState<Bitmap?>(null, settings.backgroundMode, settings.backgroundImageStamp) {
        value = if (settings.backgroundMode == BackgroundMode.Image) vm.loadBackgroundImage() else null
    }

    // Iconos de la barra de estado/navegación legibles sobre el fondo actual.
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = lightBackground
            controller.isAppearanceLightNavigationBars = lightBackground
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { vm.setCurrentPage(it) }
    }
    LaunchedEffect(vm) {
        vm.homePressed.collect { pagerState.animateScrollToPage(0) }
    }
    BackHandler {
        if (!vm.back()) scope.launch { pagerState.animateScrollToPage(0) }
    }

    val homeCallbacks = remember(vm) {
        object : HomeCallbacks {
            override fun onLaunch(appKey: String, bounds: Rect?) = vm.launch(appKey, bounds)
            override fun onOpenFolder(folderId: String) = vm.open(Overlay.Folder(folderId))
            override fun onOpenDrawer() = vm.open(Overlay.Drawer)
            override fun onOpenHomeMenu() = vm.open(Overlay.HomeMenu)
            override fun onDrop(itemId: String, target: DropTarget) = vm.drop(itemId, target)
            override fun onRemove(itemId: String) = vm.removeItem(itemId)
            override fun onAppInfo(appKey: String, bounds: Rect?) = vm.openAppInfo(appKey, bounds)
            override fun onUninstall(appKey: String) = vm.uninstall(appKey)
            override fun onAddPage() = vm.addPage()
            override fun onGridMetrics(cellWidthPx: Float, cellHeightPx: Float) {
                cellSize[0] = cellWidthPx
                cellSize[1] = cellHeightPx
            }
        }
    }

    val folderActions = remember(vm) {
        object : FolderActions {
            override fun launch(appKey: String, bounds: Rect?) {
                vm.launch(appKey, bounds)
                vm.closeOverlay()
            }

            override fun rename(folderId: String, name: String) = vm.renameFolder(folderId, name)
            override fun setColor(folderId: String, index: Int) = vm.setFolderColor(folderId, index)
            override fun removeApp(folderId: String, appKey: String) = vm.removeAppFromFolder(folderId, appKey)
            override fun moveApp(folderId: String, appKey: String, delta: Int) = vm.moveAppInFolder(folderId, appKey, delta)
            override fun appInfo(appKey: String, bounds: Rect?) = vm.openAppInfo(appKey, bounds)
            override fun delete(folderId: String) {
                vm.closeOverlay()
                vm.deleteFolder(folderId)
            }

            override fun addApps(folderId: String) = vm.open(Overlay.FolderPicker(folderId))
            override fun close() = vm.closeOverlay()
        }
    }

    val settingsActions = remember(vm, platform) {
        object : SettingsActions {
            override fun update(transform: (LauncherSettings) -> LauncherSettings) = vm.updateSettings(transform)
            override fun pickImage(uri: Uri) = vm.setBackgroundImage(uri)
            override fun openSystemWallpaper() = platform.openSystemWallpaper()
            override fun requestDefaultHome() = platform.requestDefaultHome()
            override fun resetLayout() = vm.resetLayout()
            override fun close() = vm.closeOverlay()
        }
    }

    val activeFolderId = when (val o = overlay) {
        is Overlay.Folder -> o.id
        is Overlay.FolderPicker -> o.folderId
        else -> null
    }
    val openFolder = activeFolderId?.let { id -> layout?.let { LayoutEngine.find(it, id)?.item as? FolderItem } }
    if (activeFolderId != null && openFolder == null) {
        LaunchedEffect(activeFolderId) { vm.closeOverlay() }
    }

    Box(Modifier.fillMaxSize()) {
        BackgroundLayer(settings, backgroundImage)

        val currentLayout = layout
        if (currentLayout != null) {
            val drawerOpen = overlay is Overlay.Drawer
            val homeScale by animateFloatAsState(if (drawerOpen) 0.94f else 1f, motion.springSpec(), label = "homeScale")
            val homeAlpha by animateFloatAsState(if (drawerOpen) 0f else 1f, motion.fadeSpec(), label = "homeAlpha")
            HomeScreen(
                layout = currentLayout,
                settings = settings,
                apps = appMap,
                pagerState = pagerState,
                widgetHost = widgetHost,
                inputEnabled = overlay is Overlay.None,
                callbacks = homeCallbacks,
                modifier = Modifier.graphicsLayer {
                    scaleX = homeScale
                    scaleY = homeScale
                    alpha = homeAlpha
                },
            )
        }

        HomePrompt(
            visible = layout != null && overlay is Overlay.None && !isDefaultHome && !settings.homePromptDismissed,
            onActivate = platform::requestDefaultHome,
            onDismiss = { vm.updateSettings { it.copy(homePromptDismissed = true) } },
        )

        DrawerScreen(
            visible = overlay is Overlay.Drawer,
            apps = appList,
            settings = settings,
            onLaunch = { app, bounds ->
                vm.launch(app.key, bounds)
                vm.closeOverlay()
            },
            onAddToHome = { app ->
                vm.addAppToHome(app.key)
                vm.closeOverlay()
            },
            onInfo = { app, bounds -> vm.openAppInfo(app.key, bounds) },
            onUninstall = { app -> vm.uninstall(app.key) },
            onClose = vm::closeOverlay,
        )

        FolderOverlay(
            folder = openFolder,
            apps = appMap,
            settings = settings,
            actions = folderActions,
        )

        FolderAppPicker(
            visible = overlay is Overlay.FolderPicker,
            apps = appList,
            alreadyIn = openFolder?.appKeys?.toSet() ?: emptySet(),
            onConfirm = { keys ->
                activeFolderId?.let { id ->
                    vm.addAppsToFolder(id, keys)
                    vm.open(Overlay.Folder(id))
                }
            },
            onDismiss = { activeFolderId?.let { vm.open(Overlay.Folder(it)) } },
        )

        SettingsPanel(
            visible = overlay is Overlay.Settings,
            settings = settings,
            isDefaultHome = isDefaultHome,
            actions = settingsActions,
        )

        WidgetPickerPanel(
            visible = overlay is Overlay.Widgets,
            controller = widgetHost,
            appLabelOf = { pkg -> appList.firstOrNull { it.packageName == pkg }?.label },
            spanFor = { info -> widgetHost.spanFor(info, cellSize[0], cellSize[1], settings.columns, settings.rows) },
            onPick = { info ->
                val (sx, sy) = widgetHost.spanFor(info, cellSize[0], cellSize[1], settings.columns, settings.rows)
                vm.closeOverlay()
                platform.startWidgetAdd(info, sx, sy)
            },
            onDismiss = vm::closeOverlay,
        )

        HomeMenuPanel(
            visible = overlay is Overlay.HomeMenu,
            canRemovePage = (layout?.pages?.size ?: 1) > 1,
            onDismiss = vm::closeOverlay,
            onCustomize = { vm.open(Overlay.Settings) },
            onWidgets = { vm.open(Overlay.Widgets) },
            onAddPage = {
                vm.closeOverlay()
                vm.addPage()
                scope.launch {
                    val last = (layout?.pages?.size ?: 1)
                    if (last < pagerState.pageCount) pagerState.animateScrollToPage(last)
                }
            },
            onRemovePage = {
                vm.closeOverlay()
                if (vm.isPageEmpty(pagerState.currentPage)) {
                    vm.removePage(pagerState.currentPage)
                } else {
                    confirmRemovePage = true
                }
            },
        )
    }

    if (confirmRemovePage) {
        AlertDialog(
            onDismissRequest = { confirmRemovePage = false },
            title = { Text("Eliminar página") },
            text = { Text("Se quitan de esta página sus iconos, carpetas y widgets. Las apps siguen instaladas y disponibles en el cajón.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemovePage = false
                    vm.removePage(pagerState.currentPage)
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmRemovePage = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun BackgroundLayer(settings: LauncherSettings, image: Bitmap?) {
    when (settings.backgroundMode) {
        BackgroundMode.Wallpaper -> Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.backgroundDim)),
        )
        BackgroundMode.Solid -> Box(
            Modifier.fillMaxSize().background(SolidPalette[settings.solidColorIndex.coerceIn(0, SolidPalette.lastIndex)]),
        )
        BackgroundMode.Gradient -> {
            val (from, to) = GradientPalette[settings.gradientIndex.coerceIn(0, GradientPalette.lastIndex)]
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(from, to), start = Offset.Zero, end = Offset.Infinite),
                ),
            )
        }
        BackgroundMode.Image -> Box(Modifier.fillMaxSize().background(Color(0xFF0E1013))) {
            if (image != null) {
                val bitmap = remember(image) { image.asImageBitmap() }
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.backgroundDim)))
        }
    }
}

@Composable
private fun HomePrompt(visible: Boolean, onActivate: () -> Unit, onDismiss: () -> Unit) {
    val motion = LocalMotion.current
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(motion.fadeSpec()) + slideInVertically(motion.springSpec()) { -it },
            exit = fadeOut(motion.fadeSpec()) + slideOutVertically(motion.springSpec()) { -it },
        ) {
            Surface(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(16.dp)
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Usa este launcher como tu inicio", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Así el botón Inicio abre esta pantalla.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) { Text("Ahora no") }
                        Button(onClick = onActivate) { Text("Activar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMenuPanel(
    visible: Boolean,
    canRemovePage: Boolean,
    onDismiss: () -> Unit,
    onCustomize: () -> Unit,
    onWidgets: () -> Unit,
    onAddPage: () -> Unit,
    onRemovePage: () -> Unit,
) {
    BottomPanel(visible = visible, onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MenuTile(Icons.Default.Settings, "Personalizar", true, Modifier.weight(1f), onCustomize)
            MenuTile(Icons.Default.Build, "Widgets", true, Modifier.weight(1f), onWidgets)
            MenuTile(Icons.Default.Add, "Nueva página", true, Modifier.weight(1f), onAddPage)
            MenuTile(Icons.Default.Delete, "Quitar página", canRemovePage, Modifier.weight(1f), onRemovePage)
        }
    }
}

@Composable
private fun MenuTile(icon: ImageVector, label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.3f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
        )
    }
}
