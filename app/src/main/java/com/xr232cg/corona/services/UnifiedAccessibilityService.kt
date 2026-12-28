package com.xr232cg.corona.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.data.IslandConfigStore
import com.xr232cg.corona.island.DynamicIslandView
import com.xr232cg.corona.island.EdgeLightingView
import com.xr232cg.corona.island.EnergyRingView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class UnifiedAccessibilityService : AccessibilityService() {

    private data class CutoutMetrics(val widthPx: Int, val topPx: Int, val bottomPx: Int)

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var configStore: IslandConfigStore

    private var islandView: DynamicIslandView? = null
    private var islandParams: WindowManager.LayoutParams? = null
    private var energyRingView: EnergyRingView? = null
    private var energyRingParams: WindowManager.LayoutParams? = null
    private var edgeLightingView: EdgeLightingView? = null
    private var edgeLightingParams: WindowManager.LayoutParams? = null
    private var currentConfig = IslandConfig()

    private var didSuppressHeadsUp = false
    private var wasHeadsUpEnabledBeforeSuppress = true

    private var baseOffsetXPx = 0
    private var lastSplitXOffsetPx = 0
    private var isLandscape = false
    private var isFullscreen = false
    private var isIslandCoveringCutout = false
    private var lastFullscreenCheckMs = 0L
    private var systemEventReceiver: SystemEventReceiver? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        configStore = IslandConfigStore(this)
        isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        mountDynamicIsland()
        mountEnergyRing()
        mountEdgeLighting()
        registerSystemReceiver()
        observeConfig()
        observeEventBus()
    }

    private fun mountDynamicIsland() {
        val params = WindowManager.LayoutParams(
            dpToPx(116f),
            dpToPx(32f),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val view = DynamicIslandView(
            context = this,
            onSizeChanged = { w, h, splitXOffsetPx ->
                lastSplitXOffsetPx = splitXOffsetPx
                params.width = w
                params.height = h
                params.x = computeClampedX(w, splitXOffsetPx)
                if (islandView?.isAttachedToWindow == true) {
                    windowManager.updateViewLayout(islandView, params)
                }
            },
            onInputFocusChanged = { focusable ->
                val curView = islandView ?: return@DynamicIslandView
                if (focusable) {
                    params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                } else {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                }
                if (curView.isAttachedToWindow) {
                    windowManager.updateViewLayout(curView, params)
                }
            },
            onGlobalAction = { action -> performGlobalAction(action) },
            onOverlayCoveringCutoutChanged = { covering ->
                if (isIslandCoveringCutout != covering) {
                    isIslandCoveringCutout = covering
                    updateIslandVisibility()
                }
            }
        )

        islandParams = params
        islandView = view
        windowManager.addView(view, params)
        view.post {
            val metrics = resolveCutoutMetrics(view)
            view.updateCutoutMetrics(metrics.widthPx, metrics.bottomPx, params.y)
            updateEnergyRingLayout(metrics)
        }
    }

    private fun mountEnergyRing() {
        val ringSize = dpToPx(40f)
        val params = WindowManager.LayoutParams(
            ringSize,
            ringSize,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = EnergyRingView(this).apply {
            visibility = View.GONE
        }
        energyRingParams = params
        energyRingView = view
        windowManager.addView(view, params)
    }

    private fun mountEdgeLighting() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = EdgeLightingView(this)
        edgeLightingParams = params
        edgeLightingView = view
        windowManager.addView(view, params)
    }

    private fun updateEnergyRingLayout(metrics: CutoutMetrics) {
        val view = energyRingView ?: return
        val params = energyRingParams ?: return
        view.updateThicknessDp(currentConfig.energyRingThicknessDp)
        val extra = dpToPx(currentConfig.energyRingThicknessDp * 2f + 6f)
        val ringSize = maxOf(metrics.widthPx, dpToPx(28f)) + extra
        params.width = ringSize
        params.height = ringSize
        params.x = dpToPx(currentConfig.offsetX)
        params.y = if (metrics.topPx > 0) {
            ((metrics.topPx + metrics.bottomPx - ringSize) / 2).coerceAtLeast(0)
        } else {
            maxOf(dpToPx(currentConfig.offsetY), metrics.bottomPx - ringSize + dpToPx(2f)).coerceAtLeast(0)
        }
        if (view.isAttachedToWindow) {
            windowManager.updateViewLayout(view, params)
        }
    }

    private fun computeClampedX(totalWidthPx: Int, splitXOffsetPx: Int): Int {
        val targetX = baseOffsetXPx + splitXOffsetPx
        val screenWidthPx = resources.displayMetrics.widthPixels
        val maxAbsX = ((screenWidthPx - totalWidthPx) / 2).coerceAtLeast(0)
        return targetX.coerceIn(-maxAbsX, maxAbsX)
    }

    private fun resolveCutoutMetrics(view: View?): CutoutMetrics {
        val defaultWidth = dpToPx(36f)
        val defaultBottom = maxOf(statusBarHeightPx(), dpToPx(38f))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = windowManager.currentWindowMetrics.windowInsets.displayCutout
            if (cutout != null) {
                val rect = cutout.boundingRectTop
                val w = if (rect.width() > 0) rect.width() else defaultWidth
                val t = rect.top.coerceAtLeast(0)
                val b = if (rect.bottom > 0) rect.bottom else maxOf(cutout.safeInsetTop, defaultBottom)
                return CutoutMetrics(w, t, b)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cutout = view?.rootWindowInsets?.displayCutout
            if (cutout != null) {
                val rect = cutout.boundingRectTop
                val w = if (rect.width() > 0) rect.width() else defaultWidth
                val t = rect.top.coerceAtLeast(0)
                val b = if (rect.bottom > 0) rect.bottom else maxOf(cutout.safeInsetTop, defaultBottom)
                return CutoutMetrics(w, t, b)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cutout = view?.rootWindowInsets?.displayCutout
            if (cutout != null) {
                val b = maxOf(cutout.safeInsetTop, defaultBottom)
                return CutoutMetrics(defaultWidth, 0, b)
            }
        }
        return CutoutMetrics(defaultWidth, 0, defaultBottom)
    }

    private fun statusBarHeightPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    }

    private fun registerSystemReceiver() {
        val receiver = SystemEventReceiver {
            currentConfig.islandEnabled && currentConfig.hardwareFeedbackEnabled
        }.apply {
            initInitialStates(this@UnifiedAccessibilityService)
        }
        systemEventReceiver = receiver
        ContextCompat.registerReceiver(
            this,
            receiver,
            receiver.createIntentFilter(),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    private fun unregisterSystemReceiver() {
        systemEventReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
        }
        systemEventReceiver = null
    }

    private fun observeConfig() {
        serviceScope.launch {
            configStore.configFlow.collectLatest { cfg ->
                currentConfig = cfg
                val params = islandParams ?: return@collectLatest
                val view = islandView ?: return@collectLatest

                baseOffsetXPx = dpToPx(cfg.offsetX)
                params.y = dpToPx(cfg.offsetY)

                if (!cfg.islandEnabled) {
                    view.forceIdleAndClose()
                    view.visibility = View.GONE
                    energyRingView?.visibility = View.GONE
                    edgeLightingView?.stopEffect()
                    restoreHeadsUpIfNeeded()
                    return@collectLatest
                }

                val metrics = resolveCutoutMetrics(view)
                view.updateCutoutMetrics(metrics.widthPx, metrics.bottomPx, params.y)
                view.applyConfig(cfg, notifySizeChanged = false)
                updateEnergyRingLayout(metrics)

                val totalW = view.currentTotalWidthPxValue()
                lastSplitXOffsetPx = view.currentSplitXOffsetPxValue()
                params.width = totalW
                params.height = view.currentHeightPxValue()
                params.x = computeClampedX(totalW, lastSplitXOffsetPx)

                updateIslandVisibility()
                if (view.isAttachedToWindow) {
                    windowManager.updateViewLayout(view, params)
                }
                syncHeadsUpSuppression(cfg.suppressSystemHeadsUp)
            }
        }
    }

    private fun isAvoidanceHidden(): Boolean {
        return !currentConfig.islandEnabled ||
            (currentConfig.hideInLandscapeEnabled && isLandscape) ||
            (currentConfig.hideInFullscreenEnabled && isFullscreen)
    }

    private fun updateIslandVisibility() {
        val view = islandView ?: return
        val shouldHide = isAvoidanceHidden()
        view.visibility = if (shouldHide) View.GONE else View.VISIBLE
        energyRingView?.visibility = if (!shouldHide && currentConfig.energyRingEnabled && !isIslandCoveringCutout) {
            View.VISIBLE
        } else {
            View.GONE
        }
        if (shouldHide || !currentConfig.edgeLightingEnabled) {
            edgeLightingView?.stopEffect()
        }
        CoronaEventBus.updateLandscapeOrFullscreen(shouldHide)
    }

    private fun syncHeadsUpSuppression(suppress: Boolean) {
        if (suppress) {
            if (!didSuppressHeadsUp && ShizukuBridge.hasWriteSecureSettingsPermission(this)) {
                wasHeadsUpEnabledBeforeSuppress = ShizukuBridge.getHeadsUpEnabled(this)
                if (ShizukuBridge.setHeadsUpEnabled(this, false)) {
                    didSuppressHeadsUp = true
                }
            }
        } else {
            restoreHeadsUpIfNeeded()
        }
    }

    private fun restoreHeadsUpIfNeeded() {
        if (!didSuppressHeadsUp) return
        if (wasHeadsUpEnabledBeforeSuppress) {
            ShizukuBridge.setHeadsUpEnabled(this, true)
        }
        didSuppressHeadsUp = false
    }

    private fun observeEventBus() {
        serviceScope.launch {
            CoronaEventBus.mediaState.collectLatest { state ->
                islandView?.updateMediaState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.ongoingActivities.collectLatest { activities ->
                islandView?.updateOngoingActivities(activities)
            }
        }
        serviceScope.launch {
            CoronaEventBus.systemEventToast.collectLatest { toast ->
                islandView?.updateSystemToast(toast)
                if (toast != null && currentConfig.edgeLightingEnabled && !isAvoidanceHidden()) {
                    CoronaEventBus.triggerEdgeLight(toast.accentColor)
                }
            }
        }
        serviceScope.launch {
            CoronaEventBus.activeNotification.collectLatest { payload ->
                islandView?.updateNotification(payload)
                if (payload != null && currentConfig.edgeLightingEnabled &&
                    currentConfig.notificationModuleEnabled && !isAvoidanceHidden()
                ) {
                    CoronaEventBus.triggerEdgeLight(Color.parseColor("#0A84FF"))
                }
            }
        }
        serviceScope.launch {
            CoronaEventBus.batteryState.collectLatest { state ->
                energyRingView?.updateBatteryState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.edgeLightEvent.collectLatest { event ->
                if (event != null && currentConfig.edgeLightingEnabled && !isAvoidanceHidden()) {
                    edgeLightingView?.startEffect(event.color, currentConfig.edgeLightingDurationMs) {
                        CoronaEventBus.clearEdgeLight(event.id)
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        val view = islandView
        val params = islandParams
        if (view != null && params != null) {
            val metrics = resolveCutoutMetrics(view)
            view.updateCutoutMetrics(metrics.widthPx, metrics.bottomPx, params.y)
            updateEnergyRingLayout(metrics)
        }
        updateIslandVisibility()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val now = SystemClock.uptimeMillis()
        if (now - lastFullscreenCheckMs < 150L) return
        lastFullscreenCheckMs = now

        val windowList = runCatching { windows }.getOrNull() ?: return
        val rect = Rect()
        var hasStatusBar = false
        var hasAppWindow = false
        val maxStatusBarHeight = dpToPx(64f)

        for (w in windowList) {
            if (w.type == AccessibilityWindowInfo.TYPE_SYSTEM) {
                w.getBoundsInScreen(rect)
                if (rect.top == 0 && rect.height() in 1..maxStatusBarHeight) {
                    hasStatusBar = true
                }
            } else if (w.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                hasAppWindow = true
            }
        }

        val nextFullscreen = hasAppWindow && !hasStatusBar
        if (nextFullscreen != isFullscreen) {
            isFullscreen = nextFullscreen
            updateIslandVisibility()
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterSystemReceiver()
        restoreHeadsUpIfNeeded()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterSystemReceiver()
        restoreHeadsUpIfNeeded()
        serviceScope.cancel()
        islandView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        energyRingView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        edgeLightingView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
