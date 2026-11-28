package com.angel.personalizacion.wear

import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import java.util.concurrent.TimeUnit

/** El celular pide la batería cuando se actualiza el widget. */
class PhoneRequestService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path.startsWith("/battery/request")) {
            try {
                Tasks.await(BatteryReporter.send(this), 10, TimeUnit.SECONDS)
            } catch (e: Exception) {
                // sin conexión con el celular
            }
            BatteryReporter.scheduleAlarm(this)
        }
    }
}
