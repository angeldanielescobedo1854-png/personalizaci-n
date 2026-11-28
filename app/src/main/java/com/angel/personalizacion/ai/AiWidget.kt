package com.angel.personalizacion.ai

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.angel.personalizacion.R

abstract class AiWidget(private val provider: AiProvider) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, provider)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_ORDER) {
            val store = AiStore(context, provider)
            if (store.order.isBlank()) {
                store.response = "Configura tu orden en la app Aura."
                update(context, provider)
            } else {
                AiWorker.run(context, provider, store.order)
            }
        }
    }

    companion object {
        const val ACTION_ORDER = "com.angel.personalizacion.AI_ORDER"

        private fun widgetClass(p: AiProvider): Class<out AiWidget> = when (p) {
            AiProvider.CLAUDE -> ClaudeWidget::class.java
            AiProvider.GROK -> GrokWidget::class.java
            AiProvider.CHATGPT -> ChatGptWidget::class.java
        }

        fun updateAll(context: Context) = AiProvider.values().forEach { update(context, it) }

        fun update(context: Context, p: AiProvider) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, widgetClass(p)))
            if (ids.isEmpty()) return
            val store = AiStore(context, p)
            val code = p.ordinal * 10

            val views = RemoteViews(context.packageName, R.layout.widget_ai)
            views.setTextViewText(R.id.ai_name, p.title)
            views.setTextColor(R.id.ai_name, p.accent)
            views.setInt(R.id.ai_order, "setBackgroundResource", p.buttonBg)
            views.setTextColor(R.id.ai_order, p.buttonText)
            views.setTextViewText(
                R.id.ai_response,
                when {
                    store.busy -> "Pensando…"
                    store.response.isNotBlank() -> store.response
                    store.apiKey.isBlank() -> "Sin clave de API: tus mensajes se abren en la app de ${p.title}."
                    else -> "Aquí verás la respuesta"
                }
            )

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val prompt = Intent(context, PromptActivity::class.java)
                .putExtra(EXTRA_PROVIDER, p.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            views.setOnClickPendingIntent(
                R.id.ai_input, PendingIntent.getActivity(context, code + 1, prompt, flags)
            )

            val order = Intent(context, OrderActivity::class.java)
                .putExtra(EXTRA_PROVIDER, p.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            views.setOnClickPendingIntent(
                R.id.ai_order, PendingIntent.getActivity(context, code + 2, order, flags)
            )

            val response = Intent(context, ResponseActivity::class.java)
                .putExtra(EXTRA_PROVIDER, p.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            views.setOnClickPendingIntent(
                R.id.ai_response, PendingIntent.getActivity(context, code + 3, response, flags)
            )

            manager.updateAppWidget(ids, views)
        }

        const val EXTRA_PROVIDER = "provider"
    }
}

class ClaudeWidget : AiWidget(AiProvider.CLAUDE)
class GrokWidget : AiWidget(AiProvider.GROK)
class ChatGptWidget : AiWidget(AiProvider.CHATGPT)
