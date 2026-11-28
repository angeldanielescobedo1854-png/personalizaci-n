package com.angel.personalizacion

import android.content.Context
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable

/** Comunicación con el reloj Wear OS (Galaxy Watch, Pixel Watch, etc.). */
object WatchLink {

    private const val PREFS = "watch"
    private const val MAX_AGE_MS = 2 * 60 * 60 * 1000L // 2 horas

    fun save(context: Context, map: DataMap) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("level", map.getInt("level", -1))
            .putBoolean("charging", map.getBoolean("charging", false))
            .putLong("time", map.getLong("time", 0L))
            .apply()
    }

    fun current(context: Context): BatteryItem? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val level = p.getInt("level", -1)
        val time = p.getLong("time", 0L)
        if (level !in 0..100) return null
        if (System.currentTimeMillis() - time > MAX_AGE_MS) return null
        return BatteryItem(DeviceType.WATCH, level, p.getBoolean("charging", false))
    }

    /** Pide al reloj su batería y también lee la última que haya mandado. */
    fun request(context: Context) {
        val app = context.applicationContext
        try {
            Wearable.getNodeClient(app).connectedNodes.addOnSuccessListener { nodes ->
                nodes.forEach {
                    Wearable.getMessageClient(app).sendMessage(it.id, "/battery/request", null)
                }
            }
            Wearable.getDataClient(app).dataItems.addOnSuccessListener { buffer ->
                var changed = false
                buffer.forEach { item ->
                    if (item.uri.path == "/battery") {
                        val map = DataMapItem.fromDataItem(item).dataMap
                        val old = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                            .getLong("time", 0L)
                        if (map.getLong("time", 0L) > old) {
                            save(app, map)
                            changed = true
                        }
                    }
                }
                buffer.release()
                if (changed) BatteryWidget.updateAll(app, askWatch = false)
            }
        } catch (e: Exception) {
            // Sin Google Play Services o sin reloj
        }
    }
}
