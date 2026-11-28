package com.angel.personalizacion.wear

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView

class WatchActivity : Activity() {

    private lateinit var label: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        label = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.BLACK)
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        setContentView(label)
        BatteryReporter.scheduleAlarm(this)
    }

    override fun onResume() {
        super.onResume()
        label.text = "Batería: ${BatteryReporter.level(this)}%\nEnviando al celular…"
        BatteryReporter.send(this)
            .addOnSuccessListener {
                label.text = "Batería: ${BatteryReporter.level(this)}%\n✓ Enviada al celular"
            }
            .addOnFailureListener {
                label.text = "Batería: ${BatteryReporter.level(this)}%\nNo se pudo enviar"
            }
    }
}
