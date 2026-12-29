package com.xr232cg.corona.pie

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.View
import com.xr232cg.corona.core.model.PieSide
import kotlin.math.abs

class EdgeHandleView(
    context: Context,
    private val side: PieSide,
    private val onOpenPie: (side: PieSide, anchorRawY: Float) -> Unit,
    private val onPointerMove: (rawX: Float, rawY: Float) -> Unit,
    private val onPointerUp: (rawX: Float, rawY: Float, cancelled: Boolean) -> Unit
) : View(context) {

    private val density = resources.displayMetrics.density
    private var handleAlpha = 0.22f
    private var barWidthPx = 4f * density
    private var barRadiusPx = barWidthPx * 0.5f

    private var downRawX = 0f
    private var downRawY = 0f
    private var pieOpened = false
    private val triggerDistPx = 14f * density

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val barRect = RectF()
    private val exclusionRect = Rect()
    private val exclusionList = listOf(exclusionRect)

    fun setHandleAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0f, 0.8f)
        if (handleAlpha != clamped) {
            handleAlpha = clamped
            invalidate()
        }
    }

    fun setBarThicknessDp(thicknessDp: Float) {
        val nextPx = thicknessDp.coerceIn(2f, 12f) * density
        if (barWidthPx != nextPx) {
            barWidthPx = nextPx
            barRadiusPx = nextPx * 0.5f
            invalidate()
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && width > 0 && height > 0) {
            exclusionRect.set(0, 0, width, height)
            systemGestureExclusionRects = exclusionList
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                pieOpened = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pieOpened) {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    val inward = if (side == PieSide.LEFT) dx > 0f else dx < 0f
                    if (inward && abs(dx) >= triggerDistPx && abs(dx) > abs(dy) * 1.1f) {
                        pieOpened = true
                        onOpenPie(side, downRawY)
                        onPointerMove(event.rawX, event.rawY)
                    }
                } else {
                    onPointerMove(event.rawX, event.rawY)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (pieOpened) {
                    pieOpened = false
                    onPointerUp(event.rawX, event.rawY, false)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (pieOpened) {
                    pieOpened = false
                    onPointerUp(event.rawX, event.rawY, true)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (handleAlpha <= 0.01f) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val barH = h * 0.56f
        val top = (h - barH) * 0.5f
        val inset = 2f * density
        val maxBarW = (w - inset * 2f).coerceAtLeast(2f)
        val drawW = barWidthPx.coerceAtMost(maxBarW)
        val left = if (side == PieSide.LEFT) inset else w - inset - drawW
        barRect.set(left, top, left + drawW, top + barH)
        barPaint.alpha = (handleAlpha * 255f).toInt().coerceIn(0, 204)
        canvas.drawRoundRect(barRect, drawW * 0.5f, drawW * 0.5f, barPaint)
    }
}
