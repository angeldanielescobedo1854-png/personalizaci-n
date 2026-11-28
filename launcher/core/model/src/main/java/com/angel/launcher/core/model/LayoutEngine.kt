package com.angel.launcher.core.model

sealed interface DropTarget {
    data class Grid(val page: Int, val x: Int, val y: Int) : DropTarget
    data class Dock(val slot: Int) : DropTarget
}

enum class DropKind { Free, NewFolder, IntoFolder, Invalid }

sealed interface ItemLocation {
    val item: HomeItem

    data class OnPage(val page: Int, val cell: Cell) : ItemLocation {
        override val item: HomeItem get() = cell.item
    }

    data class InDock(val slot: Int, override val item: HomeItem) : ItemLocation
}

/**
 * Lógica pura (sin Android) para colocar, mover y reorganizar elementos.
 * Todas las funciones devuelven un diseño nuevo; nunca mutan el anterior.
 */
object LayoutEngine {

    fun spanOf(item: HomeItem): Pair<Int, Int> =
        if (item is WidgetItem) item.spanX to item.spanY else 1 to 1

    fun emptyLayout(dockSlots: Int): HomeLayout =
        HomeLayout(listOf(HomePage(newId())), List(dockSlots) { null })

    fun find(layout: HomeLayout, itemId: String): ItemLocation? {
        layout.pages.forEachIndexed { pageIndex, page ->
            val cell = page.cells.firstOrNull { it.item.id == itemId }
            if (cell != null) return ItemLocation.OnPage(pageIndex, cell)
        }
        layout.dock.forEachIndexed { slot, item ->
            if (item != null && item.id == itemId) return ItemLocation.InDock(slot, item)
        }
        return null
    }

    fun itemAt(page: HomePage, x: Int, y: Int, ignoreId: String? = null): Cell? =
        page.cells.firstOrNull { c ->
            if (c.item.id == ignoreId) {
                false
            } else {
                val (sx, sy) = spanOf(c.item)
                x >= c.x && x < c.x + sx && y >= c.y && y < c.y + sy
            }
        }

    fun isFree(
        page: HomePage,
        x: Int,
        y: Int,
        sx: Int,
        sy: Int,
        cols: Int,
        rows: Int,
        ignoreId: String? = null,
    ): Boolean {
        if (x < 0 || y < 0 || x + sx > cols || y + sy > rows) return false
        for (c in page.cells) {
            if (c.item.id == ignoreId) continue
            val (cx, cy) = spanOf(c.item)
            val overlapX = x < c.x + cx && c.x < x + sx
            val overlapY = y < c.y + cy && c.y < y + sy
            if (overlapX && overlapY) return false
        }
        return true
    }

    fun findFree(page: HomePage, sx: Int, sy: Int, cols: Int, rows: Int): Pair<Int, Int>? {
        for (y in 0..(rows - sy)) {
            for (x in 0..(cols - sx)) {
                if (isFree(page, x, y, sx, sy, cols, rows)) return x to y
            }
        }
        return null
    }

    private fun HomeLayout.mapPage(index: Int, transform: (HomePage) -> HomePage): HomeLayout =
        copy(pages = pages.mapIndexed { i, p -> if (i == index) transform(p) else p })

    /** Añade [item] en el primer hueco libre (empezando por [preferredPage]); crea página si hace falta. */
    fun addToHome(
        layout: HomeLayout,
        item: HomeItem,
        cols: Int,
        rows: Int,
        preferredPage: Int = 0,
    ): HomeLayout {
        val (sx, sy) = spanOf(item)
        val order = buildList {
            if (preferredPage in layout.pages.indices) add(preferredPage)
            layout.pages.indices.forEach { if (it != preferredPage) add(it) }
        }
        for (pageIndex in order) {
            val spot = findFree(layout.pages[pageIndex], sx, sy, cols, rows) ?: continue
            return layout.mapPage(pageIndex) { it.copy(cells = it.cells + Cell(item, spot.first, spot.second)) }
        }
        return layout.copy(pages = layout.pages + HomePage(newId(), listOf(Cell(item, 0, 0))))
    }

    fun remove(layout: HomeLayout, itemId: String): HomeLayout = layout.copy(
        pages = layout.pages.map { p -> p.copy(cells = p.cells.filterNot { it.item.id == itemId }) },
        dock = layout.dock.map { if (it?.id == itemId) null else it },
    )

    /** Sustituye (o elimina, si [newItem] es null) un elemento conservando su posición. */
    fun replaceItem(layout: HomeLayout, id: String, newItem: HomeItem?): HomeLayout = layout.copy(
        pages = layout.pages.map { p ->
            p.copy(
                cells = p.cells.mapNotNull { c ->
                    if (c.item.id != id) c else newItem?.let { c.copy(item = it) }
                },
            )
        },
        dock = layout.dock.map { if (it?.id == id) newItem else it },
    )

    fun updateFolder(layout: HomeLayout, folderId: String, transform: (FolderItem) -> FolderItem?): HomeLayout {
        val folder = find(layout, folderId)?.item as? FolderItem ?: return layout
        val updated = transform(folder)
        return replaceItem(layout, folderId, if (updated != null && updated.appKeys.isEmpty()) null else updated)
    }

    fun removeApps(layout: HomeLayout, shouldRemove: (String) -> Boolean): HomeLayout {
        var result = layout
        val all = layout.pages.flatMap { p -> p.cells.map { it.item } } + layout.dock.filterNotNull()
        for (item in all) {
            when (item) {
                is AppItem -> if (shouldRemove(item.appKey)) result = remove(result, item.id)
                is FolderItem -> if (item.appKeys.any(shouldRemove)) {
                    result = updateFolder(result, item.id) { f -> f.copy(appKeys = f.appKeys.filterNot(shouldRemove)) }
                }
                is WidgetItem -> Unit
            }
        }
        return result
    }

