package com.angel.launcher.feature.home

import android.graphics.Rect
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.angel.launcher.core.data.AppRepository
import com.angel.launcher.core.data.BackgroundImageStore
import com.angel.launcher.core.data.DefaultLayoutFactory
import com.angel.launcher.core.data.LayoutRepository
import com.angel.launcher.core.data.SettingsRepository
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.AppItem
import com.angel.launcher.core.model.AppKeys
import com.angel.launcher.core.model.BackgroundMode
import com.angel.launcher.core.model.DropTarget
import com.angel.launcher.core.model.FolderItem
import com.angel.launcher.core.model.HomeLayout
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.model.LayoutEngine
import com.angel.launcher.core.model.WidgetItem
import com.angel.launcher.core.model.newId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Collections

/** Capas que se pueden abrir encima de la pantalla de inicio. */
sealed interface Overlay {
    object None : Overlay
    object Drawer : Overlay
    object Settings : Overlay
    object Widgets : Overlay
    object HomeMenu : Overlay
    data class Folder(val id: String) : Overlay
    data class FolderPicker(val folderId: String) : Overlay
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val apps: AppRepository,
    private val layouts: LayoutRepository,
    private val settingsRepo: SettingsRepository,
    private val defaults: DefaultLayoutFactory,
    private val backgrounds: BackgroundImageStore,
    private val releaseWidget: (Int) -> Unit,
) : ViewModel() {

    val appList: StateFlow<List<AppInfo>> = apps.apps
    val appMap: StateFlow<Map<String, AppInfo>> = apps.apps
        .map { list -> list.associateBy { it.key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val settings: StateFlow<LauncherSettings> = settingsRepo.settings

    private val _layout = MutableStateFlow<HomeLayout?>(null)
    val layout: StateFlow<HomeLayout?> = _layout.asStateFlow()

    private val _overlay = MutableStateFlow<Overlay>(Overlay.None)
    val overlay: StateFlow<Overlay> = _overlay.asStateFlow()

    private val _homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Se emite al pulsar Inicio estando ya en el launcher sin capas abiertas. */
    val homePressed: SharedFlow<Unit> = _homePressed.asSharedFlow()

    var currentPage: Int = 0
        private set

    init {
        viewModelScope.launch { bootstrap() }
        viewModelScope.launch {
            _layout.filterNotNull().debounce(400).collect { layouts.save(it) }
        }
        viewModelScope.launch {
            apps.removedPackages.collect { pkg ->
                mutate { LayoutEngine.removeApps(it) { key -> AppKeys.packageOf(key) == pkg } }
            }
        }
    }

    private suspend fun bootstrap() {
        val s = settingsRepo.settings.value
        val saved = layouts.load()
        _layout.value = if (saved != null) {
            LayoutEngine.reflow(saved, s.columns, s.rows, s.dockSlots)
        } else {
            val installed = apps.apps.first { it.isNotEmpty() }
            defaults.create(installed, s.columns, s.rows, s.dockSlots)
        }
    }

    /** Aplica un cambio al diseño; libera los widgets que hayan dejado de estar en pantalla. */
    private fun mutate(block: (HomeLayout) -> HomeLayout) {
        val current = _layout.value ?: return
        val next = block(current)
        if (next == current) return
        _layout.value = next
        val gone = LayoutEngine.widgetIds(current) - LayoutEngine.widgetIds(next)
        gone.forEach { releaseWidget(it) }
    }

    // ---- Apps -------------------------------------------------------------------------------

    fun launch(key: String, bounds: Rect?) {
        apps.launch(key, bounds)
    }

    fun openAppInfo(key: String, bounds: Rect?) = apps.openAppInfo(key, bounds)

    fun uninstall(key: String) = apps.uninstall(key)

    // ---- Capas ------------------------------------------------------------------------------

    fun open(overlay: Overlay) {
        _overlay.value = overlay
    }

    fun closeOverlay() {
        _overlay.value = Overlay.None
    }

    /** Devuelve true si cerró alguna capa. */
    fun back(): Boolean {
        return when (val o = _overlay.value) {
            Overlay.None -> false
            is Overlay.FolderPicker -> {
                _overlay.value = Overlay.Folder(o.folderId)
                true
            }
            else -> {
                _overlay.value = Overlay.None
                true
            }
        }
    }

    fun onHomePressed() {
        if (_overlay.value != Overlay.None) _overlay.value = Overlay.None else _homePressed.tryEmit(Unit)
    }

    fun setCurrentPage(index: Int) {
        currentPage = index
    }

    // ---- Diseño -----------------------------------------------------------------------------

    fun drop(itemId: String, target: DropTarget) {
        val s = settings.value
        mutate { LayoutEngine.drop(it, itemId, target, s.columns, s.rows) ?: it }
        // Si se creó una carpeta nueva, no se abre sola: el usuario la abre al tocarla.
    }

    fun removeItem(itemId: String) = mutate { LayoutEngine.remove(it, itemId) }

    fun addAppToHome(key: String) {
        val s = settings.value
        mutate { LayoutEngine.addToHome(it, AppItem(newId(), key), s.columns, s.rows, currentPage) }
    }

    fun addWidget(appWidgetId: Int, provider: String, spanX: Int, spanY: Int) {
        val s = settings.value
        val item = WidgetItem(newId(), appWidgetId, provider, spanX, spanY)
        mutate { LayoutEngine.addToHome(it, item, s.columns, s.rows, currentPage) }
    }

    fun addPage() = mutate { LayoutEngine.addPage(it) }

    fun removePage(index: Int) = mutate { LayoutEngine.removePage(it, index) }

    fun isPageEmpty(index: Int): Boolean =
        _layout.value?.pages?.getOrNull(index)?.cells?.isEmpty() ?: true

    // ---- Carpetas ---------------------------------------------------------------------------

    fun renameFolder(id: String, name: String) =
        mutate { LayoutEngine.updateFolder(it, id) { f -> f.copy(name = name) } }

    fun setFolderColor(id: String, colorIndex: Int) =
        mutate { LayoutEngine.updateFolder(it, id) { f -> f.copy(colorIndex = colorIndex) } }

    fun removeAppFromFolder(folderId: String, appKey: String) {
        val s = settings.value
        mutate { layout ->
            val without = LayoutEngine.updateFolder(layout, folderId) { f -> f.copy(appKeys = f.appKeys - appKey) }
            LayoutEngine.addToHome(without, AppItem(newId(), appKey), s.columns, s.rows, currentPage)
        }
    }

    fun moveAppInFolder(folderId: String, appKey: String, delta: Int) {
        mutate { layout ->
            LayoutEngine.updateFolder(layout, folderId) { f ->
                val i = f.appKeys.indexOf(appKey)
                val j = i + delta
                if (i < 0 || j !in f.appKeys.indices) {
                    f
                } else {
                    f.copy(appKeys = f.appKeys.toMutableList().also { Collections.swap(it, i, j) })
                }
            }
        }
    }

    fun addAppsToFolder(folderId: String, keys: List<String>) {
        mutate { layout ->
            val standalone = (layout.pages.flatMap { p -> p.cells.map { it.item } } + layout.dock.filterNotNull())
                .filterIsInstance<AppItem>()
                .filter { it.appKey in keys }
            var result = layout
            standalone.forEach { result = LayoutEngine.remove(result, it.id) }
            LayoutEngine.updateFolder(result, folderId) { f -> f.copy(appKeys = (f.appKeys + keys).distinct()) }
        }
    }

    /** Elimina la carpeta; sus apps vuelven a la pantalla de inicio como iconos sueltos. */
    fun deleteFolder(folderId: String) {
        val s = settings.value
        mutate { layout ->
            val folder = LayoutEngine.find(layout, folderId)?.item as? FolderItem
            if (folder == null) {
                layout
            } else {
                var result = LayoutEngine.remove(layout, folderId)
                folder.appKeys.forEach { key ->
                    result = LayoutEngine.addToHome(result, AppItem(newId(), key), s.columns, s.rows, currentPage)
                }
                result
            }
        }
    }

    fun folder(id: String): FolderItem? =
        _layout.value?.let { LayoutEngine.find(it, id)?.item as? FolderItem }

    // ---- Ajustes ----------------------------------------------------------------------------

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        val before = settings.value
        settingsRepo.update(transform)
        val after = settings.value
        if (before.columns != after.columns || before.rows != after.rows || before.dockSlots != after.dockSlots) {
            mutate { LayoutEngine.reflow(it, after.columns, after.rows, after.dockSlots) }
        }
    }

    fun setBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            if (backgrounds.import(uri)) {
                updateSettings {
                    it.copy(backgroundMode = BackgroundMode.Image, backgroundImageStamp = System.currentTimeMillis())
                }
            }
        }
    }

    suspend fun loadBackgroundImage() = backgrounds.load()

    /** Vuelve al diseño inicial (dock y primera página con apps comunes). */
    fun resetLayout() {
        val s = settings.value
        val fresh = defaults.create(apps.apps.value, s.columns, s.rows, s.dockSlots)
        _layout.value?.let { LayoutEngine.widgetIds(it).forEach { id -> releaseWidget(id) } }
        _layout.value = fresh
    }

    fun flush() {
        viewModelScope.launch {
            _layout.value?.let { layouts.save(it) }
            settingsRepo.flush()
        }
    }

    class Factory(
        private val apps: AppRepository,
        private val layouts: LayoutRepository,
        private val settings: SettingsRepository,
        private val defaults: DefaultLayoutFactory,
        private val backgrounds: BackgroundImageStore,
        private val releaseWidget: (Int) -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(apps, layouts, settings, defaults, backgrounds, releaseWidget) as T
    }
}
