package com.xr232cg.corona.pie

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.annotation.DrawableRes
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.OuterSliderType
import com.xr232cg.corona.core.model.PieActionId

object ActionRegistry {

    private var torchEnabled = false
    private var torchCallbackRegistered = false
    private val mainHandler = Handler(Looper.getMainLooper())

    fun labelRes(action: PieActionId): Int = when (action) {
        PieActionId.BACK -> R.string.pie_action_back
        PieActionId.HOME -> R.string.pie_action_home
        PieActionId.RECENTS -> R.string.pie_action_recents
        PieActionId.NOTIFICATIONS -> R.string.pie_action_notifications
        PieActionId.QUICK_SETTINGS -> R.string.pie_action_quick_settings
        PieActionId.LOCK_SCREEN -> R.string.pie_action_lock_screen
        PieActionId.TAKE_SCREENSHOT -> R.string.pie_action_screenshot
        PieActionId.POWER_DIALOG -> R.string.pie_action_power_dialog
        PieActionId.TORCH -> R.string.pie_action_torch
        PieActionId.MEDIA_PLAY_PAUSE -> R.string.pie_action_media_play_pause
        PieActionId.MEDIA_NEXT -> R.string.pie_action_media_next
        PieActionId.MEDIA_PREV -> R.string.pie_action_media_prev
        PieActionId.VOLUME_UP -> R.string.pie_action_volume_up
        PieActionId.VOLUME_DOWN -> R.string.pie_action_volume_down
        PieActionId.SPLIT_SCREEN -> R.string.pie_action_split_screen
    }

    @DrawableRes
    fun iconRes(action: PieActionId): Int = when (action) {
        PieActionId.BACK -> R.drawable.ic_corona_back
        PieActionId.HOME -> R.drawable.ic_corona_home
        PieActionId.RECENTS -> R.drawable.ic_corona_recents
        PieActionId.NOTIFICATIONS -> R.drawable.ic_corona_notifications
        PieActionId.QUICK_SETTINGS -> R.drawable.ic_corona_quick_settings
        PieActionId.LOCK_SCREEN -> R.drawable.ic_corona_lock
        PieActionId.TAKE_SCREENSHOT -> R.drawable.ic_corona_screenshot
        PieActionId.POWER_DIALOG -> R.drawable.ic_corona_power
        PieActionId.TORCH -> R.drawable.ic_corona_torch
        PieActionId.MEDIA_PLAY_PAUSE -> R.drawable.ic_corona_play_pause
        PieActionId.MEDIA_NEXT -> R.drawable.ic_corona_next
        PieActionId.MEDIA_PREV -> R.drawable.ic_corona_prev
        PieActionId.VOLUME_UP -> R.drawable.ic_corona_vol_up
        PieActionId.VOLUME_DOWN -> R.drawable.ic_corona_vol_down
        PieActionId.SPLIT_SCREEN -> R.drawable.ic_corona_split
    }

    fun shortGlyph(action: PieActionId): String = when (action) {
        PieActionId.BACK -> "‹"
        PieActionId.HOME -> "○"
        PieActionId.RECENTS -> "▢"
        PieActionId.NOTIFICATIONS -> "▾"
        PieActionId.QUICK_SETTINGS -> "⊞"
        PieActionId.LOCK_SCREEN -> "🔒"
        PieActionId.TAKE_SCREENSHOT -> "⌸"
        PieActionId.POWER_DIALOG -> "⏻"
        PieActionId.TORCH -> "☀"
        PieActionId.MEDIA_PLAY_PAUSE -> "⏯"
        PieActionId.MEDIA_NEXT -> "⏭"
        PieActionId.MEDIA_PREV -> "⏮"
        PieActionId.VOLUME_UP -> "＋"
        PieActionId.VOLUME_DOWN -> "－"
        PieActionId.SPLIT_SCREEN -> "◫"
    }

    fun actionByName(name: String): PieActionId? =
        PieActionId.entries.firstOrNull { it.name == name }

    fun execute(
        service: AccessibilityService,
        action: PieActionId,
        hideOverlayBeforeAction: () -> Unit
    ) {
        when (action) {
            PieActionId.BACK -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            PieActionId.HOME -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            PieActionId.RECENTS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            PieActionId.NOTIFICATIONS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            PieActionId.QUICK_SETTINGS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            PieActionId.POWER_DIALOG -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            PieActionId.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                }
            }
            PieActionId.TAKE_SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    hideOverlayBeforeAction()
                    mainHandler.postDelayed({
                        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                    }, 120L)
                }
            }
            PieActionId.SPLIT_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                } else {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
                }
            }
            PieActionId.TORCH -> toggleTorch(service)
            PieActionId.MEDIA_PLAY_PAUSE -> {
                val delegate = CoronaEventBus.mediaControlDelegate
                if (delegate != null) delegate.togglePlayPause()
                else dispatchMediaKey(service, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            PieActionId.MEDIA_NEXT -> {
                val delegate = CoronaEventBus.mediaControlDelegate
                if (delegate != null) delegate.skipToNext()
                else dispatchMediaKey(service, KeyEvent.KEYCODE_MEDIA_NEXT)
            }
            PieActionId.MEDIA_PREV -> {
                val delegate = CoronaEventBus.mediaControlDelegate
                if (delegate != null) delegate.skipToPrevious()
                else dispatchMediaKey(service, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            PieActionId.VOLUME_UP -> adjustMusicVolume(service, AudioManager.ADJUST_RAISE)
            PieActionId.VOLUME_DOWN -> adjustMusicVolume(service, AudioManager.ADJUST_LOWER)
        }
    }

    private fun toggleTorch(context: Context) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        ensureTorchCallback(cm)
        runCatching {
            val camId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: return
            val next = !torchEnabled
            cm.setTorchMode(camId, next)
            torchEnabled = next
        }
    }

    private fun ensureTorchCallback(cm: CameraManager) {
        if (torchCallbackRegistered) return
        runCatching {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    torchEnabled = enabled
                }
            }, mainHandler)
            torchCallbackRegistered = true
        }
    }

    private fun dispatchMediaKey(context: Context, keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun adjustMusicVolume(context: Context, direction: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }
}

