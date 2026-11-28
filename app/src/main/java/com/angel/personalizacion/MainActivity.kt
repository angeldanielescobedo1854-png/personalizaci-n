package com.angel.personalizacion

import android.Manifest
import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var button: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()

        val title = TextView(this).apply {
            text = "Widget de batería"
            textSize = 24f
            setTextColor(Color.WHITE)
        }
        status = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#BBBBBB"))
            setPadding(0, pad / 2, 0, pad)
        }
        button = Button(this).apply {
            text = "Permitir Bluetooth"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
                }
            }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0E0E0E"))
            setPadding(pad, pad, pad, pad)
            addView(title)
            addView(status)
            addView(button)
        })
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
        button.visibility = if (ok) android.view.View.GONE else android.view.View.VISIBLE
        status.text = if (ok) {
            "Listo. Mantén presionada la pantalla de inicio → Widgets → \"Estado de batería (lista)\".\n\nToca el widget para actualizarlo."
        } else {
            "Permite el acceso a Bluetooth para mostrar la batería de tu reloj, anillo y audífonos."
        }
        BatteryWidget.updateAll(this)
    }
}
