package com.xr232cg.corona.island

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.View
import com.xr232cg.corona.core.bus.BatteryState

class EnergyRingView(context: Context) : View(context) {

    private var batteryState = BatteryState()
    private var thicknessPx = dpToPx(2.5f)
    private val arcRect = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#33FFFFFF")
        strokeWidth = thicknessPx
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#34C759")
        strokeWidth = thicknessPx
    }

    fun updateBatteryState(state: BatteryState) {
        if (batteryState == state) return
        batteryState = state
        ringPaint.color = resolveRingColor(state)
        invalidate()
    }

    fun updateThicknessDp(thicknessDp: Float) {
        val nextPx = dpToPx(thicknessDp.coerceIn(1f, 8f))
        if (thicknessPx != nextPx) {
            thicknessPx = nextPx
            trackPaint.strokeWidth = nextPx
            ringPaint.strokeWidth = nextPx
            updateArcRect(width, height)
            invalidate()
        }
    }

    private fun resolveRingColor(state: BatteryState): Int = when {
        state.isFastCharging -> Color.parseColor("#0A84FF")
        state.isCharging -> Color.parseColor("#30D158")
        state.levelPct <= 15 -> Color.parseColor("#FF453A")
        state.levelPct <= 30 -> Color.parseColor("#FF9F0A")
        else -> Color.parseColor("#34C759")
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateArcRect(w, h)
    }

    private fun updateArcRect(w: Int, h: Int) {
        val half = thicknessPx / 2f + dpToPx(0.5f)
        arcRect.set(half, half, (w - half).coerceAtLeast(half), (h - half).coerceAtLeast(half))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        canvas.drawOval(arcRect, trackPaint)
        val sweep = (batteryState.levelPct.coerceIn(0, 100) / 100f) * 360f
        if (sweep > 0f) {
            canvas.drawArc(arcRect, -90f, sweep, false, ringPaint)
        }
    }

    private fun dpToPx(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
}