object OuterSliderController {

    private var lastBrightnessToastMs = 0L

    fun labelRes(type: OuterSliderType): Int = when (type) {
        OuterSliderType.BRIGHTNESS -> R.string.pie_slider_brightness
        OuterSliderType.MEDIA_VOLUME -> R.string.pie_slider_media_volume
        OuterSliderType.VOICE_CALL_VOLUME -> R.string.pie_slider_voice_call_volume
        OuterSliderType.RING_VOLUME -> R.string.pie_slider_ring_volume
        OuterSliderType.ALARM_VOLUME -> R.string.pie_slider_alarm_volume
    }

    @DrawableRes
    fun iconRes(type: OuterSliderType): Int = when (type) {
        OuterSliderType.BRIGHTNESS -> R.drawable.ic_corona_brightness
        OuterSliderType.MEDIA_VOLUME -> R.drawable.ic_corona_media_vol
        OuterSliderType.VOICE_CALL_VOLUME -> R.drawable.ic_corona_call_vol
        OuterSliderType.RING_VOLUME -> R.drawable.ic_corona_ring_vol
        OuterSliderType.ALARM_VOLUME -> R.drawable.ic_corona_alarm_vol
    }

    fun shortGlyph(type: OuterSliderType): String = when (type) {
        OuterSliderType.BRIGHTNESS -> "☀"
        OuterSliderType.MEDIA_VOLUME -> "♪"
        OuterSliderType.VOICE_CALL_VOLUME -> "☎"
        OuterSliderType.RING_VOLUME -> "◔"
        OuterSliderType.ALARM_VOLUME -> "⏰"
    }

    fun isSliderConditionallyVisible(context: Context, type: OuterSliderType): Boolean {
        if (type != OuterSliderType.VOICE_CALL_VOLUME) return true
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val mode = am?.mode ?: AudioManager.MODE_NORMAL
        val inCallMode = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
        val hasCallActivity = CoronaEventBus.ongoingActivities.value.any { it.type == ActivityType.CALL }
        return inCallMode || hasCallActivity
    }

    fun readFraction(context: Context, type: OuterSliderType): Float {
        return when (type) {
            OuterSliderType.BRIGHTNESS -> {
                val raw = runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                }.getOrDefault(128)
                ((raw - 1).coerceIn(0, 254) / 254f)
            }
            OuterSliderType.MEDIA_VOLUME -> readStreamFraction(context, AudioManager.STREAM_MUSIC)
            OuterSliderType.VOICE_CALL_VOLUME -> readStreamFraction(context, AudioManager.STREAM_VOICE_CALL)
            OuterSliderType.RING_VOLUME -> readStreamFraction(context, AudioManager.STREAM_RING)
            OuterSliderType.ALARM_VOLUME -> readStreamFraction(context, AudioManager.STREAM_ALARM)
        }
    }

    fun writeFraction(context: Context, type: OuterSliderType, fraction: Float): Int {
        val clamped = fraction.coerceIn(0f, 1f)
        when (type) {
            OuterSliderType.BRIGHTNESS -> {
                if (!Settings.System.canWrite(context)) {
                    val now = System.currentTimeMillis()
                    if (now - lastBrightnessToastMs > 2500L) {
                        lastBrightnessToastMs = now
                        Toast.makeText(
                            context,
                            context.getString(R.string.pie_write_settings_required),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return (readFraction(context, type) * 100f).toInt()
                }
                val target = (1 + (clamped * 254f).toInt()).coerceIn(1, 255)
                runCatching {
                    val cr = context.contentResolver
                    val curMode = Settings.System.getInt(
                        cr,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                    )
                    if (curMode != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) {
                        Settings.System.putInt(
                            cr,
                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        )
                    }
                    val prev = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, -1)
                    if (prev != target) {
                        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, target)
                    }
                }
                return ((target - 1) * 100f / 254f).toInt().coerceIn(0, 100)
            }
            OuterSliderType.MEDIA_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_MUSIC, clamped)
            OuterSliderType.VOICE_CALL_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_VOICE_CALL, clamped)
            OuterSliderType.RING_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_RING, clamped)
            OuterSliderType.ALARM_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_ALARM, clamped)
        }
        return (clamped * 100f).toInt().coerceIn(0, 100)
    }

    private fun readStreamFraction(context: Context, stream: Int): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0f
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) am.getStreamMinVolume(stream) else 0
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(min + 1)
        val cur = am.getStreamVolume(stream).coerceIn(min, max)
        return (cur - min).toFloat() / (max - min).toFloat()
    }

    private fun writeStreamFraction(context: Context, stream: Int, fraction: Float) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) am.getStreamMinVolume(stream) else 0
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(min + 1)
        val target = (min + kotlin.math.round(fraction * (max - min))).toInt().coerceIn(min, max)
        val cur = am.getStreamVolume(stream)
        if (cur != target) {
            runCatching { am.setStreamVolume(stream, target, 0) }
        }
    }
}
