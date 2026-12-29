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
import android.os.SystemClock
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.BatteryState
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.DndState
import com.xr232cg.corona.core.model.SystemEventToast

class SystemEventReceiver(
    private val isFeedbackEnabled: () -> Boolean,
    private val isUnlockAnimEnabled: () -> Boolean = { true },
    private val onUserUnlocked: () -> Unit = {},
    private val onScreenOff: () -> Unit = {},
    private val onScreenOn: () -> Unit = {}
) : BroadcastReceiver() {

    private var lastPowerConnected: Boolean? = null
    private var lastRingerMode: Int? = null
    private var lastInterruptionFilter: Int? = null
    private var lastAirplaneMode: Boolean? = null

    private var lastRingerTriggerMs = 0L
    private var lastDndTriggerMs = 0L
    private var lastAirplaneTriggerMs = 0L
    private var toastIdCounter = 0L

    fun initInitialStates(context: Context) {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        lastPowerConnected = batteryIntent?.let {
            it.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
        publishBatteryState(batteryIntent)

        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        lastRingerMode = am?.ringerMode

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        lastInterruptionFilter = nm?.currentInterruptionFilter
        publishDndState(nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL)

        lastAirplaneMode = Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.AIRPLANE_MODE_ON,
            0
        ) != 0
    }

    fun createIntentFilter(): IntentFilter = IntentFilter().apply {
        addAction(Intent.ACTION_POWER_CONNECTED)
        addAction(Intent.ACTION_POWER_DISCONNECTED)
        addAction(Intent.ACTION_BATTERY_CHANGED)
        addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        addAction(NotificationManager.ACTION_CONSOLIDATED_NOTIFICATION_POLICY_CHANGED)
        addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
        addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
        addAction(Intent.ACTION_USER_PRESENT)
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_SCREEN_ON)
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> handlePowerChanged(context, connected = true, batteryIntent = null)
            Intent.ACTION_POWER_DISCONNECTED -> handlePowerChanged(context, connected = false, batteryIntent = null)
            Intent.ACTION_BATTERY_CHANGED -> {
                publishBatteryState(intent)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                if (lastPowerConnected != null && lastPowerConnected != plugged) {
                    handlePowerChanged(context, connected = plugged, batteryIntent = intent)
                } else if (lastPowerConnected == null) {
                    lastPowerConnected = plugged
                }
            }
            AudioManager.RINGER_MODE_CHANGED_ACTION -> handleRingerMode(context)
            NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED,
            NotificationManager.ACTION_CONSOLIDATED_NOTIFICATION_POLICY_CHANGED -> handleInterruptionFilter(context)
            Intent.ACTION_AIRPLANE_MODE_CHANGED -> handleAirplaneMode(context, intent)
            BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothEvent(context, intent, connected = true)
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothEvent(context, intent, connected = false)
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> handleBluetoothBattery(context, intent)
            Intent.ACTION_USER_PRESENT -> {
                if (isUnlockAnimEnabled()) {
                    onUserUnlocked()
                }
            }
            Intent.ACTION_SCREEN_OFF -> {
                onScreenOff()
            }
            Intent.ACTION_SCREEN_ON -> {
                onScreenOn()
            }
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
            val titleRes = when {
                watts >= 25.0 -> R.string.toast_super_fast_charging
                watts >= 15.0 -> R.string.toast_fast_charging
                else -> R.string.toast_charging
            }
            val subtitle = if (pct >= 0) "$pct%" else ""
            postToast(
                titleRes = titleRes,
                subtitleText = subtitle,
                accentColor = Color.parseColor("#34C759"),
                iconRes = android.R.drawable.ic_lock_idle_charging
            )
        } else {
            postToast(
                titleRes = R.string.toast_charger_disconnected,
                subtitleText = if (pct >= 0) "$pct%" else "",
                accentColor = Color.parseColor("#FF9500"),
                iconRes = android.R.drawable.ic_lock_idle_low_battery
            )
        }
    }

    private fun publishBatteryState(bmIntent: Intent?) {
        bmIntent ?: return
        val level = bmIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = bmIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 100
        val plugged = bmIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val currentUa = bmIntent.getIntExtra("max_charging_current", 0)
        val voltageUv = bmIntent.getIntExtra("max_charging_voltage", 0)
        val watts = computeChargingWatts(currentUa, voltageUv)
        CoronaEventBus.updateBatteryState(
            BatteryState(
                levelPct = pct,
                isCharging = plugged,
                isFastCharging = plugged && watts >= 15.0
            )
        )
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
        val now = SystemClock.uptimeMillis()
        lastRingerMode = mode
        if (now - lastRingerTriggerMs < 500L) return
        lastRingerTriggerMs = now
        if (!isFeedbackEnabled()) return

        val (titleRes, color, icon) = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> Triple(
                R.string.toast_ringer_silent,
                Color.parseColor("#FF453A"),
                android.R.drawable.ic_lock_silent_mode
            )
            AudioManager.RINGER_MODE_VIBRATE -> Triple(
                R.string.toast_ringer_vibrate,
                Color.parseColor("#FF9F0A"),
                android.R.drawable.ic_lock_silent_mode
            )
            else -> Triple(
                R.string.toast_ringer_normal,
                Color.parseColor("#34C759"),
                android.R.drawable.ic_lock_silent_mode_off
            )
        }
        postToast(titleRes = titleRes, accentColor = color, iconRes = icon)
    }

    private fun publishDndState(filter: Int) {
        val active = filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        CoronaEventBus.updateDndState(
            DndState(
                isActive = active,
                filter = filter,
                label = if (active) "DND" else ""
            )
        )
    }

    private fun handleInterruptionFilter(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val filter = nm.currentInterruptionFilter
        publishDndState(filter)
        if (lastInterruptionFilter == null) {
            lastInterruptionFilter = filter
            return
        }
        val prevDndOn = lastInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val dndOn = filter != NotificationManager.INTERRUPTION_FILTER_ALL
        if (filter == lastInterruptionFilter || prevDndOn == dndOn) {
            lastInterruptionFilter = filter
            return
        }
        val now = SystemClock.uptimeMillis()
        lastInterruptionFilter = filter
        if (now - lastDndTriggerMs < 500L) return
        lastDndTriggerMs = now
        if (!isFeedbackEnabled()) return

        postToast(
            titleRes = if (dndOn) R.string.toast_dnd_on else R.string.toast_dnd_off,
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
        val now = SystemClock.uptimeMillis()
        lastAirplaneMode = enabled
        if (now - lastAirplaneTriggerMs < 500L) return
        lastAirplaneTriggerMs = now
        if (!isFeedbackEnabled()) return

        postToast(
            titleRes = if (enabled) R.string.toast_airplane_on else R.string.toast_airplane_off,
            accentColor = if (enabled) Color.parseColor("#FF9F0A") else Color.parseColor("#0A84FF"),
            iconRes = android.R.drawable.ic_dialog_info
        )
    }

    private fun handleBluetoothEvent(context: Context, intent: Intent, connected: Boolean) {
        if (!isFeedbackEnabled()) return
        if (!hasBluetoothConnectPermission(context)) return

        val device = extractBluetoothDevice(intent) ?: return
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val battery = if (connected) readBluetoothBattery(device, intent) else -1
        val subtitleText = when {
            name.isNotBlank() && connected && battery in 0..100 -> "$name · $battery%"
            name.isNotBlank() -> name
            connected && battery in 0..100 -> "$battery%"
            else -> ""
        }
        postToast(
            titleRes = if (connected) R.string.toast_bt_connected else R.string.toast_bt_disconnected,
            subtitleRes = if (subtitleText.isBlank()) R.string.toast_bt_device_default else 0,
            subtitleText = subtitleText,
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
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val subtitleText = if (name.isNotBlank()) "$name · $battery%" else "$battery%"
        postToast(
            titleRes = R.string.toast_bt_battery,
            subtitleText = subtitleText,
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

    private fun postToast(
        @StringRes titleRes: Int,
        @StringRes subtitleRes: Int = 0,
        subtitleText: String = "",
        accentColor: Int,
        iconRes: Int
    ) {
        toastIdCounter += 1L
        CoronaEventBus.postSystemToast(
            SystemEventToast(
                id = toastIdCounter,
                titleRes = titleRes,
                subtitleRes = subtitleRes,
                subtitleText = subtitleText,
                accentColor = accentColor,
                iconRes = iconRes
            )
        )
    }
}
