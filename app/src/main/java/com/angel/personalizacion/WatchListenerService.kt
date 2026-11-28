package com.angel.personalizacion

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

/** Recibe la batería que manda el reloj. */
class WatchListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        var changed = false
        events.forEach { event ->
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == "/battery") {
                WatchLink.save(this, DataMapItem.fromDataItem(event.dataItem).dataMap)
                changed = true
            }
        }
        if (changed) BatteryWidget.updateAll(this, askWatch = false)
    }
}
