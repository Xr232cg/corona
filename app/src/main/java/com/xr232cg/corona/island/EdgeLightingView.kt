package com.xr232cg.corona.island

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.RoundedCorner
import android.view.View
import android.view.animation.LinearInterpolator

class EdgeLightingView(context: Context) : View(context) {

    private val strokePx = dpToPx(4f)
    private var cornerRadiusPx = dpToPx(42f)
    private val edgeRect = RectF()
    private val shaderMatrix = Matrix()

    private var currentColor = Color.parseColor("#0A84FF")
    private var sweepShader: SweepGradient? = null
    private var rotationDeg = 0f
    private var animator: ValueAnimator? = null

    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
    }

    init {
        visibility = GONE
    }

    fun startEffect(color: Int, durationMs: Long, onFinished: () -> Unit) {
        animator?.cancel()

        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (animScale == 0f) {
            visibility = GONE
            onFinished()
            return
        }

        currentColor = color
        resolveCornerRadius()
        rebuildShader(width, height)
        alpha = 0f
        visibility = VISIBLE

        val safeDuration = durationMs.coerceIn(1000L, 4000L)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = safeDuration
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                val fraction = va.animatedValue as Float
                rotationDeg = fraction * 360f
                alpha = when {
                    fraction < 0.15f -> (fraction / 0.15f).coerceIn(0f, 1f)
                    fraction > 0.80f -> ((1f - fraction) / 0.20f).coerceIn(0f, 1f)
                    else -> 1f
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    alpha = 0f
                    visibility = GONE
                    if (!cancelled) {
                        onFinished()
                    }
                }
            })
            start()
        }
    }

    fun stopEffect() {
        animator?.cancel()
        animator = null
        alpha = 0f
        visibility = GONE
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resolveCornerRadius()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resolveCornerRadius()
        val half = strokePx / 2f
        edgeRect.set(half, half, (w - half).coerceAtLeast(half), (h - half).coerceAtLeast(half))
        rebuildShader(w, h)
    }

    private fun resolveCornerRadius() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius
            if (radius != null && radius > 0) {
                cornerRadiusPx = radius.toFloat()
                return
            }
        }
        cornerRadiusPx = dpToPx(42f)
    }

    private fun rebuildShader(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val transparent = Color.TRANSPARENT
        val glowMid = Color.argb(
            180,
            Color.red(currentColor),
            Color.green(currentColor),
            Color.blue(currentColor)
        )
        sweepShader = SweepGradient(
            w / 2f,
            h / 2f,
            intArrayOf(transparent, glowMid, currentColor, glowMid, transparent, transparent),
            floatArrayOf(0f, 0.12f, 0.25f, 0.38f, 0.50f, 1f)
        )
        edgePaint.shader = sweepShader
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (visibility != VISIBLE || width <= 0 || height <= 0) return
        val shader = sweepShader ?: return
        shaderMatrix.setRotate(rotationDeg, width / 2f, height / 2f)
        shader.setLocalMatrix(shaderMatrix)
        canvas.drawRoundRect(edgeRect, cornerRadiusPx, cornerRadiusPx, edgePaint)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }

    private fun dpToPx(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
}
