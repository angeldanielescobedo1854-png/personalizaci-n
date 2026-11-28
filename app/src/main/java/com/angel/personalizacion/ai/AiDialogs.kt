package com.angel.personalizacion.ai

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

private fun Activity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

private fun Activity.providerFromIntent(): AiProvider? =
    intent.getStringExtra(AiWidget.EXTRA_PROVIDER)?.let { runCatching { AiProvider.valueOf(it) }.getOrNull() }

private fun Activity.card(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(20), dp(18), dp(20), dp(14))
    background = GradientDrawable().apply {
        setColor(Color.parseColor("#151515"))
        cornerRadius = dp(24).toFloat()
    }
}

private fun Activity.headerView(p: AiProvider) = TextView(this).apply {
    text = p.title
    textSize = 18f
    setTextColor(p.accent)
    paint.isFakeBoldText = true
}

private fun Activity.actionButton(label: String, onClick: () -> Unit) = Button(this).apply {
    text = label
    isAllCaps = false
    setTextColor(Color.WHITE)
    setBackgroundColor(Color.TRANSPARENT)
    setOnClickListener { onClick() }
}

private fun Activity.fitWidth() {
    window.setLayout(
        (resources.displayMetrics.widthPixels * 0.92).toInt(),
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
    window.setBackgroundDrawableResource(android.R.color.transparent)
}

/** Cuadro flotante para escribir sin abrir la app. */
class PromptActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = providerFromIntent() ?: return finish()

        val input = EditText(this).apply {
            hint = "Escribe tu mensaje…"
            setHintTextColor(Color.parseColor("#777777"))
            setTextColor(Color.WHITE)
            textSize = 16f
            minLines = 2
            maxLines = 6
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            gravity = Gravity.TOP or Gravity.START
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#262626"))
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        val buttons = LinearLayout(this).apply {
            gravity = Gravity.END
            addView(actionButton("Cancelar") { finish() })
            addView(actionButton("Enviar") {
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) {
                    AiLauncher.send(this@PromptActivity, p, text)
                    finish()
                }
            }.apply { setTextColor(p.accent) })
        }

        setContentView(card().apply {
            addView(headerView(p))
            addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
            addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        })
        fitWidth()
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        input.requestFocus()
    }
}

/** Muestra la respuesta completa. */
class ResponseActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = providerFromIntent() ?: return finish()
        val store = AiStore(this, p)

        val text = TextView(this).apply {
            text = when {
                store.busy -> "Pensando…"
                store.response.isNotBlank() -> store.response
                else -> "Aún no hay respuesta."
            }
            textSize = 15f
            setTextColor(Color.parseColor("#E6E6E6"))
            setTextIsSelectable(true)
        }
        val scroll = ScrollView(this).apply { addView(text) }
        val maxH = (resources.displayMetrics.heightPixels * 0.6).toInt()

        setContentView(card().apply {
            addView(headerView(p))
            addView(scroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
            addView(LinearLayout(this@ResponseActivity).apply {
                gravity = Gravity.END
                addView(actionButton("Cerrar") { finish() })
            }, LinearLayout.LayoutParams(-1, -2))
        })
        scroll.post {
            if (scroll.height > maxH) {
                scroll.layoutParams = scroll.layoutParams.apply { height = maxH }
            }
        }
        fitWidth()
    }
}
