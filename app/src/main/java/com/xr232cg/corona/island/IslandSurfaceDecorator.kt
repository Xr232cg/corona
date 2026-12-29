package com.xr232cg.corona.island

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import com.xr232cg.corona.core.model.SurfaceStyle
import com.xr232cg.corona.core.model.SurfaceStyleCompat
import com.xr232cg.corona.core.util.CoronaHaptics

/**
 * Decouples Dynamic Island surface styling (MINIMAL / FROSTED_GLASS / RETRO_3D)
 * from DynamicIslandView layout, touch handling, and state logic.
 * Zero allocations inside draw().
 */
class IslandCapsuleDrawable(private val density: Float) : Drawable() {

    var style: SurfaceStyle = SurfaceStyle.MINIMAL
    var cornerRadiusPx: Float = 24f * density
    var glassOpacity: Float = 0.76f
    var retroDepthDp: Float = 3f
    var isExpanded: Boolean = false
    var accentGlowColor: Int = Color.TRANSPARENT
    var accentGlowWidthPx: Float = 0f

    private val rect = RectF()
    private val insetRect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val extrusionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private var glassBorderShader: LinearGradient? = null
    private var glassSheenShader: LinearGradient? = null
    private var retroBevelShader: LinearGradient? = null
    private var shaderW = -1
    private var shaderH = -1

