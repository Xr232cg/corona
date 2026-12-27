package com.xr232cg.corona.island

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.sin

class MiniMediaStatusView(context: Context) : View(context) {

    private var isPlayingState = false
    private var isBufferingState = false
    private var animPhase = 0f

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1100L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            animPhase = it.animatedValue as Float
            invalidate()
        }
    }

    private val staticBarFractions = floatArrayOf(0.45f, 0.9f, 0.6f, 0.78f)
    private val phaseOffsets = floatArrayOf(0f, 1.3f, 2.5f, 3.8f)

    fun setStatus(isPlaying: Boolean, isBuffering: Boolean, color: Int = Color.WHITE) {
        val changed = isPlayingState != isPlaying || isBufferingState != isBuffering || barPaint.color != color
        isPlayingState = isPlaying
        isBufferingState = isBuffering
        barPaint.color = color
        if (changed) {
            syncAnimationState()
            invalidate()
        }
    }

    private fun syncAnimationState() {
        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        val shouldAnimate = isAttachedToWindow &&
            visibility == VISIBLE &&
            animScale > 0f &&
            (isPlayingState || isBufferingState)

        if (shouldAnimate) {
            if (!animator.isStarted) animator.start()
        } else {
            if (animator.isStarted) animator.cancel()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimationState()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.cancel()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimationState()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = dpToPx(22f)
        val desiredH = dpToPx(18f)
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )

        when {
            isPlayingState -> {
                barPaint.alpha = 255
                val barCount = 4
                val barW = w * 0.14f
                val gap = (w - barW * barCount) / (barCount + 1)
                val maxBarH = h * 0.78f
                val minBarH = h * 0.24f
                val radius = barW / 2f

                for (i in 0 until barCount) {
                    val frac = if (animScale > 0f) {
                        0.5f + 0.5f * sin((animPhase + phaseOffsets[i]).toDouble()).toFloat()
                    } else {
                        staticBarFractions[i]
                    }
                    val barH = minBarH + (maxBarH - minBarH) * frac
                    val left = gap + i * (barW + gap)
                    val top = (h - barH) / 2f
                    canvas.drawRoundRect(left, top, left + barW, top + barH, radius, radius, barPaint)
                }
            }
            isBufferingState -> {
                val dotCount = 3
                val dotR = w * 0.09f
                val gap = (w - dotR * 2f * dotCount) / (dotCount + 1)
                val cy = h / 2f
                for (i in 0 until dotCount) {
                    val alphaFrac = if (animScale > 0f) {
                        0.35f + 0.65f * (0.5f + 0.5f * sin((animPhase + i * 1.4f).toDouble()).toFloat())
                    } else {
                        0.75f
                    }
                    barPaint.alpha = (255 * alphaFrac).toInt().coerceIn(60, 255)
                    val cx = gap + dotR + i * (dotR * 2f + gap)
                    canvas.drawCircle(cx, cy, dotR, barPaint)
                }
            }
            else -> {
                barPaint.alpha = 230
                val barW = w * 0.18f
                val barH = h * 0.58f
                val gap = w * 0.18f
                val totalW = barW * 2f + gap
                val startX = (w - totalW) / 2f
                val top = (h - barH) / 2f
                val radius = barW / 2f
                canvas.drawRoundRect(startX, top, startX + barW, top + barH, radius, radius, barPaint)
                canvas.drawRoundRect(
                    startX + barW + gap,
                    top,
                    startX + barW * 2f + gap,
                    top + barH,
                    radius,
                    radius,
                    barPaint
                )
            }
        }
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
