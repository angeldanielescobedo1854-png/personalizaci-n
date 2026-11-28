package com.angel.launcher

import android.app.Application
import android.content.Context
import com.angel.launcher.core.data.AppRepository
import com.angel.launcher.core.data.BackgroundImageStore
import com.angel.launcher.core.data.DefaultLayoutFactory
import com.angel.launcher.core.data.JsonFileStore
import com.angel.launcher.core.data.LayoutRepository
import com.angel.launcher.core.data.SettingsRepository
import com.angel.launcher.feature.widgets.WidgetHostController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Contenedor manual de dependencias (suficiente para esta etapa; evita librerías de inyección). */
class AppGraph(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dir = File(context.filesDir, "launcher").apply { mkdirs() }

    val settingsRepository = SettingsRepository(JsonFileStore(File(dir, "settings.json")), scope)
    val layoutRepository = LayoutRepository(JsonFileStore(File(dir, "layout.json")))
    val appRepository = AppRepository(context, scope)
    val backgroundStore = BackgroundImageStore(context)
    val defaultLayoutFactory = DefaultLayoutFactory(context)
    val widgetHost = WidgetHostController(context)
}

class LauncherApp : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        graph.appRepository.start()
    }
}
