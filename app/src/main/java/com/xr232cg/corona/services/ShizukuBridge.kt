package com.xr232cg.corona.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess

enum class ShizukuStatus {
    NOT_INSTALLED,
    BINDER_DEAD,
    NOT_AUTHORIZED,
    AUTHORIZED
}

object ShizukuBridge {

    const val REQUEST_CODE_SHIZUKU = 1001
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val HEADS_UP_SETTING_KEY = "heads_up_notifications_enabled"
    private const val TAG_HEADS_UP = "CoronaHeadsUp"
    private const val TAG_SHIZUKU = "CoronaShizuku"

    private val _statusFlow = MutableStateFlow(ShizukuStatus.BINDER_DEAD)
    val statusFlow: StateFlow<ShizukuStatus> = _statusFlow.asStateFlow()

    @Volatile
    private var listenersRegistered = false

    @Volatile
    private var permissionRequestInFlight = false

    private var appContext: Context? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        permissionRequestInFlight = false
        val ctx = appContext
        val status = if (ctx != null) getShizukuStatus(ctx) else ShizukuStatus.BINDER_DEAD
        _statusFlow.value = status
        Log.d(TAG_SHIZUKU, "onBinderReceived -> status=$status")
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        permissionRequestInFlight = false
        val ctx = appContext
        val status = if (ctx != null && !isShizukuInstalled(ctx)) {
            ShizukuStatus.NOT_INSTALLED
        } else {
            ShizukuStatus.BINDER_DEAD
        }
        _statusFlow.value = status
        Log.d(TAG_SHIZUKU, "onBinderDead -> status=$status")
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode != REQUEST_CODE_SHIZUKU) return@OnRequestPermissionResultListener
            permissionRequestInFlight = false
            val ctx = appContext
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            val nextStatus = if (ctx != null) getShizukuStatus(ctx) else {
                if (granted) ShizukuStatus.AUTHORIZED else ShizukuStatus.NOT_AUTHORIZED
            }
            _statusFlow.value = nextStatus
            Log.d(TAG_SHIZUKU, "onRequestPermissionResult granted=$granted nextStatus=$nextStatus")
            onPermissionResultCallback?.invoke(granted)
        }

    @Volatile
    private var onPermissionResultCallback: ((Boolean) -> Unit)? = null

    fun ensureListenersRegistered(context: Context) {
        appContext = context.applicationContext
        if (!listenersRegistered) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenersRegistered = true
            }.onFailure {
                Log.w(TAG_SHIZUKU, "Failed to register Shizuku listeners", it)
            }
        }
        refreshStatus(context)
    }

    fun setPermissionResultCallback(callback: ((Boolean) -> Unit)?) {
        onPermissionResultCallback = callback
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun getShizukuStatus(context: Context): ShizukuStatus {
        appContext = context.applicationContext
        if (!isShizukuInstalled(context)) {
            return ShizukuStatus.NOT_INSTALLED
        }
        val alive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        if (!alive) {
            return ShizukuStatus.BINDER_DEAD
        }
        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
        return if (granted) ShizukuStatus.AUTHORIZED else ShizukuStatus.NOT_AUTHORIZED
    }

    fun refreshStatus(context: Context): ShizukuStatus {
        val status = getShizukuStatus(context)
        _statusFlow.value = status
        return status
    }

    fun openShizukuApp(context: Context): Boolean {
        return runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } ?: return false
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    fun hasWriteSecureSettingsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Actively tests WRITE_SECURE_SETTINGS by reading the current heads_up_notifications_enabled
     * value and writing the exact same value back (zero side effects).
     */
    fun verifyWriteSecureSettingsActive(context: Context): Pair<Boolean, String> {
        val hasPerm = hasWriteSecureSettingsPermission(context)
        if (!hasPerm) {
            return false to "checkSelfPermission=DENIED"
        }
        return runCatching {
            val cr = context.contentResolver
            val currentVal = Settings.Global.getInt(cr, HEADS_UP_SETTING_KEY, 1)
            val writeOk = Settings.Global.putInt(cr, HEADS_UP_SETTING_KEY, currentVal)
            if (writeOk) {
                true to "OK (value=$currentVal)"
            } else {
                false to "putInt returned false"
            }
        }.getOrElse { t ->
            Log.w(TAG_HEADS_UP, "verifyWriteSecureSettingsActive failed", t)
            false to (t.javaClass.simpleName + ": " + (t.message ?: "error"))
        }
    }

    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun isShizukuPermissionGranted(): Boolean {
        return try {
            isShizukuAvailable() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Always resets permissionRequestInFlight safely on failure / cancellation / binder death
     * so subsequent retries are never permanently blocked.
     */
    fun requestShizukuPermission(
        context: Context? = appContext,
        requestCode: Int = REQUEST_CODE_SHIZUKU
    ): Boolean {
        if (context != null) {
            ensureListenersRegistered(context)
        }
        return try {
            if (!isShizukuAvailable()) {
                permissionRequestInFlight = false
                if (context != null) refreshStatus(context)
                return false
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                permissionRequestInFlight = false
                _statusFlow.value = ShizukuStatus.AUTHORIZED
                onPermissionResultCallback?.invoke(true)
                return true
            }
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                Log.d(TAG_SHIZUKU, "shouldShowRequestPermissionRationale=true, allowing retry request")
            }
            // Allow retry even if a previous request was silently dropped by the system
            permissionRequestInFlight = true
            Shizuku.requestPermission(requestCode)
            true
        } catch (t: Throwable) {
            permissionRequestInFlight = false
            Log.w(TAG_SHIZUKU, "requestShizukuPermission failed", t)
            if (context != null) refreshStatus(context)
            false
        }
    }

    fun grantWriteSecureSettingsViaShizuku(context: Context): Boolean {
        if (hasWriteSecureSettingsPermission(context)) return true
        if (!isShizukuPermissionGranted()) {
            permissionRequestInFlight = false
            refreshStatus(context)
            return false
        }

        val ok = execViaShizuku(
            arrayOf(
                "pm",
                "grant",
                context.packageName,
                Manifest.permission.WRITE_SECURE_SETTINGS
            )
        )
        permissionRequestInFlight = false
        return ok && hasWriteSecureSettingsPermission(context)
    }

    fun launchMediaOutputViaShizuku(packageName: String): Boolean {
        if (!isShizukuPermissionGranted()) return false
        val args = mutableListOf(
            "am", "broadcast",
            "-a", "com.android.systemui.action.OPEN_MEDIA_OUTPUT",
            "-p", "com.android.systemui",
            "--ez", "extra_isOccluded", "false",
            "--ei", "extra_from", "60"
        )
        if (packageName.isNotBlank()) {
            args.addAll(listOf("--es", "extra_cp_package", packageName))
        }
        return execViaShizuku(args.toTypedArray())
    }

    private fun execViaShizuku(cmd: Array<String>): Boolean {
        var process: ShizukuRemoteProcess? = null
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }

            process = method.invoke(null, cmd, null, null) as? ShizukuRemoteProcess ?: return false
            process.waitFor() == 0
        } catch (t: Throwable) {
            Log.w(TAG_SHIZUKU, "execViaShizuku failed: ${cmd.joinToString(" ")}", t)
            false
        } finally {
            process?.let { proc ->
                runCatching { proc.inputStream.close() }
                runCatching { proc.outputStream.close() }
                runCatching { proc.errorStream.close() }
                runCatching { proc.destroy() }
            }
        }
    }

    fun getHeadsUpEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(context.contentResolver, HEADS_UP_SETTING_KEY, 1) == 1
        } catch (_: Throwable) {
            true
        }
    }

    fun setHeadsUpEnabled(context: Context, enabled: Boolean): Boolean {
        val hasPerm = hasWriteSecureSettingsPermission(context)
        val shizukuGranted = isShizukuPermissionGranted()
        val prevValue = getHeadsUpEnabled(context)
        val targetInt = if (enabled) 1 else 0

        var putOk = false
        if (hasPerm) {
            putOk = try {
                Settings.Global.putInt(
                    context.contentResolver,
                    HEADS_UP_SETTING_KEY,
                    targetInt
                )
            } catch (e: SecurityException) {
                Log.w(TAG_HEADS_UP, "Settings.Global.putInt SecurityException", e)
                false
            } catch (t: Throwable) {
                Log.w(TAG_HEADS_UP, "Settings.Global.putInt failed", t)
                false
            }
        }

        var usedShizukuFallback = false
        if (!putOk && shizukuGranted) {
            usedShizukuFallback = true
            putOk = execViaShizuku(
                arrayOf("settings", "put", "global", HEADS_UP_SETTING_KEY, targetInt.toString())
            )
        }

        val readBack = getHeadsUpEnabled(context)
        Log.d(
            TAG_HEADS_UP,
            "setHeadsUpEnabled($enabled): hasPerm=$hasPerm shizukuGranted=$shizukuGranted " +
                "prev=$prevValue putOk=$putOk shizukuFallback=$usedShizukuFallback readBack=$readBack"
        )
        return putOk && readBack == enabled
    }

    fun adbGrantCommand(context: Context): String {
        return "adb shell pm grant ${context.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}"
    }
}
