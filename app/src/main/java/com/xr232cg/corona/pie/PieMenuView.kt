package com.xr232cg.corona.pie

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.Layer1ExpandBehavior
import com.xr232cg.corona.core.model.MenuTriggerMode
import com.xr232cg.corona.core.model.OuterSliderItem
import com.xr232cg.corona.core.model.PieActionId
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.core.model.SliderVisibilityMode
import com.xr232cg.corona.core.model.SurfaceStyle
import com.xr232cg.corona.core.model.SurfaceStyleCompat
import com.xr232cg.corona.core.util.CoronaHaptics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class PieMenuView(
    context: Context,
    private val onExecuteAction: (PieActionId) -> Unit,
    private val onClosed: () -> Unit,
    private val onBlurStateChanged: (enabled: Boolean, radiusDp: Float) -> Unit = { _, _ -> }
) : View(context) {

    private enum class UiState {
        CLOSED,
        LAYER1_ACTIVE,
        LAYER2_MENU_OPEN,
        OUTER_SLIDER_LOCKED
    }

    private companion object {
        const val SLIDER_GAP_DEG = 8f
        const val SLIDER_END_BUFFER_DEG = 3f
        const val SLIDER_LOCK_ANGLE_DEG = 4f
        const val SLIDER_LOCK_DWELL_MS = 80L
    }

    private val density = resources.displayMetrics.density
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.US)

    private var config = PieConfig.default()
    private var rendererStyle: SurfaceStyle = config.global.surfaceStyle
    private var renderer: PieSurfaceRenderer = PieSurfaceRenderer.create(rendererStyle)
    private var metrics = PieLayoutMetrics.compute(config.global, density, hasSliders = true)
    private var blurSupported = SurfaceStyleCompat.isCrossWindowBlurSupported(context)

    private var state = UiState.CLOSED
    private var activeSide = PieSide.RIGHT
    private var centerX = 0f
    private var centerY = 0f
    private var cachedAnimScale = 1f

    private var layer1Slots: List<PieSlotItem> = emptyList()
    private var layer2Items: List<PieSlotItem> = emptyList()
    private var activeMenuId: String? = null
    private var visibleSliders: List<OuterSliderItem> = emptyList()
    private val sliderFractions = FloatArray(3)

    private var hoveredLayer1Index = -1
    private var hoveredLayer2Index = -1
    private var hoveredSliderIndex = -1
    private var lockedSliderIndex = -1
    private var sliderEnterAngleDeg = 0f
    private var sliderEnterTimeMs = 0L

    private var dwellTargetIndex = -1
    private var dwellProgress = 0f
    private var dwellStartMs = 0L
    private var openProgress = 0f
    private var layer2Progress = 0f

    private var tooltipText = ""
    private var cachedTimeText = "12:00"
    private var clickModeLocked = false

    private val screenLoc = IntArray(2)
    private val sectorPath = Path()
    private val tempOval = RectF()
    private val arcRect = RectF()
    private val tooltipRect = RectF()
    private val tooltipMeasurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 13f * density
    }
    private val dwellArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF30D158")
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val menuDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF64D2FF")
        style = Paint.Style.FILL
    }
    private val iconCache = HashMap<Int, Drawable?>()

    private val openAnimator = ValueAnimator().apply {
        duration = 180L
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            openProgress = it.animatedValue as Float
            invalidate()
        }
    }

    private val layer2Animator = ValueAnimator().apply {
        duration = 170L
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            layer2Progress = it.animatedValue as Float
            invalidate()
        }
    }

    private val dwellTickRunnable = object : Runnable {
        override fun run() {
            if (dwellTargetIndex < 0 || state != UiState.LAYER1_ACTIVE) return
            val elapsed = SystemClock.uptimeMillis() - dwellStartMs
            val targetMs = config.global.menuDwellMs.coerceIn(100, 450).toFloat()
            dwellProgress = (elapsed / targetMs).coerceIn(0f, 1f)
            invalidate()
            if (dwellProgress >= 1f) {
                val slot = layer1Slots.getOrNull(dwellTargetIndex)
                dwellTargetIndex = -1
                dwellProgress = 0f
                if (slot != null && slot.type == PieSlotType.MENU_REF) {
                    openLayer2Menu(slot.targetId)
                }
            } else {
                mainHandler.postDelayed(this, 16L)
            }
        }
    }

    fun applyConfig(newConfig: PieConfig) {
        config = newConfig
        blurSupported = SurfaceStyleCompat.isCrossWindowBlurSupported(context)
        if (rendererStyle != newConfig.global.surfaceStyle) {
            rendererStyle = newConfig.global.surfaceStyle
            renderer = PieSurfaceRenderer.create(rendererStyle)
        }
        dwellArcPaint.color = newConfig.global.dwellArcColor.toInt()
        metrics = PieLayoutMetrics.compute(newConfig.global, density, hasSliders = visibleSliders.isNotEmpty())
        renderer.onConfigOrSizeChanged(newConfig.global, density, blurSupported, width, height)
        if (state != UiState.CLOSED) {
            refreshDataForCurrentSide()
            syncWindowBlur()
            invalidate()
        }
    }

    private fun getCachedIcon(resId: Int): Drawable? {
        return iconCache.getOrPut(resId) {
            ContextCompat.getDrawable(context, resId)?.mutate()
        }
    }

    fun isOpen(): Boolean = state != UiState.CLOSED

    private fun syncWindowBlur() {
        val wantBlur = state != UiState.CLOSED &&
            config.global.surfaceStyle == SurfaceStyle.FROSTED_GLASS &&
            blurSupported
        onBlurStateChanged(wantBlur, config.global.glassBlurRadiusDp)
    }

    fun open(side: PieSide, anchorRawY: Float) {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        blurSupported = SurfaceStyleCompat.isCrossWindowBlurSupported(context)
        activeSide = side
        clickModeLocked = false
        cancelDwell()
        hoveredLayer1Index = -1
        hoveredLayer2Index = -1
        hoveredSliderIndex = -1
        lockedSliderIndex = -1
        activeMenuId = null
        layer2Items = emptyList()
        layer2Progress = 0f
        tooltipText = ""
        cachedTimeText = timeFormat.format(Date())

        refreshDataForCurrentSide()
        metrics = PieLayoutMetrics.compute(config.global, density, hasSliders = visibleSliders.isNotEmpty())
        renderer.onConfigOrSizeChanged(config.global, density, blurSupported, width, height)

        val w = if (width > 0) width else resources.displayMetrics.widthPixels
        val h = if (height > 0) height else resources.displayMetrics.heightPixels
        val padR = metrics.outermostR + 12f * density
        centerX = if (side == PieSide.RIGHT) w.toFloat() else 0f
        centerY = anchorRawY.coerceIn(padR, (h - padR).coerceAtLeast(padR))

        state = UiState.LAYER1_ACTIVE
        visibility = VISIBLE
        syncWindowBlur()

        openAnimator.cancel()
        if (cachedAnimScale <= 0f) {
            openProgress = 1f
            invalidate()
        } else {
            openProgress = 0f
            openAnimator.setFloatValues(0f, 1f)
            openAnimator.start()
        }
        vibrateTick()
    }

    fun closeImmediately() {
        cancelDwell()
        openAnimator.cancel()
        layer2Animator.cancel()
        state = UiState.CLOSED
        clickModeLocked = false
        hoveredLayer1Index = -1
        hoveredLayer2Index = -1
        hoveredSliderIndex = -1
        lockedSliderIndex = -1
        activeMenuId = null
        layer2Items = emptyList()
        openProgress = 0f
        layer2Progress = 0f
        tooltipText = ""
        onBlurStateChanged(false, 0f)
        visibility = GONE
        onClosed()
    }

    private fun refreshDataForCurrentSide() {
        layer1Slots = config.resolveVisibleSlots(activeSide)
        visibleSliders = if (config.global.outerRingEnabled) {
            config.outerSliders.filter { s ->
                s.enabled && (s.visibilityMode == SliderVisibilityMode.ALWAYS ||
                    OuterSliderController.isSliderConditionallyVisible(context, s.type))
            }.take(config.global.outerRingMaxVisible.coerceIn(1, 3))
        } else {
            emptyList()
        }
        for (i in visibleSliders.indices) {
            sliderFractions[i] = OuterSliderController.readFraction(context, visibleSliders[i].type)
        }
    }

    private fun openLayer2Menu(menuId: String) {
        val items = config.resolveVisibleMenuItems(menuId)
        if (items.isEmpty()) return
        activeMenuId = menuId
        layer2Items = items
        hoveredLayer2Index = -1
        state = UiState.LAYER2_MENU_OPEN
        vibrateTick()
        layer2Animator.cancel()
        if (cachedAnimScale <= 0f) {
            layer2Progress = 1f
            invalidate()
        } else {
            layer2Progress = 0f
            layer2Animator.setFloatValues(0f, 1f)
            layer2Animator.start()
        }
    }

    private fun closeLayer2Menu() {
        activeMenuId = null
        layer2Items = emptyList()
        hoveredLayer2Index = -1
        state = UiState.LAYER1_ACTIVE
        layer2Animator.cancel()
        if (cachedAnimScale <= 0f) {
            layer2Progress = 0f
            invalidate()
        } else {
            layer2Animator.setFloatValues(layer2Progress, 0f)
            layer2Animator.start()
        }
    }

    private fun cancelDwell() {
        dwellTargetIndex = -1
        dwellProgress = 0f
        mainHandler.removeCallbacks(dwellTickRunnable)
    }

    fun onExternalPointerMove(rawX: Float, rawY: Float) {
        if (state == UiState.CLOSED) return
        handlePointerPosition(rawX, rawY)
    }

    fun onExternalPointerUp(rawX: Float, rawY: Float, cancelled: Boolean) {
        if (state == UiState.CLOSED) return
        if (cancelled) {
            closeImmediately()
            return
        }
        handlePointerPosition(rawX, rawY)

        if (state == UiState.OUTER_SLIDER_LOCKED) {
            lockedSliderIndex = -1
            closeImmediately()
            return
        }

        if (state == UiState.LAYER2_MENU_OPEN) {
            val item = layer2Items.getOrNull(hoveredLayer2Index)
            if (item != null) {
                ActionRegistry.actionByName(item.targetId)?.let { onExecuteAction(it) }
            }
            closeImmediately()
            return
        }

        val slot = layer1Slots.getOrNull(hoveredLayer1Index)
        if (slot == null) {
            closeImmediately()
            return
        }
        if (slot.type == PieSlotType.MENU_REF) {
            if (config.global.menuTriggerMode == MenuTriggerMode.RELEASE_TO_LOCK) {
                clickModeLocked = true
                openLayer2Menu(slot.targetId)
                return
            }
            closeImmediately()
            return
        }
        ActionRegistry.actionByName(slot.targetId)?.let { onExecuteAction(it) }
        closeImmediately()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (state == UiState.CLOSED) return false
        if (!clickModeLocked) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                handlePointerPosition(event.rawX, event.rawY)
                return true
            }
            MotionEvent.ACTION_UP -> {
                handlePointerPosition(event.rawX, event.rawY)
                val dist = distanceFromCenter(event.rawX, event.rawY)
                if (state == UiState.LAYER2_MENU_OPEN) {
                    val item = layer2Items.getOrNull(hoveredLayer2Index)
                    if (item != null) {
                        ActionRegistry.actionByName(item.targetId)?.let { onExecuteAction(it) }
                        closeImmediately()
                        return true
                    }
                    if (dist > metrics.deadR && dist < metrics.l1OuterR) {
                        closeLayer2Menu()
                        return true
                    }
                }
                closeImmediately()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                closeImmediately()
                return true
            }
        }
        return true
    }

    private fun handlePointerPosition(rawX: Float, rawY: Float) {
        getLocationOnScreen(screenLoc)
        val dx = (rawX - screenLoc[0]) - centerX
        val dy = (rawY - screenLoc[1]) - centerY
        val dist = hypot(dx, dy)
        val angleDeg = normalizeAngleForSide(Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat())

        // Locked slider ignores radius drift until finger lifts
        if (state == UiState.OUTER_SLIDER_LOCKED && lockedSliderIndex in visibleSliders.indices) {
            updateLockedSlider(lockedSliderIndex, angleDeg)
            return
        }

        // In dead zone
        if (dist <= metrics.deadR) {
            cancelDwell()
            hoveredLayer1Index = -1
            hoveredLayer2Index = -1
            hoveredSliderIndex = -1
            tooltipText = context.getString(R.string.pie_cancel)
            invalidate()
            return
        }

        // Layer 2 open handling
        if (state == UiState.LAYER2_MENU_OPEN) {
            if (dist < metrics.l1OuterR && !clickModeLocked) {
                closeLayer2Menu()
            } else if (dist in metrics.l2InnerR..metrics.l2OuterR && layer2Items.isNotEmpty()) {
                val idx = angleToIndex(angleDeg, layer2Items.size)
                if (idx != hoveredLayer2Index) {
                    hoveredLayer2Index = idx
                    vibrateTick()
                }
                tooltipText = resolveSlotLabel(layer2Items[idx])
                invalidate()
                return
            } else {
                hoveredLayer2Index = -1
                tooltipText = ""
                invalidate()
                return
            }
        }

        // Outer slider ring — immediately cancel any Layer 1 dwell!
        if (visibleSliders.isNotEmpty() && dist in metrics.outerInnerR..(metrics.outerOuterR + 10f * density)) {
            cancelDwell()
            hoveredLayer1Index = -1
            val sIdx = angleToSliderIndex(angleDeg, visibleSliders.size)
            if (sIdx in visibleSliders.indices) {
                val now = SystemClock.uptimeMillis()
                if (sIdx != hoveredSliderIndex) {
                    hoveredSliderIndex = sIdx
                    sliderEnterAngleDeg = angleDeg
                    sliderEnterTimeMs = now
                }
                val movedDeg = abs(angleDeg - sliderEnterAngleDeg)
                val dwelledMs = now - sliderEnterTimeMs
                if (movedDeg >= SLIDER_LOCK_ANGLE_DEG || dwelledMs >= SLIDER_LOCK_DWELL_MS) {
                    state = UiState.OUTER_SLIDER_LOCKED
                    lockedSliderIndex = sIdx
                    vibrateTick()
                    updateLockedSlider(sIdx, angleDeg)
                    return
                }
                val slider = visibleSliders[sIdx]
                val pct = (sliderFractions[sIdx] * 100f).toInt().coerceIn(0, 100)
                tooltipText = "${context.getString(OuterSliderController.labelRes(slider.type))} $pct%"
            } else {
                hoveredSliderIndex = -1
                tooltipText = ""
            }
            invalidate()
            return
        }

        // Layer 1 wheel
        hoveredSliderIndex = -1
        if (dist in metrics.deadR..metrics.l1OuterR && layer1Slots.isNotEmpty()) {
            val idx = angleToIndex(angleDeg, layer1Slots.size)
            if (idx != hoveredLayer1Index) {
                hoveredLayer1Index = idx
                vibrateTick()
                cancelDwell()
                val slot = layer1Slots[idx]
                if (slot.type == PieSlotType.MENU_REF &&
                    config.global.menuTriggerMode == MenuTriggerMode.DWELL &&
                    !clickModeLocked
                ) {
                    dwellTargetIndex = idx
                    dwellStartMs = SystemClock.uptimeMillis()
                    dwellProgress = 0f
                    mainHandler.postDelayed(dwellTickRunnable, 16L)
                }
            }
            tooltipText = resolveSlotLabel(layer1Slots[idx])
        } else {
            cancelDwell()
            hoveredLayer1Index = -1
            tooltipText = ""
        }
        invalidate()
    }

    private fun updateLockedSlider(index: Int, angleDeg: Float) {
        val count = visibleSliders.size
        if (index !in 0 until count) return
        val totalGap = SLIDER_GAP_DEG * (count - 1)
        val segSweep = ((metrics.totalSweepDeg - totalGap) / count).coerceAtLeast(10f)
        val segStart = startAngleOffset() + index * (segSweep + SLIDER_GAP_DEG) + SLIDER_END_BUFFER_DEG
        val segEnd = segStart + (segSweep - SLIDER_END_BUFFER_DEG * 2f).coerceAtLeast(4f)
        val fraction = ((angleDeg - segStart) / (segEnd - segStart)).coerceIn(0f, 1f)
        val oriented = if (activeSide == PieSide.RIGHT) fraction else 1f - fraction
        sliderFractions[index] = oriented
        val slider = visibleSliders[index]
        val pct = OuterSliderController.writeFraction(context, slider.type, oriented)
        tooltipText = "${context.getString(OuterSliderController.labelRes(slider.type))} $pct%"
        invalidate()
    }

    private fun distanceFromCenter(rawX: Float, rawY: Float): Float {
        getLocationOnScreen(screenLoc)
        return hypot(rawX - screenLoc[0] - centerX, rawY - screenLoc[1] - centerY)
    }

    private fun startAngleOffset(): Float = -metrics.totalSweepDeg * 0.5f

    private fun normalizeAngleForSide(rawDeg: Float): Float {
        return if (activeSide == PieSide.LEFT) rawDeg else {
            var shifted = rawDeg - 180f
            while (shifted > 180f) shifted -= 360f
            while (shifted < -180f) shifted += 360f
            shifted
        }
    }

    private fun localToCanvasAngle(symDeg: Float): Float =
        if (activeSide == PieSide.LEFT) symDeg else 180f + symDeg

    private fun angleToIndex(symDeg: Float, count: Int): Int {
        val frac = ((symDeg - startAngleOffset()) / metrics.totalSweepDeg).coerceIn(0f, 0.9999f)
        return (frac * count).toInt().coerceIn(0, count - 1)
    }

    private fun angleToSliderIndex(symDeg: Float, count: Int): Int {
        val totalGap = SLIDER_GAP_DEG * (count - 1)
        val segSweep = (metrics.totalSweepDeg - totalGap) / count
        val start = startAngleOffset()
        for (i in 0 until count) {
            val s = start + i * (segSweep + SLIDER_GAP_DEG)
            if (symDeg in s..(s + segSweep)) return i
        }
        return -1
    }

    private fun resolveSlotLabel(slot: PieSlotItem): String {
        if (slot.customLabel.isNotBlank()) return slot.customLabel
        return when (slot.type) {
            PieSlotType.ACTION -> ActionRegistry.actionByName(slot.targetId)
                ?.let { context.getString(ActionRegistry.labelRes(it)) } ?: slot.targetId
            PieSlotType.MENU_REF -> config.menus.firstOrNull { it.id == slot.targetId }?.name ?: slot.targetId
        }
    }

    private fun resolveSlotIconRes(slot: PieSlotItem): Int {
        return when (slot.type) {
            PieSlotType.ACTION -> ActionRegistry.actionByName(slot.targetId)
                ?.let { ActionRegistry.iconRes(it) } ?: R.drawable.ic_corona_menu_grid
            PieSlotType.MENU_REF -> R.drawable.ic_corona_menu_grid
        }
    }

    private fun vibrateTick() {
        CoronaHaptics.tick(context, this, config.global.hapticEnabled)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        renderer.onConfigOrSizeChanged(config.global, density, blurSupported, w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (state == UiState.CLOSED) return

        val p = openProgress.coerceIn(0f, 1f)
        renderer.drawScrim(canvas, width.toFloat(), height.toFloat(), p)

        val l1AlphaFactor = when {
            state == UiState.LAYER2_MENU_OPEN || layer2Progress > 0.01f -> {
                val target = if (config.global.layer1ExpandBehavior == Layer1ExpandBehavior.HIDE) 0f else 0.18f
                1f - (1f - target) * layer2Progress
            }
            else -> 1f
        }
        val hasAnySelection = hoveredLayer1Index >= 0 || hoveredLayer2Index >= 0 ||
            hoveredSliderIndex >= 0 || state == UiState.OUTER_SLIDER_LOCKED
        val dimFactor = config.global.unselectedAlpha
        val iconTint = config.global.iconColor.toInt()

        canvas.save()
        canvas.scale(p, p, centerX, centerY)

        // 1. Layer 1 rounded sectors
        if (layer1Slots.isNotEmpty() && l1AlphaFactor > 0.02f) {
            val count = layer1Slots.size
            val slotSweep = metrics.totalSweepDeg / count
            val thickness = (metrics.l1OuterR - metrics.l1InnerR).coerceAtLeast(1f)
            val l1MidR = metrics.l1InnerR + thickness * 0.5f
            val iconHalf = ((thickness * 0.36f).coerceIn(16f * density, 26f * density) * 0.5f).toInt()

            for (i in 0 until count) {
                val slot = layer1Slots[i]
                val symStart = startAngleOffset() + i * slotSweep
                val cStart = localToCanvasAngle(symStart)
                val cEnd = cStart + slotSweep
                val midRad = Math.toRadians((cStart + cEnd) * 0.5)
                val isSelected = i == hoveredLayer1Index && state == UiState.LAYER1_ACTIVE
                val slotAlpha = l1AlphaFactor * (if (hasAnySelection && !isSelected && state == UiState.LAYER1_ACTIVE) dimFactor else 1f)

                PieGeometry.buildRoundedSectorPath(
                    sectorPath, tempOval, centerX, centerY,
                    metrics.l1InnerR, metrics.l1OuterR, cStart, cEnd,
                    metrics.slotGapPx, metrics.sectorCornerPx
                )
                renderer.drawSector(canvas, sectorPath, centerX, centerY, midRad, metrics.l1InnerR, metrics.l1OuterR, isSelected, slotAlpha)

                if (i == dwellTargetIndex && dwellProgress > 0.01f) {
                    tempOval.set(centerX - metrics.l1OuterR, centerY - metrics.l1OuterR, centerX + metrics.l1OuterR, centerY + metrics.l1OuterR)
                    dwellArcPaint.alpha = 255
                    canvas.drawArc(tempOval, cStart, slotSweep * dwellProgress, false, dwellArcPaint)
                }

                val ix = (centerX + cos(midRad).toFloat() * l1MidR).toInt()
                val iy = (centerY + sin(midRad).toFloat() * l1MidR).toInt()
                getCachedIcon(resolveSlotIconRes(slot))?.let { d ->
                    d.setTint(iconTint)
                    d.alpha = (255 * slotAlpha).toInt().coerceIn(0, 255)
                    d.setBounds(ix - iconHalf, iy - iconHalf, ix + iconHalf, iy + iconHalf)
                    d.draw(canvas)
                }

                if (slot.type == PieSlotType.MENU_REF) {
                    val dotR = metrics.l1OuterR - 7f * density
                    menuDotPaint.alpha = (255 * slotAlpha).toInt().coerceIn(0, 255)
                    canvas.drawCircle(
                        centerX + cos(midRad).toFloat() * dotR,
                        centerY + sin(midRad).toFloat() * dotR,
                        3.0f * density,
                        menuDotPaint
                    )
                }
            }
        }

        // 2. Outer Ring Sliders
        val sliderBaseAlpha = (1f - layer2Progress).coerceIn(0f, 1f)
        if (visibleSliders.isNotEmpty() && sliderBaseAlpha > 0.02f) {
            val count = visibleSliders.size
            val totalGap = SLIDER_GAP_DEG * (count - 1)
            val segSweep = (metrics.totalSweepDeg - totalGap) / count
            val sliderMidR = (metrics.outerInnerR + metrics.outerOuterR) * 0.5f
            arcRect.set(centerX - sliderMidR, centerY - sliderMidR, centerX + sliderMidR, centerY + sliderMidR)
            val sIconHalf = (minOf(metrics.sliderStrokePx * 0.58f, 14f * density) * 0.5f).toInt()

            for (i in 0 until count) {
                val slider = visibleSliders[i]
                val symStart = startAngleOffset() + i * (segSweep + SLIDER_GAP_DEG)
                val cStart = localToCanvasAngle(symStart)
                val isLocked = state == UiState.OUTER_SLIDER_LOCKED && i == lockedSliderIndex
                val isSel = isLocked || i == hoveredSliderIndex
                val aFactor = sliderBaseAlpha * (if (hasAnySelection && !isSel) dimFactor else 1f)
                val frac = sliderFractions[i].coerceIn(0f, 1f)
                val fillSweep = segSweep * frac
                val fillStart = if (activeSide == PieSide.RIGHT) cStart else cStart + segSweep - fillSweep

                renderer.drawSliderTrackAndFill(
                    canvas, arcRect, cStart, segSweep, fillStart, fillSweep,
                    metrics.sliderStrokePx, isLocked, aFactor
                )

                val midRad = Math.toRadians(cStart + segSweep * 0.5)
                val ix = (centerX + cos(midRad).toFloat() * sliderMidR).toInt()
                val iy = (centerY + sin(midRad).toFloat() * sliderMidR).toInt()
                getCachedIcon(OuterSliderController.iconRes(slider.type))?.let { d ->
                    d.setTint(iconTint)
                    d.alpha = (255 * aFactor).toInt().coerceIn(0, 255)
                    d.setBounds(ix - sIconHalf, iy - sIconHalf, ix + sIconHalf, iy + sIconHalf)
                    d.draw(canvas)
                }
            }
        }

        // 3. Layer 2 Concentric Menu Ring
        if (layer2Items.isNotEmpty() && layer2Progress > 0.02f) {
            val count = layer2Items.size
            val slotSweep = metrics.totalSweepDeg / count
            val thickness = (metrics.l2OuterR - metrics.l2InnerR).coerceAtLeast(1f)
            val l2MidR = metrics.l2InnerR + thickness * 0.5f
            val iconHalf = ((thickness * 0.36f).coerceIn(16f * density, 26f * density) * 0.5f).toInt()

            for (i in 0 until count) {
                val item = layer2Items[i]
                val symStart = startAngleOffset() + i * slotSweep
                val cStart = localToCanvasAngle(symStart)
                val cEnd = cStart + slotSweep
                val midRad = Math.toRadians((cStart + cEnd) * 0.5)
                val isSelected = i == hoveredLayer2Index
                val aFactor = layer2Progress * (if (hoveredLayer2Index >= 0 && !isSelected) dimFactor else 1f)

                PieGeometry.buildRoundedSectorPath(
                    sectorPath, tempOval, centerX, centerY,
                    metrics.l2InnerR, metrics.l2OuterR, cStart, cEnd,
                    metrics.slotGapPx, metrics.sectorCornerPx
                )
                renderer.drawSector(canvas, sectorPath, centerX, centerY, midRad, metrics.l2InnerR, metrics.l2OuterR, isSelected, aFactor)

                val ix = (centerX + cos(midRad).toFloat() * l2MidR).toInt()
                val iy = (centerY + sin(midRad).toFloat() * l2MidR).toInt()
                getCachedIcon(resolveSlotIconRes(item))?.let { d ->
                    d.setTint(iconTint)
                    d.alpha = (255 * aFactor).toInt().coerceIn(0, 255)
                    d.setBounds(ix - iconHalf, iy - iconHalf, ix + iconHalf, iy + iconHalf)
                    d.draw(canvas)
                }
            }
        }

        // 4. Center Core Circle + Time
        val timeOffset = if (activeSide == PieSide.RIGHT) -metrics.deadR * 0.45f else metrics.deadR * 0.45f
        renderer.drawCenterHub(canvas, centerX, centerY, metrics.deadR, cachedTimeText, timeOffset, 1f)
        canvas.restore()

        // 5. Tooltip Pill above wheel
        if (tooltipText.isNotBlank() && p > 0.3f) {
            val textW = tooltipMeasurePaint.measureText(tooltipText)
            val pillW = textW + 28f * density
            val pillH = 34f * density
            val pillCx = if (activeSide == PieSide.RIGHT) width * 0.58f else width * 0.42f
            val pillTop = (centerY - metrics.tooltipOffsetPx).coerceAtLeast(48f * density)
            tooltipRect.set(pillCx - pillW * 0.5f, pillTop, pillCx + pillW * 0.5f, pillTop + pillH)
            renderer.drawTooltip(canvas, tooltipRect, tooltipText, p)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelDwell()
        openAnimator.cancel()
        layer2Animator.cancel()
        onBlurStateChanged(false, 0f)
    }
}