    fun classify(layout: HomeLayout, itemId: String, target: DropTarget, cols: Int, rows: Int): DropKind {
        val item = find(layout, itemId)?.item ?: return DropKind.Invalid
        return when (target) {
            is DropTarget.Grid -> {
                val page = layout.pages.getOrNull(target.page)
                if (page == null) {
                    DropKind.Invalid
                } else {
                    val (sx, sy) = spanOf(item)
                    val occupant = itemAt(page, target.x, target.y, ignoreId = itemId)?.item
                    when {
                        isFree(page, target.x, target.y, sx, sy, cols, rows, ignoreId = itemId) -> DropKind.Free
                        sx == 1 && sy == 1 && occupant != null -> mergeKind(item, occupant)
                        else -> DropKind.Invalid
                    }
                }
            }
            is DropTarget.Dock -> {
                val occupant = layout.dock.getOrNull(target.slot)
                when {
                    item is WidgetItem -> DropKind.Invalid
                    target.slot !in layout.dock.indices -> DropKind.Invalid
                    occupant == null || occupant.id == itemId -> DropKind.Free
                    else -> mergeKind(item, occupant)
                }
            }
        }
    }

    private fun mergeKind(dragged: HomeItem, occupant: HomeItem): DropKind = when {
        dragged is AppItem && occupant is AppItem -> DropKind.NewFolder
        dragged is AppItem && occupant is FolderItem -> DropKind.IntoFolder
        else -> DropKind.Invalid
    }

    private fun occupantAt(layout: HomeLayout, target: DropTarget): HomeItem? = when (target) {
        is DropTarget.Grid -> layout.pages.getOrNull(target.page)?.let { itemAt(it, target.x, target.y)?.item }
        is DropTarget.Dock -> layout.dock.getOrNull(target.slot)
    }

    private fun place(layout: HomeLayout, item: HomeItem, target: DropTarget): HomeLayout = when (target) {
        is DropTarget.Grid ->
            layout.mapPage(target.page) { it.copy(cells = it.cells + Cell(item, target.x, target.y)) }
        is DropTarget.Dock ->
            layout.copy(dock = layout.dock.mapIndexed { i, d -> if (i == target.slot) item else d })
    }

    /** Aplica un arrastre. Devuelve `null` si el destino no es válido. */
    fun drop(layout: HomeLayout, itemId: String, target: DropTarget, cols: Int, rows: Int): HomeLayout? {
        val kind = classify(layout, itemId, target, cols, rows)
        if (kind == DropKind.Invalid) return null
        val item = find(layout, itemId)?.item ?: return null
        val base = remove(layout, itemId)
        return when (kind) {
            DropKind.Free -> place(base, item, target)
            DropKind.NewFolder -> {
                val occupant = occupantAt(base, target) as? AppItem ?: return null
                val dragged = item as? AppItem ?: return null
                val folder = FolderItem(newId(), "Carpeta", 0, listOf(occupant.appKey, dragged.appKey))
                replaceItem(base, occupant.id, folder)
            }
            DropKind.IntoFolder -> {
                val occupant = occupantAt(base, target) as? FolderItem ?: return null
                val dragged = item as? AppItem ?: return null
                replaceItem(base, occupant.id, occupant.copy(appKeys = (occupant.appKeys + dragged.appKey).distinct()))
            }
            DropKind.Invalid -> null
        }
    }

    fun addPage(layout: HomeLayout): HomeLayout = layout.copy(pages = layout.pages + HomePage(newId()))

    fun removePage(layout: HomeLayout, index: Int): HomeLayout {
        if (layout.pages.size <= 1 || index !in layout.pages.indices) return layout
        return layout.copy(pages = layout.pages.filterIndexed { i, _ -> i != index })
    }

    fun widgetIds(layout: HomeLayout): Set<Int> =
        layout.pages.flatMap { p -> p.cells.mapNotNull { (it.item as? WidgetItem)?.appWidgetId } }.toSet()

    private fun clamp(item: HomeItem, cols: Int, rows: Int): HomeItem =
        if (item is WidgetItem) item.copy(spanX = item.spanX.coerceIn(1, cols), spanY = item.spanY.coerceIn(1, rows)) else item

    /** Reajusta el diseño cuando cambia el tamaño de la cuadrícula o el número de ranuras del dock. */
    fun reflow(layout: HomeLayout, cols: Int, rows: Int, dockSlots: Int): HomeLayout {
        val displaced = mutableListOf<HomeItem>()
        val dock = MutableList<HomeItem?>(dockSlots) { null }
        layout.dock.forEachIndexed { i, item ->
            if (item != null) {
                if (i < dockSlots) dock[i] = item else displaced += item
            }
        }
        val pages = layout.pages.map { page ->
            val kept = mutableListOf<Cell>()
            page.cells.sortedWith(compareBy<Cell>({ it.y }, { it.x })).forEach { cell ->
                val item = clamp(cell.item, cols, rows)
                val (sx, sy) = spanOf(item)
                val fits = cell.x >= 0 && cell.y >= 0 && cell.x + sx <= cols && cell.y + sy <= rows
                val overlaps = kept.any { k ->
                    val (kx, ky) = spanOf(k.item)
                    cell.x < k.x + kx && k.x < cell.x + sx && cell.y < k.y + ky && k.y < cell.y + sy
                }
                if (fits && !overlaps) kept += Cell(item, cell.x, cell.y) else displaced += item
            }
            page.copy(cells = kept)
        }.ifEmpty { listOf(HomePage(newId())) }
        var result = HomeLayout(pages, dock)
        displaced.forEach { result = addToHome(result, it, cols, rows, 0) }
        return result
    }
}
