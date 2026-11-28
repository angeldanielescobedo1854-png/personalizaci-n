package com.angel.personalizacion.ai

import android.content.Context
import android.graphics.Color
import com.angel.personalizacion.R

enum class AiProvider(
    val title: String,
    val accent: Int,
    val buttonBg: Int,
    val buttonText: Int,
    val defaultModel: String,
) {
    CLAUDE("Claude", Color.parseColor("#D97757"), R.drawable.ai_btn_claude, Color.WHITE, "claude-haiku-5-5"),
    GROK("Grok", Color.WHITE, R.drawable.ai_btn_grok, Color.BLACK, "grok-4.3"),
    CHATGPT("ChatGPT", Color.parseColor("#10A37F"), R.drawable.ai_btn_chatgpt, Color.WHITE, "gpt-5.4-mini");
}

/** Configuración y estado guardados de cada IA. */
class AiStore(context: Context, private val p: AiProvider) {
    private val prefs = context.applicationContext.getSharedPreferences("ai", Context.MODE_PRIVATE)
    private fun k(s: String) = "${p.name}_$s"

    var apiKey: String
        get() = prefs.getString(k("key"), "") ?: ""
        set(v) = prefs.edit().putString(k("key"), v.trim()).apply()

    var model: String
        get() = prefs.getString(k("model"), "").orEmpty().ifBlank { p.defaultModel }
        set(v) = prefs.edit().putString(k("model"), v.trim()).apply()

    var order: String
        get() = prefs.getString(k("order"), "") ?: ""
        set(v) = prefs.edit().putString(k("order"), v).apply()

    var response: String
        get() = prefs.getString(k("response"), "") ?: ""
        set(v) = prefs.edit().putString(k("response"), v).apply()

    var busy: Boolean
        get() = prefs.getBoolean(k("busy"), false)
        set(v) = prefs.edit().putBoolean(k("busy"), v).commit().let { }
}
