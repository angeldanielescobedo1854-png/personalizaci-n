package com.angel.launcher.feature.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlin.math.ceil

/**
 * Aloja widgets nativos de Android (AppWidgetHost). Se escucha mientras la actividad está visible.
 */
class WidgetHostController(context: Context) {
    private val appContext = context.applicationContext
    private val manager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    private val host = AppWidgetHost(appContext, HOST_ID)
    private var listening = false

    fun start() {
        if (listening) return
        listening = runCatching { host.startListening() }.isSuccess
    }

    fun stop() {
        if (!listening) return
        runCatching { host.stopListening() }
        listening = false
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun release(id: Int) {
        runCatching { host.deleteAppWidgetId(id) }
    }

    fun infoFor(id: Int): AppWidgetProviderInfo? = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()

    fun providers(): List<AppWidgetProviderInfo> =
        runCatching { manager.installedProviders }.getOrDefault(emptyList())

    fun bindIfAllowed(id: Int, info: AppWidgetProviderInfo): Boolean =
        runCatching { manager.bindAppWidgetIdIfAllowed(id, info.provider) }.getOrDefault(false)

    fun bindIntent(id: Int, info: AppWidgetProviderInfo): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)

    fun startConfigure(activity: Activity, id: Int) {
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, REQUEST_CONFIGURE, null)
    }

    fun createView(context: Context, id: Int): AppWidgetHostView? {
        val info = infoFor(id) ?: return null
        return host.createView(context, id, info)
    }

    /** Cuántas celdas ocupa un widget según el tamaño mínimo que pide. */
    fun spanFor(info: AppWidgetProviderInfo, cellWidthPx: Float, cellHeightPx: Float, cols: Int, rows: Int): Pair<Int, Int> {
        var sx = ceil(info.minWidth / cellWidthPx).toInt()
        var sy = ceil(info.minHeight / cellHeightPx).toInt()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (info.targetCellWidth > 0) sx = info.targetCellWidth
            if (info.targetCellHeight > 0) sy = info.targetCellHeight
        }
        return sx.coerceIn(1, cols) to sy.coerceIn(1, rows)
    }

    companion object {
        const val HOST_ID = 4242
        const val REQUEST_CONFIGURE = 0x57A1
    }
}
