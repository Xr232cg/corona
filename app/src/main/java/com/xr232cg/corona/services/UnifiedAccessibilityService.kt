package com.xr232cg.corona.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class UnifiedAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var configStore: IslandConfigStore

    private var islandView: DynamicIslandView? = null
    private var islandParams: WindowManager.LayoutParams? = null
    private var currentConfig = IslandConfig()

    private var didSuppressHeadsUp = false
    private var wasHeadsUpEnabledBeforeSuppress = true

    private var baseOffsetXPx = 0
    private var lastXDeltaPx = 0
    private var isLandscape = false
    private var isFullscreen = false
    private var lastFullscreenCheckMs = 0L
    private var systemEventReceiver: SystemEventReceiver? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        configStore = IslandConfigStore(this)
        isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        mountDynamicIsland()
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
            onSizeChanged = { w, h, xDeltaPx ->
                lastXDeltaPx = xDeltaPx
                params.width = w
                params.height = h
                params.x = baseOffsetXPx + xDeltaPx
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
            }
        )

        islandParams = params
        islandView = view
        windowManager.addView(view, params)
    }

    private fun registerSystemReceiver() {
        val receiver = SystemEventReceiver {
            currentConfig.islandEnabled && currentConfig.hardwareFeedbackEnabled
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
                params.x = baseOffsetXPx + lastXDeltaPx
                params.y = dpToPx(cfg.offsetY)

                if (!cfg.islandEnabled) {
                    view.forceIdleAndClose()
                    view.visibility = View.GONE
                    restoreHeadsUpIfNeeded()
                    return@collectLatest
                }

                view.applyConfig(cfg, notifySizeChanged = false)
                params.width = view.currentTotalWidthPxValue()
                params.height = view.currentHeightPxValue()
                lastXDeltaPx = view.currentXDeltaPxValue()
                params.x = baseOffsetXPx + lastXDeltaPx

                updateIslandVisibility()
                if (view.isAttachedToWindow) {
                    windowManager.updateViewLayout(view, params)
                }
                syncHeadsUpSuppression(cfg.suppressSystemHeadsUp)
            }
        }
    }

    private fun updateIslandVisibility() {
        val view = islandView ?: return
        val shouldHide = !currentConfig.islandEnabled ||
            (currentConfig.hideInLandscapeEnabled && isLandscape) ||
            (currentConfig.hideInFullscreenEnabled && isFullscreen)
        view.visibility = if (shouldHide) View.GONE else View.VISIBLE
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
            }
        }
        serviceScope.launch {
            CoronaEventBus.activeNotification.collectLatest { payload ->
                islandView?.updateNotification(payload)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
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
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
