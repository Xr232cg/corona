package com.xr232cg.corona.services

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        configStore = IslandConfigStore(this)

        mountDynamicIsland()
        observeConfig()
    }

    private fun mountDynamicIsland() {
        val params = WindowManager.LayoutParams(
            dpToPx(116f),
            dpToPx(32f),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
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

        val view = DynamicIslandView(this) { w, h ->
            params.width = w
            params.height = h
            if (islandView?.isAttachedToWindow == true) {
                windowManager.updateViewLayout(islandView, params)
            }
        }

        islandParams = params
        islandView = view
        windowManager.addView(view, params)
    }

    private fun observeConfig() {
        serviceScope.launch {
            configStore.configFlow.collectLatest { cfg ->
                val params = islandParams ?: return@collectLatest
                val view = islandView ?: return@collectLatest
                params.x = dpToPx(cfg.offsetX)
                params.y = dpToPx(cfg.offsetY)
                view.applyConfig(cfg)
                if (view.isAttachedToWindow) {
                    windowManager.updateViewLayout(view, params)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Phase 3 / Phase 4 將在此處理前景 App 排除與全螢幕避讓
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        islandView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}