package com.angel.launcher.core.data

import com.angel.launcher.core.model.HomeLayout
import com.angel.launcher.core.model.LauncherSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Configuración personalizable: se carga al crear el repositorio y se guarda sola en cada cambio. */
class SettingsRepository(
    private val store: JsonFileStore,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val _settings = MutableStateFlow(store.read()?.let(SettingsJson::decode) ?: LauncherSettings())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        _settings.update(transform)
        scope.launch(Dispatchers.IO) { flush() }
    }

    suspend fun flush() {
        mutex.withLock { store.write(SettingsJson.encode(_settings.value)) }
    }
}

/** Diseño de la pantalla de inicio (páginas, carpetas, dock, widgets). */
class LayoutRepository(private val store: JsonFileStore) {
    private val mutex = Mutex()

    suspend fun load(): HomeLayout? = withContext(Dispatchers.IO) {
        store.read()?.let(LayoutJson::decode)
    }

    suspend fun save(layout: HomeLayout) {
        withContext(Dispatchers.IO) {
            mutex.withLock { store.write(LayoutJson.encode(layout)) }
        }
    }
}
