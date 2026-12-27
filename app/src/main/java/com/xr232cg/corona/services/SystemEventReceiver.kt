package com.xr232cg.corona.services

import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.model.SystemEventToast

class SystemEventReceiver(
    private val isFeedbackEnabled: () -> Boolean
) : BroadcastReceiver() {

    private var lastPowerConnected: Boolean? = null
    private var lastRingerMode: Int? = null
    private var lastInterruptionFilter: Int? = null
    private var lastAirplaneMode: Boolean? = null
    private var toastIdCounter = 0L

    fun createIntentFilter(): IntentFilter = IntentFilter().apply {
        addAction(Intent.ACTION_POWER_CONNECTED)
        addAction(Intent.ACTION_POWER_DISCONNECTED)
        addAction(Intent.ACTION_BATTERY_CHANGED)
        addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
        addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> handlePowerChanged(context, connected = true, batteryIntent = null)
            Intent.ACTION_POWER_DISCONNECTED -> handlePowerChanged(context, connected = false, batteryIntent = null)
            Intent.ACTION_BATTERY_CHANGED -> {
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                if (lastPowerConnected != null && lastPowerConnected != plugged) {
                    handlePowerChanged(context, connected = plugged, batteryIntent = intent)
                } else if (lastPowerConnected == null) {
                    lastPowerConnected = plugged
                }
            }
            AudioManager.RINGER_MODE_CHANGED_ACTION -> handleRingerMode(context)
            NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> handleInterruptionFilter(context)
            Intent.ACTION_AIRPLANE_MODE_CHANGED -> handleAirplaneMode(context, intent)
            BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothEvent(context, intent, connected = true)
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothEvent(context, intent, connected = false)
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> handleBluetoothBattery(context, intent)
        }
    }

    private fun handlePowerChanged(context: Context, connected: Boolean, batteryIntent: Intent?) {
        lastPowerConnected = connected
        if (!isFeedbackEnabled()) return

        val bmIntent = batteryIntent ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bmIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bmIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1

        if (connected) {
            val currentUa = bmIntent?.getIntExtra("max_charging_current", 0) ?: 0
            val voltageUv = bmIntent?.getIntExtra("max_charging_voltage", 0) ?: 0
            val watts = computeChargingWatts(currentUa, voltageUv)
            val title = when {
                watts >= 25.0 -> "超快速充電中"
                watts >= 15.0 -> "快速充電中"
                else -> "充電中"
            }
            val subtitle = if (pct >= 0) "$pct%" else ""
            postToast(
                title = title,
                subtitle = subtitle,
                accentColor = Color.parseColor("#34C759"),
                iconRes = android.R.drawable.ic_lock_idle_charging
            )
        } else {
            postToast(
                title = "已拔除充電器",
                subtitle = if (pct >= 0) "$pct%" else "",
                accentColor = Color.parseColor("#FF9500"),
                iconRes = android.R.drawable.ic_lock_idle_low_battery
            )
        }
    }

    private fun computeChargingWatts(currentUa: Int, voltageRaw: Int): Double {
        if (currentUa <= 0 || voltageRaw <= 0) return 0.0
        val amps = currentUa / 1_000_000.0
        val volts = if (voltageRaw < 100_000) voltageRaw / 1_000.0 else voltageRaw / 1_000_000.0
        return amps * volts
    }

    private fun handleRingerMode(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val mode = am.ringerMode
        if (lastRingerMode == null) {
            lastRingerMode = mode
            return
        }
        if (mode == lastRingerMode) return
        lastRingerMode = mode
        if (!isFeedbackEnabled()) return

        val (title, color, icon) = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> Triple(
                "靜音模式",
                Color.parseColor("#FF453A"),
                android.R.drawable.ic_lock_silent_mode
            )
            AudioManager.RINGER_MODE_VIBRATE -> Triple(
                "震動模式",
                Color.parseColor("#FF9F0A"),
                android.R.drawable.ic_lock_silent_mode
            )
            else -> Triple(
                "響鈴模式",
                Color.parseColor("#34C759"),
                android.R.drawable.ic_lock_silent_mode_off
            )
        }
        postToast(title = title, subtitle = "", accentColor = color, iconRes = icon)
    }

    private fun handleInterruptionFilter(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val filter = nm.currentInterruptionFilter
        if (lastInterruptionFilter == null) {
            lastInterruptionFilter = filter
            return
        }
        if (filter == lastInterruptionFilter) return
        lastInterruptionFilter = filter
        if (!isFeedbackEnabled()) return

        val dndOn = filter != NotificationManager.INTERRUPTION_FILTER_ALL
        postToast(
            title = if (dndOn) "勿擾模式已開啟" else "勿擾模式已關閉",
            subtitle = "",
            accentColor = if (dndOn) Color.parseColor("#BF5AF2") else Color.parseColor("#8E8E93"),
            iconRes = android.R.drawable.ic_popup_reminder
        )
    }

    private fun handleAirplaneMode(context: Context, intent: Intent) {
        val enabled = intent.getBooleanExtra(
            "state",
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        )
        if (lastAirplaneMode == null) {
            lastAirplaneMode = enabled
            return
        }
        if (enabled == lastAirplaneMode) return
        lastAirplaneMode = enabled
        if (!isFeedbackEnabled()) return

        postToast(
            title = if (enabled) "飛航模式已開啟" else "飛航模式已關閉",
            subtitle = "",
            accentColor = if (enabled) Color.parseColor("#FF9F0A") else Color.parseColor("#0A84FF"),
            iconRes = android.R.drawable.ic_dialog_info
        )
    }

    private fun handleBluetoothEvent(context: Context, intent: Intent, connected: Boolean) {
        if (!isFeedbackEnabled()) return
        if (!hasBluetoothConnectPermission(context)) return

        val device = extractBluetoothDevice(intent) ?: return
        val name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "藍牙裝置" }
        val battery = if (connected) readBluetoothBattery(device, intent) else -1
        val subtitle = when {
            connected && battery in 0..100 -> "$name · $battery%"
            else -> name
        }
        postToast(
            title = if (connected) "藍牙已連線" else "藍牙已中斷",
            subtitle = subtitle,
            accentColor = if (connected) Color.parseColor("#0A84FF") else Color.parseColor("#8E8E93"),
            iconRes = android.R.drawable.stat_sys_data_bluetooth
        )
    }

    private fun handleBluetoothBattery(context: Context, intent: Intent) {
        if (!isFeedbackEnabled()) return
        if (!hasBluetoothConnectPermission(context)) return

        val device = extractBluetoothDevice(intent) ?: return
        val battery = readBluetoothBattery(device, intent)
        if (battery !in 0..100) return
        val name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "藍牙裝置" }
        postToast(
            title = "藍牙電量",
            subtitle = "$name · $battery%",
            accentColor = Color.parseColor("#0A84FF"),
            iconRes = android.R.drawable.stat_sys_data_bluetooth
        )
    }

    private fun hasBluetoothConnectPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("DEPRECATION")
    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun readBluetoothBattery(device: BluetoothDevice, intent: Intent): Int {
        val extra = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
        if (extra in 0..100) return extra
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            (method.invoke(device) as? Int) ?: -1
        }.getOrDefault(-1)
    }

    private fun postToast(title: String, subtitle: String, accentColor: Int, iconRes: Int) {
        toastIdCounter += 1L
        CoronaEventBus.postSystemToast(
            SystemEventToast(
                id = toastIdCounter,
                title = title,
                subtitle = subtitle,
                accentColor = accentColor,
                iconRes = iconRes
            )
        )
    }
}
