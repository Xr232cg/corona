package com.xr232cg.corona.core.util

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

object CoronaHaptics {

    fun tick(context: Context, view: View? = null, enabled: Boolean = true) {
        if (!enabled) return
        if (tryVibrate(context, isConfirm = false)) return
        view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(context: Context, view: View? = null, enabled: Boolean = true) {
        if (!enabled) return
        if (tryVibrate(context, isConfirm = true)) return
        view?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun tryVibrate(context: Context, isConfirm: Boolean): Boolean {
        return runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return false

            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(
                    if (isConfirm) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
                )
            } else {
                VibrationEffect.createOneShot(if (isConfirm) 18L else 10L, VibrationEffect.DEFAULT_AMPLITUDE)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
                vibrator.vibrate(effect, attrs)
            } else {
                vibrator.vibrate(effect)
            }
            true
        }.getOrDefault(false)
    }
}
