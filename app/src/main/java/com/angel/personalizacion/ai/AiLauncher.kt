package com.angel.personalizacion.ai

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle

/** Abre la app oficial de la IA con el mensaje ya escrito (cuando no hay clave de API). */
object AiLauncher {

    private fun packageOf(p: AiProvider) = when (p) {
        AiProvider.CLAUDE -> "com.anthropic.claude"
        AiProvider.GROK -> "ai.x.grok"
        AiProvider.CHATGPT -> "com.openai.chatgpt"
    }

    private fun webUrl(p: AiProvider, text: String): String {
        val q = Uri.encode(text)
        return when (p) {
            AiProvider.CLAUDE -> "https://claude.ai/new?q=$q"
            AiProvider.GROK -> "https://grok.com/?q=$q"
            AiProvider.CHATGPT -> "https://chatgpt.com/?q=$q"
        }
    }

    fun open(context: Context, p: AiProvider, text: String) {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .setPackage(packageOf(p))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(share)
            return
        } catch (e: Exception) {
            // La app no está instalada: se abre en el navegador
        }
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(webUrl(p, text)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
        }
    }

    /** Envía el texto: por API si hay clave, si no abre la app oficial. */
    fun send(context: Context, p: AiProvider, text: String) {
        if (AiStore(context, p).apiKey.isBlank()) open(context, p, text)
        else AiWorker.run(context, p, text)
    }
}

/** Botón ⚡: ejecuta la orden personalizada. */
class OrderActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = intent.getStringExtra(AiWidget.EXTRA_PROVIDER)
            ?.let { runCatching { AiProvider.valueOf(it) }.getOrNull() }
        if (p != null) {
            val store = AiStore(this, p)
            if (store.order.isBlank()) {
                store.response = "Configura tu orden en la app Aura."
                AiWidget.update(this, p)
            } else {
                AiLauncher.send(this, p, store.order)
            }
        }
        finish()
    }
}
