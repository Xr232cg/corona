package com.xr232cg.corona.island

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import com.xr232cg.corona.core.data.IslandConfig

class DynamicIslandView(
    context: Context,
    private val onSizeChanged: (widthPx: Int, heightPx: Int) -> Unit
) : FrameLayout(context) {

    private var currentConfig = IslandConfig()
    private var isExpanded = false
    private var currentWidthPx = dpToPx(currentConfig.widthDp)
    private var currentHeightPx = dpToPx(currentConfig.heightDp)

    private val bgDrawable = GradientDrawable().apply {
        setColor(Color.BLACK)
        cornerRadius = dpToPx(currentConfig.cornerRadiusDp).toFloat()
    }

    private val label = TextView(context).apply {
        text = ""
        setTextColor(Color.WHITE)
        textSize = 13f
        gravity = Gravity.CENTER
        setPadding(dpToPx(16f), 0, dpToPx(16f), 0)
    }

    init {
        background = bgDrawable
        addView(label, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        setOnClickListener { toggleExpand() }
    }

    fun applyConfig(config: IslandConfig) {
        currentConfig = config
        bgDrawable.cornerRadius = dpToPx(config.cornerRadiusDp).toFloat()
        if (!isExpanded) {
            currentWidthPx = dpToPx(config.widthDp)
            currentHeightPx = dpToPx(config.heightDp)
            onSizeChanged(currentWidthPx, currentHeightPx)
        }
    }

    private fun toggleExpand() {
        isExpanded = !isExpanded
        val targetW = dpToPx(if (isExpanded) 320f else currentConfig.widthDp)
        val targetH = dpToPx(if (isExpanded) 88f else currentConfig.heightDp)
        label.text = if (isExpanded) "Corona Island 已啟動\n點擊收合" else ""

        // 系統關閉動畫時直接到位，避免卡死
        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (animScale == 0f) {
            currentWidthPx = targetW
            currentHeightPx = targetH
            onSizeChanged(targetW, targetH)
            return
        }

        val startW = currentWidthPx
        val startH = currentHeightPx
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280L
            interpolator = OvershootInterpolator(0.9f)
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                currentWidthPx = (startW + (targetW - startW) * f).toInt()
                currentHeightPx = (startH + (targetH - startH) * f).toInt()
                onSizeChanged(currentWidthPx, currentHeightPx)
            }
            start()
        }
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}