    fun updateStyle(
        nextStyle: SurfaceStyle,
        cornerRadiusPx: Float,
        glassOpacity: Float,
        retroDepthDp: Float,
        isExpanded: Boolean,
        accentGlowColor: Int,
        accentGlowWidthPx: Float
    ) {
        this.style = nextStyle
        this.cornerRadiusPx = cornerRadiusPx
        this.glassOpacity = glassOpacity.coerceIn(0.45f, 0.95f)
        this.retroDepthDp = retroDepthDp.coerceIn(1.5f, 5f)
        this.isExpanded = isExpanded
        this.accentGlowColor = accentGlowColor
        this.accentGlowWidthPx = accentGlowWidthPx
        rebuildShaders(bounds.width(), bounds.height())
        invalidateSelf()
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rebuildShaders(bounds.width(), bounds.height())
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        if (w == shaderW && h == shaderH && glassBorderShader != null && retroBevelShader != null) return
        shaderW = w
        shaderH = h
        val fw = w.toFloat()
        val fh = h.toFloat()
        glassBorderShader = LinearGradient(
            0f, 0f, fw, fh,
            SurfaceStyleCompat.glassBorderStart(0.42f),
            SurfaceStyleCompat.glassBorderEnd(0.08f),
            Shader.TileMode.CLAMP
        )
        glassSheenShader = LinearGradient(
            0f, 0f, fw, fh * 0.65f,
            Color.parseColor("#2AFFFFFF"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        val base = Color.parseColor("#FF191B21")
        retroBevelShader = LinearGradient(
            0f, 0f, fw, fh,
            SurfaceStyleCompat.retroHighlight(base, 0.36f),
            SurfaceStyleCompat.retroShadow(base, 0.50f),
            Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        rect.set(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
        val rad = cornerRadiusPx.coerceAtMost(h * 0.5f)

        when (style) {
            SurfaceStyle.MINIMAL -> {
                fillPaint.shader = null
                fillPaint.color = Color.BLACK
                canvas.drawRoundRect(rect, rad, rad, fillPaint)
                if (accentGlowWidthPx > 0f && accentGlowColor != Color.TRANSPARENT) {
                    val half = accentGlowWidthPx * 0.5f
                    insetRect.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                    borderPaint.shader = null
                    borderPaint.strokeWidth = accentGlowWidthPx
                    borderPaint.color = accentGlowColor
                    canvas.drawRoundRect(insetRect, (rad - half).coerceAtLeast(0f), (rad - half).coerceAtLeast(0f), borderPaint)
                }
            }

            SurfaceStyle.FROSTED_GLASS -> {
                // Keep collapsed pill deep black near cutout; expanded card becomes translucent frosted glass
                val bgAlpha = if (isExpanded) glassOpacity else 0.90f
                fillPaint.shader = null
                fillPaint.color = SurfaceStyleCompat.applyAlpha(Color.parseColor("#111319"), bgAlpha)
                canvas.drawRoundRect(rect, rad, rad, fillPaint)

                glassSheenShader?.let { s ->
                    sheenPaint.shader = s
                    canvas.drawRoundRect(rect, rad, rad, sheenPaint)
                }

                val strokeW = 1.15f * density
                val half = strokeW * 0.5f
                insetRect.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
                borderPaint.shader = glassBorderShader
                borderPaint.strokeWidth = strokeW
                borderPaint.alpha = 235
                canvas.drawRoundRect(insetRect, (rad - half).coerceAtLeast(0f), (rad - half).coerceAtLeast(0f), borderPaint)

                if (accentGlowWidthPx > 0f && accentGlowColor != Color.TRANSPARENT) {
                    borderPaint.shader = null
                    borderPaint.strokeWidth = accentGlowWidthPx
                    borderPaint.color = accentGlowColor
                    canvas.drawRoundRect(insetRect, (rad - half).coerceAtLeast(0f), (rad - half).coerceAtLeast(0f), borderPaint)
                }
            }

            SurfaceStyle.RETRO_3D -> {
                val d = (retroDepthDp * density).coerceAtMost(h * 0.14f)
                // Extruded bottom-right edge
                extrusionPaint.color = Color.parseColor("#FF050608")
                canvas.drawRoundRect(rect, rad, rad, extrusionPaint)

                // Raised main face
                insetRect.set(rect.left, rect.top, rect.right - d * 0.55f, rect.bottom - d * 0.85f)
                fillPaint.shader = null
                fillPaint.color = if (isExpanded) Color.parseColor("#FF191B21") else Color.parseColor("#FF121419")
                canvas.drawRoundRect(insetRect, rad, rad, fillPaint)

                // Bevel highlight / shadow rim
                val strokeW = 1.5f * density
                val half = strokeW * 0.5f
                insetRect.inset(half, half)
                borderPaint.shader = retroBevelShader
                borderPaint.strokeWidth = strokeW
                borderPaint.alpha = 235
                canvas.drawRoundRect(insetRect, (rad - half).coerceAtLeast(0f), (rad - half).coerceAtLeast(0f), borderPaint)

                // Recessed inner line
                insetRect.inset(2.4f * density, 2.4f * density)
                borderPaint.shader = null
                borderPaint.strokeWidth = 0.8f * density
                borderPaint.color = Color.parseColor("#20FFFFFF")
                canvas.drawRoundRect(insetRect, (rad - 3f * density).coerceAtLeast(0f), (rad - 3f * density).coerceAtLeast(0f), borderPaint)
            }
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

object IslandSurfaceDecorator {

    fun createButtonBackground(
        context: Context,
        style: SurfaceStyle,
        cornerRadiusPx: Float,
        isCircle: Boolean,
        emphasized: Boolean = false
    ): Drawable {
        val density = context.resources.displayMetrics.density
        val baseFill = when (style) {
            SurfaceStyle.MINIMAL -> if (emphasized) Color.parseColor("#38FFFFFF") else Color.parseColor("#26FFFFFF")
            SurfaceStyle.FROSTED_GLASS -> if (emphasized) Color.parseColor("#44FFFFFF") else Color.parseColor("#2EFFFFFF")
            SurfaceStyle.RETRO_3D -> if (emphasized) Color.parseColor("#FF303542") else Color.parseColor("#FF222630")
        }
        val strokeColor = when (style) {
            SurfaceStyle.MINIMAL -> Color.parseColor("#1FFFFFFF")
            SurfaceStyle.FROSTED_GLASS -> Color.parseColor("#66FFFFFF")
            SurfaceStyle.RETRO_3D -> Color.parseColor("#4DFFFFFF")
        }
        val content = GradientDrawable().apply {
            shape = if (isCircle) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            if (!isCircle) cornerRadius = cornerRadiusPx
            setColor(baseFill)
            setStroke((1.1f * density).toInt().coerceAtLeast(1), strokeColor)
        }
        val mask = GradientDrawable().apply {
            shape = if (isCircle) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            if (!isCircle) cornerRadius = cornerRadiusPx
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")), content, mask)
    }

    fun attachPressFeedback(view: View, style: SurfaceStyle) {
        val density = view.resources.displayMetrics.density
        view.setOnTouchListener { v, event ->
            val animScale = Settings.Global.getFloat(
                v.context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    CoronaHaptics.tick(v.context, v, enabled = true)
                    if (style == SurfaceStyle.RETRO_3D) {
                        v.translationY = 1.5f * density
                        v.scaleX = 0.96f
                        v.scaleY = 0.96f
                    } else if (animScale > 0f) {
                        v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80L).start()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (style == SurfaceStyle.RETRO_3D) {
                        v.translationY = 0f
                        v.scaleX = 1f
                        v.scaleY = 1f
                    } else if (animScale > 0f) {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                    }
                }
            }
            false
        }
    }
}
