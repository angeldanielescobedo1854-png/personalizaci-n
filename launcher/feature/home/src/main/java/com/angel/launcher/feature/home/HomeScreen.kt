package com.angel.launcher.feature.home

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.AppItem
import com.angel.launcher.core.model.DropKind
import com.angel.launcher.core.model.DropTarget
import com.angel.launcher.core.model.FolderItem
import com.angel.launcher.core.model.HomeItem
import com.angel.launcher.core.model.HomeLayout
import com.angel.launcher.core.model.HomePage
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.model.LayoutEngine
import com.angel.launcher.core.model.PageEffect
import com.angel.launcher.core.model.WidgetItem
import com.angel.launcher.core.ui.LocalContentOnWallpaper
import com.angel.launcher.core.ui.LocalMotion
import com.angel.launcher.core.ui.glass
import com.angel.launcher.feature.widgets.WidgetHostController
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

interface HomeCallbacks {
    fun onLaunch(appKey: String, bounds: Rect?)
    fun onOpenFolder(folderId: String)
    fun onOpenDrawer()
    fun onOpenHomeMenu()
    fun onDrop(itemId: String, target: DropTarget)
    fun onRemove(itemId: String)
    fun onAppInfo(appKey: String, bounds: Rect?)
    fun onUninstall(appKey: String)
    fun onAddPage()
    fun onGridMetrics(cellWidthPx: Float, cellHeightPx: Float)
}

internal fun zonesFor(item: HomeItem): List<DragAction> =
    if (item is AppItem) listOf(DragAction.Remove, DragAction.Info, DragAction.Uninstall) else listOf(DragAction.Remove)

/** Lógica de gestos de la pantalla de inicio (búsqueda del elemento tocado y reglas de arrastre). */
private class HomeGestureHost(
    private val metrics: State<HomeMetrics>,
    private val layout: State<HomeLayout>,
    private val callbacks: State<HomeCallbacks>,
    private val input: State<Boolean>,
    private val drag: DragController,
    private val pagerState: PagerState,
    private val rootOffset: () -> Offset,
    private val performHaptic: () -> Unit,
    override val swipeThresholdPx: Float,
) : GestureHost {

    override val enabled: Boolean get() = input.value && !pagerState.isScrollInProgress

    override fun hitTest(position: Offset): HomeHit? {
        val m = metrics.value
        val l = layout.value
        val inDock = position.y >= m.dockTop && position.y <= m.dockTop + m.dockHeight &&
            position.x >= m.dockLeft && position.x <= m.dockLeft + m.dockWidth
        if (inDock) {
            val slot = ((position.x - m.dockLeft) / m.dockSlotW).toInt().coerceIn(0, m.dockSlots - 1)
            val item = l.dock.getOrNull(slot) ?: return null
            return HomeHit(item, m.dockOrigin(slot), Size(m.dockSlotW, m.dockHeight), true)
        }
        val inGrid = position.x >= m.gridLeft && position.x < m.gridLeft + m.gridWidth &&
            position.y >= m.gridTop && position.y < m.gridTop + m.gridHeight
        if (!inGrid) return null
        val cx = ((position.x - m.gridLeft) / m.cellW).toInt().coerceIn(0, m.cols - 1)
        val cy = ((position.y - m.gridTop) / m.cellH).toInt().coerceIn(0, m.rows - 1)
        val page = l.pages.getOrNull(pagerState.currentPage) ?: return null
        val cell = LayoutEngine.itemAt(page, cx, cy) ?: return null
        val (sx, sy) = LayoutEngine.spanOf(cell.item)
        return HomeHit(cell.item, m.cellOrigin(cell.x, cell.y), Size(sx * m.cellW, sy * m.cellH), false)
    }

    private fun boundsOf(hit: HomeHit): Rect {
        val o = rootOffset()
        val left = o.x + hit.origin.x
        val top = o.y + hit.origin.y
        return Rect(left.toInt(), top.toInt(), (left + hit.size.width).toInt(), (top + hit.size.height).toInt())
    }

    override fun onTap(hit: HomeHit) {
        val cb = callbacks.value
        when (val item = hit.item) {
            is AppItem -> cb.onLaunch(item.appKey, boundsOf(hit))
            is FolderItem -> cb.onOpenFolder(item.id)
            is WidgetItem -> Unit
        }
    }

    override fun onDragStart(hit: HomeHit, pointer: Offset) {
        drag.begin(hit.item, pointer, pointer - hit.origin, hit.size, hit.inDock)
        onDragMove(pointer)
    }

    override fun onDragMove(pointer: Offset) {
        val item = drag.item ?: return
        val m = metrics.value
        drag.pointer = pointer
        val zones = zonesFor(item)
        val inZone = pointer.y >= m.zoneTop && pointer.y <= m.zoneTop + m.zoneHeight
        if (inZone) {
            val index = (pointer.x / m.width * zones.size).toInt().coerceIn(0, zones.size - 1)
            drag.action = zones[index]
            drag.target = null
            drag.kind = DropKind.Invalid
            return
        }
        drag.action = null
        val target = computeTarget(item, pointer, m)
        drag.target = target
        drag.kind = if (target == null) {
            DropKind.Invalid
        } else {
            LayoutEngine.classify(layout.value, item.id, target, m.cols, m.rows)
        }
    }

    private fun computeTarget(item: HomeItem, p: Offset, m: HomeMetrics): DropTarget? {
        val isWidget = item is WidgetItem
        if (!isWidget && p.y >= m.indicatorTop) {
            val slot = ((p.x - m.dockLeft) / m.dockSlotW).toInt().coerceIn(0, m.dockSlots - 1)
            return DropTarget.Dock(slot)
        }
        val page = pagerState.currentPage
        if (isWidget) {
            val (sx, sy) = LayoutEngine.spanOf(item)
            val topLeft = p - drag.grab
            val x = (((topLeft.x - m.gridLeft) / m.cellW) + 0.5f).toInt().coerceIn(0, max(0, m.cols - sx))
            val y = (((topLeft.y - m.gridTop) / m.cellH) + 0.5f).toInt().coerceIn(0, max(0, m.rows - sy))
            return DropTarget.Grid(page, x, y)
        }
        val x = ((p.x - m.gridLeft) / m.cellW).toInt().coerceIn(0, m.cols - 1)
        val y = ((p.y - m.gridTop) / m.cellH).toInt().coerceIn(0, m.rows - 1)
        return DropTarget.Grid(page, x, y)
    }

    override fun onDragEnd(cancelled: Boolean) {
        val item = drag.item ?: return
        if (!cancelled) {
            val action = drag.action
            val target = drag.target
            val cb = callbacks.value
            if (action != null) {
                when (action) {
                    DragAction.Remove -> cb.onRemove(item.id)
                    DragAction.Info -> (item as? AppItem)?.let { cb.onAppInfo(it.appKey, null) }
                    DragAction.Uninstall -> (item as? AppItem)?.let { cb.onUninstall(it.appKey) }
                }
            } else if (target != null && drag.kind != DropKind.Invalid) {
                cb.onDrop(item.id, target)
            }
        }
        drag.end()
    }

    override fun onEmptyLongPress() = callbacks.value.onOpenHomeMenu()

    override fun onSwipeUp() = callbacks.value.onOpenDrawer()

    override fun haptic() = performHaptic()
}

