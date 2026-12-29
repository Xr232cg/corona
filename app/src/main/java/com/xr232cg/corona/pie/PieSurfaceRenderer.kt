package com.xr232cg.corona.pie

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.xr232cg.corona.core.model.PieGlobalSettings
import com.xr232cg.corona.core.model.SurfaceStyle
import com.xr232cg.corona.core.model.SurfaceStyleCompat

interface PieSurfaceRenderer {
    fun onConfigOrSizeChanged(global: PieGlobalSettings, density: Float, blurSupported: Boolean, width: Int, height: Int)
    fun drawScrim(canvas: Canvas, width: Float, height: Float, openProgress: Float)
    fun drawCenterHub(canvas: Canvas, cx: Float, cy: Float, radius: Float, timeText: String, timeOffsetX: Float, openProgress: Float)
    fun drawSector(
        canvas: Canvas,
        sectorPath: Path,
        cx: Float,
        cy: Float,
        midAngleRad: Double,
        innerR: Float,
        outerR: Float,
        isSelected: Boolean,
        alphaFactor: Float
    )
    fun drawSliderTrackAndFill(
        canvas: Canvas,
        arcRect: RectF,
        startAngleDeg: Float,
        sweepAngleDeg: Float,
        fillStartDeg: Float,
        fillSweepDeg: Float,
        strokeWidth: Float,
        isLocked: Boolean,
        alphaFactor: Float
    )
    fun drawTooltip(canvas: Canvas, tooltipRect: RectF, text: String, openProgress: Float)

    companion object {
        fun create(style: SurfaceStyle): PieSurfaceRenderer = when (style) {
            SurfaceStyle.MINIMAL -> MinimalPieRenderer()
            SurfaceStyle.FROSTED_GLASS -> FrostedGlassPieRenderer()
            SurfaceStyle.RETRO_3D -> Retro3DPieRenderer()
        }
    }
}

private open class BasePieRenderer : PieSurfaceRenderer {
    protected var global = PieGlobalSettings()
    protected var density = 2.75f
    protected var blurSupported = false

    protected val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.BLACK }
    protected val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    protected val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    protected val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    protected val hubFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    protected val sliderTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    protected val sliderFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    protected val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    protected val tooltipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F00A0A0D")
    }
    protected val tooltipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#33FFFFFF")
    }
    protected val tooltipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    override fun onConfigOrSizeChanged(
        global: PieGlobalSettings,
        density: Float,
        blurSupported: Boolean,
        width: Int,
        height: Int
    ) {
        this.global = global
        this.density = density
        this.blurSupported = blurSupported
        borderPaint.strokeWidth = 1f * density
        tooltipBorderPaint.strokeWidth = 1f * density
        timePaint.color = global.iconColor.toInt()
        timePaint.textSize = (global.deadZoneRadiusDp * 0.31f).coerceIn(10f, 15f) * density
        tooltipTextPaint.textSize = 13f * density
    }

    override fun drawScrim(canvas: Canvas, width: Float, height: Float, openProgress: Float) {
        val alpha = (global.scrimAlpha * openProgress.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 220)
        if (alpha <= 0) return
        scrimPaint.alpha = alpha
        canvas.drawRect(0f, 0f, width, height, scrimPaint)
    }

    override fun drawCenterHub(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        timeText: String,
        timeOffsetX: Float,
        openProgress: Float
    ) {
        hubFillPaint.color = SurfaceStyleCompat.applyAlpha(global.panelBgColor.toInt(), 0.94f * openProgress)
        canvas.drawCircle(cx, cy, radius, hubFillPaint)
        borderPaint.shader = null
        borderPaint.color = SurfaceStyleCompat.applyAlpha(Color.WHITE, 0.22f * openProgress)
        canvas.drawCircle(cx, cy, radius, borderPaint)
        timePaint.alpha = (240 * openProgress).toInt().coerceIn(0, 255)
        canvas.drawText(timeText, cx + timeOffsetX, cy + timePaint.textSize * 0.34f, timePaint)
    }

    override fun drawSector(
        canvas: Canvas,
        sectorPath: Path,
        cx: Float,
        cy: Float,
        midAngleRad: Double,
        innerR: Float,
        outerR: Float,
        isSelected: Boolean,
        alphaFactor: Float
    ) {
        val base = if (isSelected) global.selectedBgColor.toInt() else global.panelBgColor.toInt()
        val a = if (isSelected) alphaFactor else global.baseSlotAlpha * alphaFactor
        fillPaint.shader = null
        fillPaint.color = SurfaceStyleCompat.applyAlpha(base, a)
        canvas.drawPath(sectorPath, fillPaint)
    }

    override fun drawSliderTrackAndFill(
        canvas: Canvas,
        arcRect: RectF,
        startAngleDeg: Float,
        sweepAngleDeg: Float,
        fillStartDeg: Float,
        fillSweepDeg: Float,
        strokeWidth: Float,
        isLocked: Boolean,
        alphaFactor: Float
    ) {
        sliderTrackPaint.strokeWidth = strokeWidth
        sliderTrackPaint.color = SurfaceStyleCompat.applyAlpha(global.panelBgColor.toInt(), 0.80f * alphaFactor)
        canvas.drawArc(arcRect, startAngleDeg, sweepAngleDeg, false, sliderTrackPaint)

        if (fillSweepDeg > 0.5f) {
            sliderFillPaint.strokeWidth = strokeWidth
            sliderFillPaint.color = SurfaceStyleCompat.applyAlpha(
                global.sliderFillColor.toInt(),
                (if (isLocked) 1.0f else 0.86f) * alphaFactor
            )
            canvas.drawArc(arcRect, fillStartDeg, fillSweepDeg, false, sliderFillPaint)
        }
    }

    override fun drawTooltip(canvas: Canvas, tooltipRect: RectF, text: String, openProgress: Float) {
        val rad = tooltipRect.height() * 0.5f
        tooltipBgPaint.alpha = (238 * openProgress).toInt().coerceIn(0, 255)
        tooltipBorderPaint.alpha = (80 * openProgress).toInt().coerceIn(0, 255)
        tooltipTextPaint.alpha = (255 * openProgress).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(tooltipRect, rad, rad, tooltipBgPaint)
        canvas.drawRoundRect(tooltipRect, rad, rad, tooltipBorderPaint)
        canvas.drawText(
            text,
            tooltipRect.centerX(),
            tooltipRect.centerY() + tooltipTextPaint.textSize * 0.34f,
            tooltipTextPaint
        )
    }
}

