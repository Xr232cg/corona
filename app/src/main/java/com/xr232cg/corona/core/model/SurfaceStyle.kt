package com.xr232cg.corona.core.model

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.WindowManager
import androidx.core.graphics.ColorUtils

enum class SurfaceStyle {
    MINIMAL,
    FROSTED_GLASS,
    RETRO_3D;

    companion object {
        fun fromName(raw: String?): SurfaceStyle {
            if (raw.isNullOrBlank()) return MINIMAL
            return entries.firstOrNull { it.name == raw } ?: MINIMAL
        }
    }
}

object SurfaceStyleCompat {

    fun isCrossWindowBlurSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.isCrossWindowBlurEnabled == true
        }.getOrDefault(false)
    }

    fun applyAlpha(color: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    /** Retro 3D: light bevel color for top-left highlight edge. */
    fun retroHighlight(baseColor: Int, amount: Float = 0.24f): Int =
        ColorUtils.blendARGB(baseColor, Color.WHITE, amount.coerceIn(0f, 1f))

    /** Retro 3D: dark bevel color for bottom-right shadow edge. */
    fun retroShadow(baseColor: Int, amount: Float = 0.36f): Int =
        ColorUtils.blendARGB(baseColor, Color.BLACK, amount.coerceIn(0f, 1f))

    /** Retro 3D: extruded side wall color behind the main face. */
    fun retroExtrusion(baseColor: Int, amount: Float = 0.56f): Int =
        ColorUtils.blendARGB(baseColor, Color.BLACK, amount.coerceIn(0f, 1f))

    /** Frosted glass refraction border highlight (top-left). */
    fun glassBorderStart(alphaFraction: Float = 0.40f): Int =
        applyAlpha(Color.WHITE, alphaFraction)

    /** Frosted glass refraction border tail (bottom-right). */
    fun glassBorderEnd(alphaFraction: Float = 0.08f): Int =
        applyAlpha(Color.WHITE, alphaFraction)
}