@Composable
fun HomeScreen(
    layout: HomeLayout,
    settings: LauncherSettings,
    apps: Map<String, AppInfo>,
    pagerState: PagerState,
    widgetHost: WidgetHostController,
    inputEnabled: Boolean,
    callbacks: HomeCallbacks,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val motion = LocalMotion.current
    val haptics = LocalHapticFeedback.current
    val accent = MaterialTheme.colorScheme.primary
    val contentColor = LocalContentOnWallpaper.current
    val topInset = WindowInsets.statusBars.getTop(density).toFloat()
    val bottomInset = WindowInsets.navigationBars.getBottom(density).toFloat()
    val drag = remember { DragController() }
    var rootOffset by remember { mutableStateOf(Offset.Zero) }

    val layoutState = rememberUpdatedState(layout)
    val inputState = rememberUpdatedState(inputEnabled)
    val callbacksState = rememberUpdatedState(callbacks)

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOffset = it.positionInWindow() },
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val m = remember(widthPx, heightPx, settings.columns, settings.rows, settings.dockSlots, topInset, bottomInset, density.density) {
            HomeMetrics.compute(
                widthPx = widthPx,
                heightPx = heightPx,
                cols = settings.columns,
                rows = settings.rows,
                dockSlots = settings.dockSlots,
                topInsetPx = topInset,
                bottomInsetPx = bottomInset,
                density = density.density,
            )
        }
        val metricsState = rememberUpdatedState(m)
        val toDp: (Float) -> androidx.compose.ui.unit.Dp = { px -> with(density) { px.toDp() } }

        LaunchedEffect(m.cellW, m.cellH) { callbacksState.value.onGridMetrics(m.cellW, m.cellH) }

        val host = remember {
            HomeGestureHost(
                metrics = metricsState,
                layout = layoutState,
                callbacks = callbacksState,
                input = inputState,
                drag = drag,
                pagerState = pagerState,
                rootOffset = { rootOffset },
                performHaptic = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                swipeThresholdPx = with(density) { 72.dp.toPx() },
            )
        }

        // Al arrastrar contra un borde se cambia de página (y se crea una nueva si hace falta).
        LaunchedEffect(drag.active) {
            if (!drag.active) return@LaunchedEffect
            var dwell = 0
            var lastSide = 0
            while (true) {
                delay(50)
                val mm = metricsState.value
                val p = drag.pointer
                val edge = mm.density * 36f
                val side = when {
                    drag.action != null -> 0
                    p.x < mm.gridLeft + edge -> -1
                    p.x > mm.gridLeft + mm.gridWidth - edge -> 1
                    else -> 0
                }
                dwell = if (side != 0 && side == lastSide) dwell + 50 else 0
                lastSide = side
                if (side != 0 && dwell >= 600) {
                    dwell = 0
                    val current = pagerState.currentPage
                    val pages = layoutState.value.pages
                    if (side < 0 && current > 0) {
                        pagerState.animateScrollToPage(current - 1)
                    } else if (side > 0) {
                        if (current < pages.lastIndex) {
                            pagerState.animateScrollToPage(current + 1)
                        } else if (pages.last().cells.any { it.item.id != drag.item?.id }) {
                            callbacksState.value.onAddPage()
                            delay(150)
                            if (current + 1 < pagerState.pageCount) pagerState.animateScrollToPage(current + 1)
                        }
                    }
                    host.onDragMove(drag.pointer)
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { awaitEachGesture { detectHomeGesture(host) } },
        ) {
            // Fondo del dock
            Box(
                Modifier
                    .offset { IntOffset(m.dockLeft.roundToInt(), m.dockTop.roundToInt()) }
                    .size(toDp(m.dockWidth), toDp(m.dockHeight))
                    .glass(RoundedCornerShape(32.dp), fill = 0.12f, stroke = 0.16f),
            )

            // Páginas
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .offset { IntOffset(m.gridLeft.roundToInt(), m.gridTop.roundToInt()) }
                    .size(toDp(m.gridWidth), toDp(m.gridHeight)),
                userScrollEnabled = inputEnabled && !drag.active,
                key = { index -> layout.pages.getOrNull(index)?.id ?: index },
            ) { pageIndex ->
                val page = layout.pages.getOrNull(pageIndex)
                if (page != null) {
                    HomePageContent(
                        page = page,
                        m = m,
                        settings = settings,
                        apps = apps,
                        widgetHost = widgetHost,
                        drag = drag,
                        modifier = Modifier
                            .fillMaxSize()
                            .pageEffect(settings.pageEffect, pagerState, pageIndex),
                    )
                }
            }

            // Dock
            layout.dock.forEachIndexed { slot, item ->
                if (item != null) {
                    key(item.id) {
                        val origin = m.dockOrigin(slot)
                        val target = IntOffset(origin.x.roundToInt(), origin.y.roundToInt())
                        val offset by animateIntOffsetAsState(target, motion.springSpec(), label = "dock")
                        HomeItemContent(
                            item = item,
                            apps = apps,
                            settings = settings,
                            showLabel = false,
                            widgetHost = widgetHost,
                            modifier = Modifier
                                .offset { offset }
                                .size(toDp(m.dockSlotW), toDp(m.dockHeight))
                                .graphicsLayer { alpha = if (drag.item?.id == item.id) 0f else 1f },
                        )
                    }
                }
            }

            // Indicadores de página
            Row(
                Modifier
                    .offset { IntOffset(0, m.indicatorTop.roundToInt()) }
                    .fillMaxWidth()
                    .height(toDp(m.indicatorHeight)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(layout.pages.size) { index ->
                    val selected = index == pagerState.currentPage
                    val dotWidth by animateDpAsState(if (selected) 18.dp else 6.dp, motion.springSpec(), label = "dot")
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(contentColor.copy(alpha = if (selected) 0.95f else 0.4f)),
                    )
                }
            }

            // Botón del cajón de apps
            val buttonSize = 34.dp
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (m.width - m.density * (16f + 34f)).roundToInt(),
                            (m.indicatorTop + (m.indicatorHeight - m.density * 34f) / 2f).roundToInt(),
                        )
                    }
                    .size(buttonSize)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.16f))
                    .clickable { callbacksState.value.onOpenDrawer() },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(16.dp)) {
                    val r = size.minDimension / 11f
                    for (i in 0..2) {
                        for (j in 0..2) {
                            drawCircle(
                                color = contentColor,
                                radius = r,
                                center = Offset(size.width * (i + 0.5f) / 3f, size.height * (j + 0.5f) / 3f),
                            )
                        }
                    }
                }
            }

            // Resaltado del destino del arrastre
            val dragged = drag.item
            val target = drag.target
            if (dragged != null && target != null && drag.kind != DropKind.Invalid) {
                val (origin, extent) = when (target) {
                    is DropTarget.Grid -> {
                        val (sx, sy) = LayoutEngine.spanOf(dragged)
                        m.cellOrigin(target.x, target.y) to Size(sx * m.cellW, sy * m.cellH)
                    }
                    is DropTarget.Dock -> m.dockOrigin(target.slot) to Size(m.dockSlotW, m.dockHeight)
                }
                val animatedOrigin by animateIntOffsetAsState(
                    IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
                    motion.springSpec(),
                    label = "highlight",
                )
                val merge = drag.kind != DropKind.Free
                val outline = RoundedCornerShape(24.dp)
                Box(
                    Modifier
                        .offset { animatedOrigin }
                        .size(toDp(extent.width), toDp(extent.height))
                        .padding(5.dp)
                        .clip(outline)
                        .background(accent.copy(alpha = if (merge) 0.34f else 0.16f))
                        .border(1.5.dp, accent.copy(alpha = 0.75f), outline),
                )
            }

            // Zonas superiores: quitar / info / desinstalar
            AnimatedVisibility(
                visible = drag.active,
                modifier = Modifier
                    .offset { IntOffset(0, m.zoneTop.roundToInt()) }
                    .fillMaxWidth()
                    .height(toDp(m.zoneHeight)),
                enter = fadeIn(motion.fadeSpec()) + slideInVertically(motion.springSpec()) { -it },
                exit = fadeOut(motion.fadeSpec()) + slideOutVertically(motion.springSpec()) { -it },
            ) {
                val zones = drag.item?.let { zonesFor(it) } ?: emptyList()
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    zones.forEach { zone ->
                        DropZone(zone, drag.action == zone, accent, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }

            // Elemento que se arrastra
            if (dragged != null) {
                Box(
                    Modifier
                        .offset {
                            val p = drag.pointer - drag.grab
                            IntOffset(p.x.roundToInt(), p.y.roundToInt())
                        }
                        .size(toDp(drag.ghostSize.width), toDp(drag.ghostSize.height))
                        .graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                            alpha = 0.95f
                        },
                ) {
                    HomeItemContent(
                        item = dragged,
                        apps = apps,
                        settings = settings,
                        showLabel = !drag.fromDock,
                        widgetHost = widgetHost,
                        modifier = Modifier.fillMaxSize(),
                        ghost = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomePageContent(
    page: HomePage,
    m: HomeMetrics,
    settings: LauncherSettings,
    apps: Map<String, AppInfo>,
    widgetHost: WidgetHostController,
    drag: DragController,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotion.current
    val density = LocalDensity.current
    Box(modifier) {
        page.cells.forEach { cell ->
            key(cell.item.id) {
                val (sx, sy) = LayoutEngine.spanOf(cell.item)
                val target = IntOffset((cell.x * m.cellW).roundToInt(), (cell.y * m.cellH).roundToInt())
                val offset by animateIntOffsetAsState(target, motion.springSpec(), label = "cell")
                HomeItemContent(
                    item = cell.item,
                    apps = apps,
                    settings = settings,
                    showLabel = true,
                    widgetHost = widgetHost,
                    modifier = Modifier
                        .offset { offset }
                        .size(with(density) { (sx * m.cellW).toDp() }, with(density) { (sy * m.cellH).toDp() })
                        .graphicsLayer { alpha = if (drag.item?.id == cell.item.id) 0f else 1f },
                )
            }
        }
    }
}

@Composable
private fun DropZone(zone: DragAction, active: Boolean, accent: Color, modifier: Modifier) {
    val danger = zone == DragAction.Uninstall
    val label = when (zone) {
        DragAction.Remove -> "Quitar"
        DragAction.Info -> "Info"
        DragAction.Uninstall -> "Desinstalar"
    }
    val icon = when (zone) {
        DragAction.Remove -> Icons.Default.Close
        DragAction.Info -> Icons.Default.Info
        DragAction.Uninstall -> Icons.Default.Delete
    }
    val background by animateColorAsState(
        targetValue = when {
            active && danger -> Color(0xFFE5484D)
            active -> accent
            else -> Color.Black.copy(alpha = 0.5f)
        },
        label = "zone",
    )
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

private fun Modifier.pageEffect(effect: PageEffect, pagerState: PagerState, page: Int): Modifier =
    if (effect == PageEffect.None) {
        this
    } else {
        graphicsLayer {
            val d = (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction
            val a = abs(d).coerceIn(0f, 1f)
            when (effect) {
                PageEffect.Zoom -> {
                    val s = 1f - 0.16f * a
                    scaleX = s
                    scaleY = s
                    alpha = 1f - 0.6f * a
                }
                PageEffect.Fade -> alpha = 1f - a
                PageEffect.Cube -> {
                    cameraDistance = 14f * density
                    transformOrigin = TransformOrigin(if (d > 0f) 0f else 1f, 0.5f)
                    rotationY = -d.coerceIn(-1f, 1f) * 65f
                    alpha = 1f - 0.5f * a
                }
                PageEffect.None -> Unit
            }
        }
    }
