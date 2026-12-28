package com.xr232cg.corona.services

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess

object ShizukuBridge {

    const val REQUEST_CODE_SHIZUKU = 1001
    private const val HEADS_UP_SETTING_KEY = "heads_up_notifications_enabled"
    private const val TAG_HEADS_UP = "CoronaHeadsUp"

    fun hasWriteSecureSettingsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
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

    fun requestShizukuPermission(requestCode: Int = REQUEST_CODE_SHIZUKU) {
        try {
            if (isShizukuAvailable() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (_: Throwable) {
        }
    }

    fun grantWriteSecureSettingsViaShizuku(context: Context): Boolean {
        if (hasWriteSecureSettingsPermission(context)) return true
        if (!isShizukuPermissionGranted()) return false

        val ok = execViaShizuku(
            arrayOf(
                "pm",
                "grant",
                context.packageName,
                Manifest.permission.WRITE_SECURE_SETTINGS
            )
        )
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
        } catch (_: Throwable) {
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
