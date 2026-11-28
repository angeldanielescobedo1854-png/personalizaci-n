package com.angel.launcher.feature.widgets

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent

/**
 * Flujo para añadir un widget: reservar id → pedir permiso de enlace (si hace falta) →
 * abrir su pantalla de configuración (si la tiene) → avisar con [onAdded].
 */
class WidgetAddFlow(
    private val activity: Activity,
    private val controller: WidgetHostController,
    private val launchBind: (Intent) -> Unit,
    private val onAdded: (appWidgetId: Int, provider: String, spanX: Int, spanY: Int) -> Unit,
) {
    private class Pending(val id: Int, val info: AppWidgetProviderInfo, val spanX: Int, val spanY: Int)

    private var pending: Pending? = null

    fun start(info: AppWidgetProviderInfo, spanX: Int, spanY: Int) {
        pending?.let { controller.release(it.id) }
        val id = controller.allocateId()
        pending = Pending(id, info, spanX, spanY)
        if (controller.bindIfAllowed(id, info)) {
            configureOrFinish()
        } else {
            launchBind(controller.bindIntent(id, info))
        }
    }

    fun onBindResult(ok: Boolean) {
        if (ok) configureOrFinish() else cancel()
    }

    /** Devuelve true si el resultado era de este flujo. */
    fun onConfigureResult(requestCode: Int, ok: Boolean): Boolean {
        if (requestCode != WidgetHostController.REQUEST_CONFIGURE) return false
        if (ok) finish() else cancel()
        return true
    }

    private fun configureOrFinish() {
        val p = pending ?: return
        if (p.info.configure == null) {
            finish()
            return
        }
        val started = runCatching { controller.startConfigure(activity, p.id) }.isSuccess
        if (!started) finish()
    }

    private fun finish() {
        val p = pending ?: return
        pending = null
        onAdded(p.id, p.info.provider.flattenToString(), p.spanX, p.spanY)
    }

    private fun cancel() {
        val p = pending ?: return
        pending = null
        controller.release(p.id)
    }
}
