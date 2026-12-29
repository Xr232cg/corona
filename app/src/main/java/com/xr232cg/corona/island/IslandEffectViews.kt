package com.xr232cg.corona.island

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import com.xr232cg.corona.core.bus.AssistantWaveState
import com.xr232cg.corona.core.bus.UnlockAnimState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * High-contrast Canvas view for Face / Fingerprint unlock feedback (SCANNING / UNLOCKED).
 * Strictly zero allocations inside onDraw().
 */
class UnlockAnimView(context: Context) : View(context) {

    private var state: UnlockAnimState = UnlockAnimState.NONE
    private var scanPhase = 0f
    private var unlockProgress = 0f
    private var cachedAnimScale = 1f

    private val density = resources.displayMetrics.density
    private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8CD6FF")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5EC8FF")
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
    }
    private val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#34C759")
        style = Paint.Style.FILL
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val lockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D8F0FF")
        style = Paint.Style.STROKE
        strokeWidth = 2.1f * density
        strokeCap = Paint.Cap.ROUND
    }

    private val lockRect = RectF()
    private val shackleRect = RectF()
    private val checkPath = Path()

    private val scanAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1350L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            scanPhase = it.animatedValue as Float
            invalidate()
        }
    }

    private val unlockAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 650L
        interpolator = LinearInterpolator()
        addUpdateListener {
            unlockProgress = it.animatedValue as Float
            invalidate()
        }
    }

    fun setState(nextState: UnlockAnimState) {
        val enteringUnlocked = nextState == UnlockAnimState.UNLOCKED
        if (state == nextState && !enteringUnlocked) return
        state = nextState
        refreshAnimScale()
        scanAnimator.cancel()
        unlockAnimator.cancel()

        when (nextState) {
            UnlockAnimState.SCANNING -> {
                if (cachedAnimScale > 0f && isAttachedToWindow && visibility == VISIBLE) {
                    scanAnimator.start()
                }
            }
            UnlockAnimState.UNLOCKED -> {
                if (cachedAnimScale > 0f) {
                    unlockProgress = 0f
                    if (isAttachedToWindow && visibility == VISIBLE) {
                        unlockAnimator.start()
                    } else {
                        unlockProgress = 1f
                    }
                } else {
                    unlockProgress = 1f
                }
            }
            UnlockAnimState.NONE -> {
                unlockProgress = 0f
            }
        }
        invalidate()
    }

    private fun refreshAnimScale() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refreshAnimScale()
        when (state) {
            UnlockAnimState.SCANNING -> {
                if (cachedAnimScale > 0f && !scanAnimator.isStarted) scanAnimator.start()
            }
            UnlockAnimState.UNLOCKED -> {
                if (cachedAnimScale <= 0f) {
                    unlockProgress = 1f
                    invalidate()
                } else if (unlockProgress < 1f && !unlockAnimator.isStarted) {
                    unlockAnimator.start()
                }
            }
            UnlockAnimState.NONE -> Unit
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scanAnimator.cancel()
        unlockAnimator.cancel()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility != VISIBLE) {
            scanAnimator.cancel()
            unlockAnimator.cancel()
        } else {
            refreshAnimScale()
            when (state) {
                UnlockAnimState.SCANNING -> {
                    if (cachedAnimScale > 0f && !scanAnimator.isStarted) scanAnimator.start()
                }
                UnlockAnimState.UNLOCKED -> {
                    if (cachedAnimScale <= 0f) {
                        unlockProgress = 1f
                        invalidate()
                    } else if (unlockProgress < 1f && !unlockAnimator.isStarted) {
                        unlockProgress = 0f
                        unlockAnimator.start()
                    }
                }
                UnlockAnimState.NONE -> Unit
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            34f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = min(w, h) * 0.42f

        when (state) {
            UnlockAnimState.SCANNING -> {
                val pulse = if (cachedAnimScale > 0f) 0.5f + 0.5f * sin(scanPhase.toDouble()).toFloat() else 0.5f
                ringPaint.alpha = (80 + (120 * pulse).toInt()).coerceIn(60, 210)
                val ringR = r * (0.72f + 0.24f * pulse)
                canvas.drawCircle(cx, cy, ringR, ringPaint)

                // 4 corner scanner brackets
                val box = r * 0.88f
                val cornerLen = box * 0.44f
                val l = cx - box
                val t = cy - box
                val ri = cx + box
                val b = cy + box
                bracketPaint.alpha = 240
                canvas.drawLine(l, t, l + cornerLen, t, bracketPaint)
                canvas.drawLine(l, t, l, t + cornerLen, bracketPaint)
                canvas.drawLine(ri, t, ri - cornerLen, t, bracketPaint)
                canvas.drawLine(ri, t, ri, t + cornerLen, bracketPaint)
                canvas.drawLine(l, b, l + cornerLen, b, bracketPaint)
                canvas.drawLine(l, b, l, b - cornerLen, bracketPaint)
                canvas.drawLine(ri, b, ri - cornerLen, b, bracketPaint)
                canvas.drawLine(ri, b, ri, b - cornerLen, bracketPaint)

                // Subtle center lock icon
                val lockW = r * 0.52f
                val lockH = r * 0.40f
                lockRect.set(cx - lockW * 0.5f, cy - lockH * 0.2f, cx + lockW * 0.5f, cy + lockH * 0.8f)
                shackleRect.set(
                    cx - lockW * 0.30f,
                    cy - lockH * 0.72f,
                    cx + lockW * 0.30f,
                    cy - lockH * 0.1f
                )
                lockPaint.alpha = 215
                canvas.drawRoundRect(lockRect, 2.2f * density, 2.2f * density, lockPaint)
                canvas.drawArc(shackleRect, 180f, 180f, false, lockPaint)
            }
            UnlockAnimState.UNLOCKED -> {
                // Stage 1 (0.0..0.35): emerald circle expands with subtle overshoot
                val stage1 = (unlockProgress / 0.35f).coerceIn(0f, 1f)
                val bounceScale = if (stage1 < 1f) {
                    0.3f + 0.78f * stage1
                } else {
                    val settle = ((unlockProgress - 0.35f) / 0.2f).coerceIn(0f, 1f)
                    1.08f - 0.08f * settle
                }
                val circleR = r * 0.94f * bounceScale
                circleFillPaint.alpha = (180 + (75 * stage1).toInt()).coerceIn(180, 255)
                canvas.drawCircle(cx, cy, circleR, circleFillPaint)

                // Stage 2 (0.35..1.0): crisp white checkmark path drawn progressively
                val checkP = ((unlockProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                if (checkP > 0f) {
                    val x1 = cx - r * 0.40f
                    val y1 = cy + r * 0.02f
                    val x2 = cx - r * 0.12f
                    val y2 = cy + r * 0.30f
                    val x3 = cx + r * 0.42f
                    val y3 = cy - r * 0.28f

                    checkPath.rewind()
                    checkPath.moveTo(x1, y1)
                    if (checkP <= 0.42f) {
                        val f = checkP / 0.42f
                        checkPath.lineTo(x1 + (x2 - x1) * f, y1 + (y2 - y1) * f)
                    } else {
                        checkPath.lineTo(x2, y2)
                        val f = ((checkP - 0.42f) / 0.58f).coerceIn(0f, 1f)
                        checkPath.lineTo(x2 + (x3 - x2) * f, y2 + (y3 - y2) * f)
                    }
                    canvas.drawPath(checkPath, checkPaint)
                }
            }
            UnlockAnimState.NONE -> Unit
        }
    }
}

/**
 * Procedural multi-band colored waveform for Voice Assistant (LISTENING / SPEAKING).
 * Does NOT capture the microphone; strictly zero allocations inside onDraw().
 */
class AssistantWaveformView(context: Context) : View(context) {

    private var state: AssistantWaveState = AssistantWaveState.NONE
    private var animPhase = 0f
    private var cachedAnimScale = 1f

    private val barCount = 9
    private val barFractions = floatArrayOf(0.28f, 0.52f, 0.78f, 0.96f, 0.68f, 0.92f, 0.64f, 0.46f, 0.26f)
    private val barFreqs = floatArrayOf(1.0f, 1.35f, 1.75f, 1.2f, 1.9f, 1.45f, 1.6f, 1.25f, 1.1f)
    private val barPhases = floatArrayOf(0.0f, 0.8f, 1.7f, 2.4f, 3.1f, 3.9f, 4.6f, 5.2f, 5.9f)

    private val listeningColors = intArrayOf(
        Color.parseColor("#00E5FF"),
        Color.parseColor("#0A84FF"),
        Color.parseColor("#BF5AF2")
    )
    private val speakingColors = intArrayOf(
        Color.parseColor("#FF9F0A"),
        Color.parseColor("#FF375F"),
        Color.parseColor("#BF5AF2"),
        Color.WHITE
    )

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val barRect = RectF()
    private var currentShader: LinearGradient? = null
    private var shaderState: AssistantWaveState = AssistantWaveState.NONE
    private var shaderWidth = 0

    private val animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1200L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            animPhase = it.animatedValue as Float
            invalidate()
        }
    }

    fun setState(nextState: AssistantWaveState) {
        if (state == nextState) return
        state = nextState
        rebuildShaderIfNeeded()
        syncAnimationState()
        invalidate()
    }

    private fun refreshAnimScale() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }

    private fun rebuildShaderIfNeeded() {
        if (width <= 0 || state == AssistantWaveState.NONE) return
        if (shaderState == state && shaderWidth == width && currentShader != null) return
        val colors = if (state == AssistantWaveState.SPEAKING) speakingColors else listeningColors
        currentShader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            0f,
            colors,
            null,
            Shader.TileMode.CLAMP
        )
        barPaint.shader = currentShader
        shaderState = state
        shaderWidth = width
    }

    private fun syncAnimationState() {
        refreshAnimScale()
        val shouldRun = isAttachedToWindow &&
            visibility == VISIBLE &&
            cachedAnimScale > 0f &&
            state != AssistantWaveState.NONE
        if (shouldRun) {
            if (!animator.isStarted) animator.start()
        } else {
            if (animator.isStarted) animator.cancel()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaderIfNeeded()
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
        val desiredW = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            72f,
            resources.displayMetrics
        ).toInt()
        val desiredH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            24f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (state == AssistantWaveState.NONE) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val barW = w / (barCount * 1.9f)
        val gap = (w - barW * barCount) / (barCount + 1)
        val minBarH = h * 0.22f
        val maxBarH = h * 0.90f
        val radius = barW * 0.5f

        for (i in 0 until barCount) {
            val centerWeight = 1f - (kotlin.math.abs(i - (barCount - 1) * 0.5f) / (barCount * 0.55f))
            val frac = if (cachedAnimScale > 0f) {
                val primary = 0.5f + 0.5f * sin((animPhase * barFreqs[i] + barPhases[i]).toDouble()).toFloat()
                val secondary = if (state == AssistantWaveState.SPEAKING) {
                    0.5f + 0.5f * cos((animPhase * 2.1f + barPhases[i]).toDouble()).toFloat()
                } else {
                    primary
                }
                (0.22f + 0.78f * (primary * 0.65f + secondary * 0.35f) * centerWeight.coerceIn(0.45f, 1f))
            } else {
                barFractions[i]
            }
            val barH = minBarH + (maxBarH - minBarH) * frac
            val left = gap + i * (barW + gap)
            val top = (h - barH) * 0.5f
            barRect.set(left, top, left + barW, top + barH)
            canvas.drawRoundRect(barRect, radius, radius, barPaint)
        }
    }
}

/**
 * Lightweight pulsing red dot for ActivityType.RECORDING.
 * Strictly zero allocations inside onDraw().
 */
class RecordingDotView(context: Context) : View(context) {

    private var pulse = 1f
    private var cachedAnimScale = 1f
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF453A")
        style = Paint.Style.FILL
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF453A")
        style = Paint.Style.FILL
    }

    private val animator = ValueAnimator.ofFloat(0.45f, 1f).apply {
        duration = 750L
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            pulse = it.animatedValue as Float
            invalidate()
        }
    }

    private fun syncAnimationState() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        val shouldRun = isAttachedToWindow && visibility == VISIBLE && cachedAnimScale > 0f
        if (shouldRun) {
            if (!animator.isStarted) animator.start()
        } else {
            animator.cancel()
            pulse = 0.9f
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
        val size = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            14f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val maxR = min(width, height) * 0.48f
        haloPaint.alpha = (95 * pulse).toInt().coerceIn(25, 110)
        canvas.drawCircle(cx, cy, maxR * (0.68f + 0.30f * pulse), haloPaint)
        corePaint.alpha = (180 + (75 * pulse).toInt()).coerceIn(170, 255)
        canvas.drawCircle(cx, cy, maxR * 0.52f, corePaint)
    }
}
