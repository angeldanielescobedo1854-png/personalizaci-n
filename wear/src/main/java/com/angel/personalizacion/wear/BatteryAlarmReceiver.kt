package com.angel.personalizacion.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BatteryAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            BatteryReporter.scheduleAlarm(context)
        }
        val pending = goAsync()
        BatteryReporter.send(context.applicationContext)
            .addOnCompleteListener { pending.finish() }
    }
}