private class MinimalPieRenderer : BasePieRenderer() {
    override fun drawSector(
        canvas: Canvas,
        sectorPath: Path,
        cx: Float,
        cy: Float,
        midAngleRad: Double,
        innerR: Float,
        outerR: Float,
        isSelected: Boolean,
        alphaFactor: Float
    ) {
        super.drawSector(canvas, sectorPath, cx, cy, midAngleRad, innerR, outerR, isSelected, alphaFactor)
        borderPaint.shader = null
        borderPaint.strokeWidth = 1f * density
        borderPaint.color = SurfaceStyleCompat.applyAlpha(
            Color.WHITE,
            (if (isSelected) 0.30f else 0.12f) * alphaFactor
        )
        canvas.drawPath(sectorPath, borderPaint)
    }
}

private class FrostedGlassPieRenderer : BasePieRenderer() {
    private var borderShader: LinearGradient? = null
    private var fillShader: LinearGradient? = null

    override fun onConfigOrSizeChanged(
        global: PieGlobalSettings,
        density: Float,
        blurSupported: Boolean,
        width: Int,
        height: Int
    ) {
        super.onConfigOrSizeChanged(global, density, blurSupported, width, height)
        val w = width.coerceAtLeast(100).toFloat()
        val h = height.coerceAtLeast(100).toFloat()
        borderShader = LinearGradient(
            0f,
            0f,
            w,
            h,
            SurfaceStyleCompat.glassBorderStart(if (blurSupported) 0.44f else 0.52f),
            SurfaceStyleCompat.glassBorderEnd(0.08f),
            Shader.TileMode.CLAMP
        )
        fillShader = LinearGradient(
            0f,
            0f,
            w,
            h,
            Color.parseColor("#30FFFFFF"),
            Color.parseColor("#0AFFFFFF"),
            Shader.TileMode.CLAMP
        )
    }

    override fun drawSector(
        canvas: Canvas,
        sectorPath: Path,
        cx: Float,
        cy: Float,
        midAngleRad: Double,
        innerR: Float,
        outerR: Float,
        isSelected: Boolean,
        alphaFactor: Float
    ) {
        val base = if (isSelected) global.selectedBgColor.toInt() else global.panelBgColor.toInt()
        val fallbackBoost = if (blurSupported) 0f else 0.16f
        val a = ((if (isSelected) 0.86f else (global.baseSlotAlpha * 0.68f + fallbackBoost)) * alphaFactor).coerceIn(0f, 1f)
        fillPaint.shader = null
        fillPaint.color = SurfaceStyleCompat.applyAlpha(base, a)
        canvas.drawPath(sectorPath, fillPaint)

        // Subtle translucent glass sheen overlay
        fillPaint.shader = fillShader
        fillPaint.alpha = (180 * alphaFactor).toInt().coerceIn(0, 255)
        canvas.drawPath(sectorPath, fillPaint)

        // Refraction highlight border
        borderPaint.shader = borderShader
        borderPaint.strokeWidth = 1.25f * density
        borderPaint.alpha = ((if (isSelected) 255f else 215f) * alphaFactor).toInt().coerceIn(0, 255)
        canvas.drawPath(sectorPath, borderPaint)
    }
}

