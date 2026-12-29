package com.xr232cg.corona.pie

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class PieMenuView(
    context: Context,
    private val onExecuteAction: (PieActionId) -> Unit,
    private val onClosed: () -> Unit
) : View(context) {

    private enum class UiState {
        CLOSED,
        LAYER1_ACTIVE,
        LAYER2_MENU_OPEN,
        OUTER_SLIDER_LOCKED
    }

    private companion object {
        const val TOTAL_SWEEP_DEG = 164f
        const val SLIDER_GAP_DEG = 8f
        const val SLIDER_END_BUFFER_DEG = 3f
        const val SLIDER_LOCK_ANGLE_DEG = 4f
        const val SLIDER_LOCK_DWELL_MS = 80L
        const val SLOT_GAP_DEG = 2.2f
    }

    private val density = resources.displayMetrics.density
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.US)

    private var config = PieConfig.default()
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
    private var lastTouchRawX = 0f
    private var lastTouchRawY = 0f
    private var clickModeLocked = false

    private val screenLoc = IntArray(2)
    private val arcRect = RectF()
    private val innerArcRect = RectF()
    private val tooltipRect = RectF()

    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#88000000")
        style = Paint.Style.FILL
    }
    private val ringBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6141418")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val ringHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2F6BFF")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val ringBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#33FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    }
    private val sliderTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC1C1C22")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sliderFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF0A84FF")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dwellArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF30D158")
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val centerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EE111115")
        style = Paint.Style.FILL
    }
    private val menuDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF64D2FF")
        style = Paint.Style.FILL
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 13f * density
        typeface = Typeface.DEFAULT_BOLD
    }
    private val tooltipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F00A0A0D")
        style = Paint.Style.FILL
    }
    private val tooltipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#33FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val tooltipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 13f * density
        typeface = Typeface.DEFAULT_BOLD
    }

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
        if (state != UiState.CLOSED) {
            refreshDataForCurrentSide()
            invalidate()
        }
    }

    fun isOpen(): Boolean = state != UiState.CLOSED

    fun open(side: PieSide, anchorRawY: Float) {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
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

        val w = if (width > 0) width else resources.displayMetrics.widthPixels
        val h = if (height > 0) height else resources.displayMetrics.heightPixels
        val maxR = wheelRadiusPx() + 78f * density
        centerX = if (side == PieSide.RIGHT) w.toFloat() else 0f
        centerY = anchorRawY.coerceIn(maxR, (h - maxR).coerceAtLeast(maxR))

        refreshDataForCurrentSide()
        state = UiState.LAYER1_ACTIVE
        visibility = VISIBLE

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
        lastTouchRawX = rawX
        lastTouchRawY = rawY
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

        // LAYER1_ACTIVE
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
                    if (dist > deadZoneRadiusPx() && dist < wheelRadiusPx()) {
                        closeLayer2Menu()
                        return true
                    }
                    closeImmediately()
                    return true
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
        val localX = rawX - screenLoc[0]
        val localY = rawY - screenLoc[1]
        val dx = localX - centerX
        val dy = localY - centerY
        val dist = hypot(dx, dy)
        val angleDeg = normalizeAngleForSide(Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat())

        val deadR = deadZoneRadiusPx()
        val wheelR = wheelRadiusPx()
        val outerInnerR = wheelR + 8f * density
        val outerOuterR = wheelR + 50f * density
        val l2OuterR = wheelR + 78f * density

        // Locked slider ignores radius drift until finger lifts
        if (state == UiState.OUTER_SLIDER_LOCKED && lockedSliderIndex in visibleSliders.indices) {
            updateLockedSlider(lockedSliderIndex, angleDeg)
            return
        }

        // In dead zone
        if (dist <= deadR) {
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
            if (dist < wheelR && !clickModeLocked) {
                closeLayer2Menu()
            } else if (dist in outerInnerR..l2OuterR && layer2Items.isNotEmpty()) {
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

        // In outer slider ring — immediately cancel any Layer 1 menu dwell!
        if (visibleSliders.isNotEmpty() && dist in outerInnerR..outerOuterR) {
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
                val movedDeg = kotlin.math.abs(angleDeg - sliderEnterAngleDeg)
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

        // In Layer 1 wheel
        hoveredSliderIndex = -1
        if (dist in deadR..wheelR && layer1Slots.isNotEmpty()) {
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
        val segSweep = ((TOTAL_SWEEP_DEG - totalGap) / count).coerceAtLeast(10f)
        val segStart = startAngleOffset() + index * (segSweep + SLIDER_GAP_DEG) + SLIDER_END_BUFFER_DEG
        val segEnd = segStart + (segSweep - SLIDER_END_BUFFER_DEG * 2f).coerceAtLeast(4f)
        val fraction = ((angleDeg - segStart) / (segEnd - segStart)).coerceIn(0f, 1f)
        // Right side top-to-bottom reads more naturally inverted so top = 100%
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

    private fun startAngleOffset(): Float = -TOTAL_SWEEP_DEG * 0.5f

    private fun normalizeAngleForSide(rawDeg: Float): Float {
        return if (activeSide == PieSide.LEFT) {
            rawDeg
        } else {
            // Mirror around 180 deg so [-82, +82] represents top..bottom symmetrically
            var shifted = rawDeg - 180f
            while (shifted > 180f) shifted -= 360f
            while (shifted < -180f) shifted += 360f
            shifted
        }
    }

    private fun localToCanvasAngle(symDeg: Float): Float {
        return if (activeSide == PieSide.LEFT) symDeg else 180f + symDeg
    }

    private fun angleToIndex(symDeg: Float, count: Int): Int {
        val start = startAngleOffset()
        val frac = ((symDeg - start) / TOTAL_SWEEP_DEG).coerceIn(0f, 0.9999f)
        return (frac * count).toInt().coerceIn(0, count - 1)
    }

    private fun angleToSliderIndex(symDeg: Float, count: Int): Int {
        val totalGap = SLIDER_GAP_DEG * (count - 1)
        val segSweep = (TOTAL_SWEEP_DEG - totalGap) / count
        val start = startAngleOffset()
        for (i in 0 until count) {
            val s = start + i * (segSweep + SLIDER_GAP_DEG)
            val e = s + segSweep
            if (symDeg in s..e) return i
        }
        return -1
    }

    private fun resolveSlotLabel(slot: PieSlotItem): String {
        if (slot.customLabel.isNotBlank()) return slot.customLabel
        return when (slot.type) {
            PieSlotType.ACTION -> {
                val act = ActionRegistry.actionByName(slot.targetId)
                if (act != null) context.getString(ActionRegistry.labelRes(act)) else slot.targetId
            }
            PieSlotType.MENU_REF -> {
                config.menus.firstOrNull { it.id == slot.targetId }?.name ?: slot.targetId
            }
        }
    }

    private fun resolveSlotGlyph(slot: PieSlotItem): String {
        return when (slot.type) {
            PieSlotType.ACTION -> {
                val act = ActionRegistry.actionByName(slot.targetId)
                if (act != null) ActionRegistry.shortGlyph(act) else "•"
            }
            PieSlotType.MENU_REF -> "⊞"
        }
    }

    private fun wheelRadiusPx(): Float = config.global.wheelRadiusDp * density
    private fun deadZoneRadiusPx(): Float = config.global.deadZoneRadiusDp * density

    private fun vibrateTick() {
        if (config.global.hapticEnabled) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (state == UiState.CLOSED) return

        val p = openProgress.coerceIn(0f, 1f)
        scrimPaint.alpha = (130 * p).toInt().coerceIn(0, 140)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        val deadR = deadZoneRadiusPx() * p
        val wheelR = wheelRadiusPx() * p
        val l1Thickness = (wheelR - deadR).coerceAtLeast(1f)
        val l1MidR = deadR + l1Thickness * 0.5f

        val l1AlphaFactor = when {
            state == UiState.LAYER2_MENU_OPEN || layer2Progress > 0.01f -> {
                val target = if (config.global.layer1ExpandBehavior == Layer1ExpandBehavior.HIDE) 0f else 0.18f
                1f - (1f - target) * layer2Progress
            }
            else -> 1f
        }

        // 1. Layer 1 Wheel
        if (layer1Slots.isNotEmpty() && l1AlphaFactor > 0.02f) {
            val count = layer1Slots.size
            val slotSweep = TOTAL_SWEEP_DEG / count
            val drawSweep = (slotSweep - SLOT_GAP_DEG).coerceAtLeast(4f)
            ringBgPaint.strokeWidth = l1Thickness
            ringHighlightPaint.strokeWidth = l1Thickness
            arcRect.set(centerX - l1MidR, centerY - l1MidR, centerX + l1MidR, centerY + l1MidR)
            glyphPaint.textSize = 18f * density

            for (i in 0 until count) {
                val slot = layer1Slots[i]
                val symStart = startAngleOffset() + i * slotSweep + SLOT_GAP_DEG * 0.5f
                val canvasStart = localToCanvasAngle(symStart)
                val isHovered = i == hoveredLayer1Index && state == UiState.LAYER1_ACTIVE

                val paint = if (isHovered) ringHighlightPaint else ringBgPaint
                paint.alpha = ((if (isHovered) 245 else 225) * p * l1AlphaFactor).toInt().coerceIn(0, 255)
                canvas.drawArc(arcRect, canvasStart, drawSweep, false, paint)

                // Dwell progress arc for MENU_REF
                if (i == dwellTargetIndex && dwellProgress > 0.01f) {
                    innerArcRect.set(centerX - wheelR, centerY - wheelR, centerX + wheelR, centerY + wheelR)
                    dwellArcPaint.alpha = (255 * p).toInt()
                    canvas.drawArc(innerArcRect, canvasStart, drawSweep * dwellProgress, false, dwellArcPaint)
                }

                // Glyph
                val midAngleRad = Math.toRadians(localToCanvasAngle(symStart + drawSweep * 0.5f).toDouble())
                val gx = centerX + cos(midAngleRad).toFloat() * l1MidR
                val gy = centerY + sin(midAngleRad).toFloat() * l1MidR + 6f * density
                glyphPaint.alpha = (255 * p * l1AlphaFactor).toInt().coerceIn(0, 255)
                canvas.drawText(resolveSlotGlyph(slot), gx, gy, glyphPaint)

                // Small indicator dot for MENU_REF slots
                if (slot.type == PieSlotType.MENU_REF) {
                    val dotR = wheelR - 7f * density
                    val dx = centerX + cos(midAngleRad).toFloat() * dotR
                    val dy = centerY + sin(midAngleRad).toFloat() * dotR
                    menuDotPaint.alpha = (255 * p * l1AlphaFactor).toInt().coerceIn(0, 255)
                    canvas.drawCircle(dx, dy, 3.2f * density, menuDotPaint)
                }
            }
        }

        // 2. Outer Ring Sliders (faded out when Layer 2 menu is open)
        val sliderAlpha = (1f - layer2Progress).coerceIn(0f, 1f) * p
        if (visibleSliders.isNotEmpty() && sliderAlpha > 0.02f) {
            val count = visibleSliders.size
            val totalGap = SLIDER_GAP_DEG * (count - 1)
            val segSweep = (TOTAL_SWEEP_DEG - totalGap) / count
            val sliderMidR = wheelR + 28f * density
            val sliderStroke = 18f * density
            sliderTrackPaint.strokeWidth = sliderStroke
            sliderFillPaint.strokeWidth = sliderStroke
            arcRect.set(
                centerX - sliderMidR,
                centerY - sliderMidR,
                centerX + sliderMidR,
                centerY + sliderMidR
            )
            glyphPaint.textSize = 11f * density

            for (i in 0 until count) {
                val slider = visibleSliders[i]
                val symStart = startAngleOffset() + i * (segSweep + SLIDER_GAP_DEG)
                val canvasStart = localToCanvasAngle(symStart)
                val isLocked = state == UiState.OUTER_SLIDER_LOCKED && i == lockedSliderIndex
                val isHovered = i == hoveredSliderIndex || isLocked

                sliderTrackPaint.alpha = ((if (isHovered) 235 else 190) * sliderAlpha).toInt().coerceIn(0, 255)
                canvas.drawArc(arcRect, canvasStart, segSweep, false, sliderTrackPaint)

                val frac = sliderFractions[i].coerceIn(0f, 1f)
                val fillSweep = segSweep * frac
                val fillStart = if (activeSide == PieSide.RIGHT) canvasStart else canvasStart + segSweep - fillSweep
                sliderFillPaint.alpha = ((if (isLocked) 255 else 210) * sliderAlpha).toInt().coerceIn(0, 255)
                if (fillSweep > 0.5f) {
                    canvas.drawArc(arcRect, fillStart, fillSweep, false, sliderFillPaint)
                }

                val midRad = Math.toRadians(localToCanvasAngle(symStart + segSweep * 0.5f).toDouble())
                val gx = centerX + cos(midRad).toFloat() * sliderMidR
                val gy = centerY + sin(midRad).toFloat() * sliderMidR + 4f * density
                glyphPaint.alpha = (255 * sliderAlpha).toInt().coerceIn(0, 255)
                canvas.drawText(OuterSliderController.shortGlyph(slider.type), gx, gy, glyphPaint)
            }
        }

        // 3. Layer 2 Concentric Menu Ring
        if (layer2Items.isNotEmpty() && layer2Progress > 0.02f) {
            val l2InnerR = wheelR + 8f * density
            val l2OuterR = wheelR + 74f * density
            val l2Thickness = l2OuterR - l2InnerR
            val l2MidR = l2InnerR + l2Thickness * 0.5f
            val count = layer2Items.size
            val slotSweep = TOTAL_SWEEP_DEG / count
            val drawSweep = (slotSweep - SLOT_GAP_DEG).coerceAtLeast(4f)
            ringBgPaint.strokeWidth = l2Thickness
            ringHighlightPaint.strokeWidth = l2Thickness
            arcRect.set(centerX - l2MidR, centerY - l2MidR, centerX + l2MidR, centerY + l2MidR)
            glyphPaint.textSize = 19f * density

            for (i in 0 until count) {
                val item = layer2Items[i]
                val symStart = startAngleOffset() + i * slotSweep + SLOT_GAP_DEG * 0.5f
                val canvasStart = localToCanvasAngle(symStart)
                val isHovered = i == hoveredLayer2Index

                val paint = if (isHovered) ringHighlightPaint else ringBgPaint
                paint.alpha = ((if (isHovered) 245 else 230) * layer2Progress).toInt().coerceIn(0, 255)
                canvas.drawArc(arcRect, canvasStart, drawSweep, false, paint)

                val midRad = Math.toRadians(localToCanvasAngle(symStart + drawSweep * 0.5f).toDouble())
                val gx = centerX + cos(midRad).toFloat() * l2MidR
                val gy = centerY + sin(midRad).toFloat() * l2MidR + 6f * density
                glyphPaint.alpha = (255 * layer2Progress).toInt().coerceIn(0, 255)
                canvas.drawText(resolveSlotGlyph(item), gx, gy, glyphPaint)
            }
        }

        // 4. Center Core Circle + Time
        centerFillPaint.alpha = (240 * p).toInt()
        canvas.drawCircle(centerX, centerY, deadR, centerFillPaint)
        ringBorderPaint.alpha = (90 * p).toInt()
        canvas.drawCircle(centerX, centerY, deadR, ringBorderPaint)

        val timeOffset = if (activeSide == PieSide.RIGHT) -deadR * 0.45f else deadR * 0.45f
        timePaint.alpha = (240 * p).toInt()
        canvas.drawText(cachedTimeText, centerX + timeOffset, centerY + 4f * density, timePaint)

        // 5. Tooltip Pill above wheel
        if (tooltipText.isNotBlank() && p > 0.3f) {
            val textW = tooltipTextPaint.measureText(tooltipText)
            val pillW = textW + 28f * density
            val pillH = 34f * density
            val pillCx = width * 0.5f
            val pillTop = (centerY - wheelR - 116f * density).coerceAtLeast(48f * density)
            tooltipRect.set(pillCx - pillW * 0.5f, pillTop, pillCx + pillW * 0.5f, pillTop + pillH)
            val rad = pillH * 0.5f
            tooltipBgPaint.alpha = (240 * p).toInt()
            tooltipBorderPaint.alpha = (80 * p).toInt()
            tooltipTextPaint.alpha = (255 * p).toInt()
            canvas.drawRoundRect(tooltipRect, rad, rad, tooltipBgPaint)
            canvas.drawRoundRect(tooltipRect, rad, rad, tooltipBorderPaint)
            canvas.drawText(tooltipText, pillCx, pillTop + pillH * 0.5f + 4.5f * density, tooltipTextPaint)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelDwell()
        openAnimator.cancel()
        layer2Animator.cancel()
    }
}
