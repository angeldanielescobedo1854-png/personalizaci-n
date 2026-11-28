package com.angel.launcher.feature.home

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.angel.launcher.core.model.DropKind
import com.angel.launcher.core.model.DropTarget
import com.angel.launcher.core.model.HomeItem

enum class DragAction { Remove, Info, Uninstall }

/** Estado observable del elemento que se está arrastrando. */
@Stable
class DragController {
    var item by mutableStateOf<HomeItem?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
    var grab by mutableStateOf(Offset.Zero)
        private set
    var ghostSize by mutableStateOf(Size.Zero)
        private set
    var fromDock by mutableStateOf(false)
        private set
    var target by mutableStateOf<DropTarget?>(null)
    var kind by mutableStateOf(DropKind.Invalid)
    var action by mutableStateOf<DragAction?>(null)

    val active: Boolean get() = item != null

    fun begin(item: HomeItem, pointer: Offset, grab: Offset, size: Size, fromDock: Boolean) {
        this.item = item
        this.pointer = pointer
        this.grab = grab
        this.ghostSize = size
        this.fromDock = fromDock
        this.target = null
        this.action = null
        this.kind = DropKind.Invalid
    }

    fun end() {
        item = null
        target = null
        action = null
        kind = DropKind.Invalid
    }
}
