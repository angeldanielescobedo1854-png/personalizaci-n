package com.angel.personalizacion

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build

enum class DeviceType { PHONE, WATCH, RING, EARBUDS, OTHER }

data class BatteryItem(val type: DeviceType, val level: Int, val charging: Boolean)

object BatterySources {

    fun collect(context: Context): List<BatteryItem> {
        val watch = WatchLink.current(context)
        val bt = bluetooth(context)
            .filter { watch == null || it.type != DeviceType.WATCH }
        return (listOf(phone(context)) + listOfNotNull(watch) + bt).take(4)
    }

    private fun phone(context: Context): BatteryItem {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        return BatteryItem(DeviceType.PHONE, level, bm.isCharging)
    }

    fun hasBluetoothPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun bluetooth(context: Context): List<BatteryItem> {
        if (!hasBluetoothPermission(context)) return emptyList()
        return try {
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            adapter.bondedDevices.orEmpty()
                .filter { callBool(it, "isConnected") == true }
                .mapNotNull { device ->
                    val level = callInt(device, "getBatteryLevel") ?: -1
                    if (level !in 0..100) null
                    else BatteryItem(classify(device), level, false)
                }
                .sortedBy { it.type.ordinal }
                .take(3)
        } catch (e: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    private fun classify(device: BluetoothDevice): DeviceType {
        val name = (device.name ?: "").lowercase()
        val major = device.bluetoothClass?.majorDeviceClass
        return when {
            "ring" in name || "anillo" in name -> DeviceType.RING
            major == BluetoothClass.Device.Major.WEARABLE ||
                "watch" in name || "band" in name || "reloj" in name -> DeviceType.WATCH
            major == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                "buds" in name || "pods" in name -> DeviceType.EARBUDS
            else -> DeviceType.OTHER
        }
    }

    private fun callInt(device: BluetoothDevice, method: String): Int? = try {
        device.javaClass.getMethod(method).invoke(device) as? Int
    } catch (e: Exception) {
        null
    }

    private fun callBool(device: BluetoothDevice, method: String): Boolean? = try {
        device.javaClass.getMethod(method).invoke(device) as? Boolean
    } catch (e: Exception) {
        null
    }
}