private class Retro3DPieRenderer : BasePieRenderer() {
    private var bevelShaderNormal: LinearGradient? = null
    private var bevelShaderPressed: LinearGradient? = null

    override fun onConfigOrSizeChanged(
        global: PieGlobalSettings,
        density: Float,
        blurSupported: Boolean,
        width: Int,
        height: Int
    ) {
        super.onConfigOrSizeChanged(global, density, blurSupported, width, height)
        val w = width.coerceAtLeast(100).toFloat()
        val h = height.coerceAtLeast(100).toFloat()
        val base = global.panelBgColor.toInt()
        bevelShaderNormal = LinearGradient(
            0f,
            0f,
            w * 0.5f,
            h * 0.5f,
            SurfaceStyleCompat.retroHighlight(base, 0.34f),
            SurfaceStyleCompat.retroShadow(base, 0.42f),
            Shader.TileMode.CLAMP
        )
        bevelShaderPressed = LinearGradient(
            0f,
            0f,
            w * 0.5f,
            h * 0.5f,
            SurfaceStyleCompat.retroShadow(base, 0.48f),
            SurfaceStyleCompat.retroHighlight(base, 0.24f),
            Shader.TileMode.CLAMP
        )
    }

    override fun drawSector(
        canvas: Canvas,
        sectorPath: Path,
        cx: Float,
        cy: Float,
        midAngleRad: Double,
        innerR: Float,
        outerR: Float,
        isSelected: Boolean,
        alphaFactor: Float
    ) {
        val depth = global.retroBevelDepthDp * density
        val base = if (isSelected) global.selectedBgColor.toInt() else global.panelBgColor.toInt()

        // 1. Soft bottom drop shadow
        canvas.save()
        canvas.translate(depth * 0.9f, depth * 1.15f)
        shadowPaint.color = SurfaceStyleCompat.applyAlpha(Color.BLACK, 0.34f * alphaFactor)
        canvas.drawPath(sectorPath, shadowPaint)
        canvas.restore()

        // 2. Extruded 3D side wall
        canvas.save()
        val extOffset = if (isSelected) depth * 0.45f else depth
        canvas.translate(extOffset * 0.65f, extOffset)
        fillPaint.shader = null
        fillPaint.color = SurfaceStyleCompat.applyAlpha(SurfaceStyleCompat.retroExtrusion(base, 0.58f), alphaFactor)
        canvas.drawPath(sectorPath, fillPaint)
        canvas.restore()

        // 3. Main raised / pressed face
        canvas.save()
        if (isSelected) {
            canvas.translate(depth * 0.40f, depth * 0.55f)
        }
        fillPaint.shader = null
        fillPaint.color = SurfaceStyleCompat.applyAlpha(base, (if (isSelected) 0.98f else global.baseSlotAlpha) * alphaFactor)
        canvas.drawPath(sectorPath, fillPaint)

        // 4. Bevel highlight/shadow border (reversed when pressed)
        borderPaint.strokeWidth = 1.6f * density
        borderPaint.shader = if (isSelected) bevelShaderPressed else bevelShaderNormal
        borderPaint.alpha = (230 * alphaFactor).toInt().coerceIn(0, 255)
        canvas.drawPath(sectorPath, borderPaint)
        canvas.restore()
    }

    override fun drawSliderTrackAndFill(
        canvas: Canvas,
        arcRect: RectF,
        startAngleDeg: Float,
        sweepAngleDeg: Float,
        fillStartDeg: Float,
        fillSweepDeg: Float,
        strokeWidth: Float,
        isLocked: Boolean,
        alphaFactor: Float
    ) {
        // Recessed groove track
        sliderTrackPaint.strokeWidth = strokeWidth + 3f * density
        sliderTrackPaint.color = SurfaceStyleCompat.applyAlpha(Color.BLACK, 0.55f * alphaFactor)
        canvas.drawArc(arcRect, startAngleDeg, sweepAngleDeg, false, sliderTrackPaint)

        sliderTrackPaint.strokeWidth = strokeWidth
        sliderTrackPaint.color = SurfaceStyleCompat.applyAlpha(
            SurfaceStyleCompat.retroShadow(global.panelBgColor.toInt(), 0.35f),
            0.90f * alphaFactor
        )
        canvas.drawArc(arcRect, startAngleDeg, sweepAngleDeg, false, sliderTrackPaint)

        if (fillSweepDeg > 0.5f) {
            // Raised capsule fill
            sliderFillPaint.strokeWidth = strokeWidth * 0.86f
            sliderFillPaint.color = SurfaceStyleCompat.applyAlpha(
                global.sliderFillColor.toInt(),
                (if (isLocked) 1.0f else 0.90f) * alphaFactor
            )
            canvas.drawArc(arcRect, fillStartDeg, fillSweepDeg, false, sliderFillPaint)
        }
    }
}
