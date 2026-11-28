package com.angel.personalizacion

import android.Manifest
import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.angel.personalizacion.ai.AiProvider
import com.angel.personalizacion.ai.AiStore
import com.angel.personalizacion.ai.AiWidget

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var button: Button
    private val fields = mutableMapOf<AiProvider, Triple<EditText, EditText, EditText>>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(24)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(heading("Widget de batería"))
        status = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#BBBBBB"))
            setPadding(0, dp(8), 0, dp(8))
        }
        root.addView(status)
        button = Button(this).apply {
            text = "Permitir Bluetooth"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
                }
            }
        }
        root.addView(button)

        AiProvider.values().forEach { p ->
            val store = AiStore(this, p)
            root.addView(heading(p.title, p.accent).apply { setPadding(0, dp(28), 0, 0) })
            val key = field("Clave de API", store.apiKey, password = true)
            val model = field("Modelo (vacío = ${p.defaultModel})", store.model.takeIf { it != p.defaultModel } ?: "")
            val order = field("Orden del botón ⚡", store.order, multiLine = true)
            root.addView(label("Clave de API")); root.addView(key)
            root.addView(label("Modelo")); root.addView(model)
            root.addView(label("Orden personalizada")); root.addView(order)
            fields[p] = Triple(key, model, order)
        }

        root.addView(Button(this).apply {
            text = "Guardar"
            setOnClickListener { save() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0E0E0E"))
            addView(root)
        })
    }

    private fun heading(text: String, color: Int = Color.WHITE) = TextView(this).apply {
        this.text = text
        textSize = 22f
        setTextColor(color)
        paint.isFakeBoldText = true
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(Color.parseColor("#999999"))
        setPadding(0, dp(12), 0, dp(4))
    }

    private fun field(hint: String, value: String, password: Boolean = false, multiLine: Boolean = false) =
        EditText(this).apply {
            this.hint = hint
            setText(value)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#666666"))
            textSize = 15f
            gravity = Gravity.TOP or Gravity.START
            inputType = when {
                password -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                multiLine -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                else -> InputType.TYPE_CLASS_TEXT
            }
            if (multiLine) minLines = 2
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E1E1E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

    private fun save() {
        fields.forEach { (p, f) ->
            val store = AiStore(this, p)
            store.apiKey = f.first.text.toString()
            store.model = f.second.text.toString()
            store.order = f.third.text.toString()
        }
        AiWidget.updateAll(this)
        Toast.makeText(this, "Guardado", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        refresh()
    }

    private fun refresh() {
        val ok = BatterySources.hasBluetoothPermission(this)
        button.visibility = if (ok) View.GONE else View.VISIBLE
        status.text = if (ok) {
            "Listo. Mantén presionada la pantalla de inicio → Widgets → Aura."
        } else {
            "Permite el acceso a Bluetooth para mostrar la batería de tus dispositivos."
        }
        BatteryWidget.updateAll(this)
        AiWidget.updateAll(this)
    }
}
