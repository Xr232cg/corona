package com.xr232cg.corona.island

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.provider.Settings
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

class MediaWaveSeekBar(context: Context) : View(context) {

    interface OnSeekListener {
        fun onStartTracking(seekBar: MediaWaveSeekBar)
        fun onProgressChanged(seekBar: MediaWaveSeekBar, progress: Int, fromUser: Boolean)
        fun onStopTracking(seekBar: MediaWaveSeekBar, progress: Int)
    }

    companion object {
        const val STYLE_WAVE = "WAVE"
        const val STYLE_PILL = "PILL"
        private const val TWO_PI = (2.0 * PI).toFloat()
    }

    var onSeekListener: OnSeekListener? = null

    private var maxValue = 100
    private var progressValue = 0
    private var isPlayingState = false
    private var progressStyle = STYLE_WAVE
    private var accentColor = Color.WHITE
    private var isDragging = false

    private var wavePhase = 0f
    private var waveAmplitudeFraction = 0f
    private var thumbScale = 1f
    private var cachedAnimScale = 1f

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#47FFFFFF")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val wavePath = Path()

    private val wavePhaseAnimator = ValueAnimator.ofFloat(0f, TWO_PI).apply {
        duration = 1400L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            wavePhase = it.animatedValue as Float
            invalidate()
        }
    }

    private val ampAnimator = ValueAnimator().apply {
        duration = 260L
        addUpdateListener {
            waveAmplitudeFraction = it.animatedValue as Float
            invalidate()
        }
    }

    private val thumbAnimator = ValueAnimator().apply {
        duration = 160L
        addUpdateListener {
            thumbScale = it.animatedValue as Float
            invalidate()
        }
    }

    private val density = resources.displayMetrics.density
    private val waveStrokePx = 2.6f * density
    private val trackStrokePx = 2.6f * density
    private val pillStrokePx = 5.5f * density
    private val baseThumbRadiusPx = 5.2f * density
    private val baseGlowRadiusPx = 10.5f * density
    private val maxWaveAmpPx = 4.2f * density
    private val waveLengthPx = 22f * density
    private val horizontalInsetPx = 10f * density
    private val waveStepPx = 3f * density

    init {
        isClickable = true
        refreshAnimScale()
    }

    fun setMax(max: Int) {
        val safeMax = max.coerceAtLeast(1)
        if (maxValue != safeMax) {
            maxValue = safeMax
            if (progressValue > maxValue) progressValue = maxValue
            invalidate()
        }
    }

    fun getMax(): Int = maxValue

    fun setProgress(progress: Int) {
        val clamped = progress.coerceIn(0, maxValue)
        if (progressValue != clamped) {
            progressValue = clamped
            onSeekListener?.onProgressChanged(this, clamped, false)
            invalidate()
        }
    }

    fun getProgress(): Int = progressValue

    fun setAccentColor(color: Int) {
        if (accentColor != color) {
            accentColor = color
            activePaint.color = color
            glowPaint.color = color
            invalidate()
        }
    }

    fun setStyle(style: String) {
        val normalized = if (style == STYLE_PILL) STYLE_PILL else STYLE_WAVE
        if (progressStyle != normalized) {
            progressStyle = normalized
            syncAnimationState()
            invalidate()
        }
    }

    fun setPlaying(playing: Boolean) {
        if (isPlayingState != playing) {
            isPlayingState = playing
            refreshAnimScale()
            animateWaveAmplitude(if (playing && progressStyle == STYLE_WAVE) 1f else 0f)
            syncAnimationState()
            invalidate()
        }
    }

    private fun refreshAnimScale() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }

    private fun animateWaveAmplitude(target: Float) {
        ampAnimator.cancel()
        if (cachedAnimScale <= 0f) {
            waveAmplitudeFraction = 0f
            return
        }
        ampAnimator.setFloatValues(waveAmplitudeFraction, target)
        ampAnimator.start()
    }

    private fun animateThumbScale(target: Float) {
        thumbAnimator.cancel()
        if (cachedAnimScale <= 0f) {
            thumbScale = target
            invalidate()
            return
        }
        thumbAnimator.setFloatValues(thumbScale, target)
        thumbAnimator.start()
    }

    private fun syncAnimationState() {
        refreshAnimScale()
        val shouldRunWave = isAttachedToWindow &&
            visibility == VISIBLE &&
            cachedAnimScale > 0f &&
            progressStyle == STYLE_WAVE &&
            isPlayingState

        if (shouldRunWave) {
            if (!wavePhaseAnimator.isStarted) {
                wavePhaseAnimator.start()
            }
            if (waveAmplitudeFraction < 0.01f && !ampAnimator.isRunning) {
                animateWaveAmplitude(1f)
            }
        } else {
            if (wavePhaseAnimator.isStarted) {
                wavePhaseAnimator.cancel()
            }
            if (cachedAnimScale <= 0f || progressStyle != STYLE_WAVE) {
                waveAmplitudeFraction = 0f
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimationState()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        wavePhaseAnimator.cancel()
        ampAnimator.cancel()
        thumbAnimator.cancel()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimationState()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            160f,
            resources.displayMetrics
        ).toInt()
        val desiredH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            26f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                isDragging = true
                refreshAnimScale()
                animateThumbScale(1.38f)
                onSeekListener?.onStartTracking(this)
                updateProgressFromX(event.x)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    updateProgressFromX(event.x)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    updateProgressFromX(event.x)
                    isDragging = false
                    animateThumbScale(1f)
                    onSeekListener?.onStopTracking(this, progressValue)
                }
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateProgressFromX(x: Float) {
        val usableW = (width - horizontalInsetPx * 2f).coerceAtLeast(1f)
        val fraction = ((x - horizontalInsetPx) / usableW).coerceIn(0f, 1f)
        val next = (fraction * maxValue).toInt().coerceIn(0, maxValue)
        if (next != progressValue) {
            progressValue = next
            onSeekListener?.onProgressChanged(this, next, true)
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= horizontalInsetPx * 2f || h <= 0f) return

        val startX = horizontalInsetPx
        val endX = w - horizontalInsetPx
        val cy = h * 0.5f
        val fraction = if (maxValue > 0) progressValue.toFloat() / maxValue.toFloat() else 0f
        val thumbX = startX + (endX - startX) * fraction

        val isPill = progressStyle == STYLE_PILL
        val stroke = if (isPill) pillStrokePx else trackStrokePx

        // Unplayed track
        trackPaint.strokeWidth = stroke
        if (thumbX < endX) {
            canvas.drawLine(thumbX, cy, endX, cy, trackPaint)
        }

        // Played segment
        activePaint.color = accentColor
        if (isPill || waveAmplitudeFraction <= 0.02f || cachedAnimScale <= 0f) {
            activePaint.strokeWidth = if (isPill) pillStrokePx else waveStrokePx
            if (thumbX > startX) {
                canvas.drawLine(startX, cy, thumbX, cy, activePaint)
            }
        } else {
            activePaint.strokeWidth = waveStrokePx
            val amp = maxWaveAmpPx * waveAmplitudeFraction
            val k = TWO_PI / waveLengthPx
            wavePath.rewind()
            var x = startX
            wavePath.moveTo(x, cy + sin((x * k - wavePhase).toDouble()).toFloat() * amp)
            x += waveStepPx
            while (x < thumbX) {
                val distToEnd = min(thumbX - x, x - startX)
                val edgeTaper = if (distToEnd < 10f * density) (distToEnd / (10f * density)).coerceIn(0f, 1f) else 1f
                val y = cy + sin((x * k - wavePhase).toDouble()).toFloat() * amp * edgeTaper
                wavePath.lineTo(x, y)
                x += waveStepPx
            }
            wavePath.lineTo(thumbX, cy)
            canvas.drawPath(wavePath, activePaint)
        }

        // Soft glow halo around thumb dot
        val glowR = baseGlowRadiusPx * thumbScale
        glowPaint.color = accentColor
        glowPaint.alpha = if (isDragging) 115 else 72
        canvas.drawCircle(thumbX, cy, glowR, glowPaint)

        // Thumb dot
        val thumbR = (if (isPill) baseThumbRadiusPx * 1.15f else baseThumbRadiusPx) * thumbScale
        thumbPaint.color = Color.WHITE
        thumbPaint.alpha = 255
        canvas.drawCircle(thumbX, cy, thumbR, thumbPaint)
    }
}
