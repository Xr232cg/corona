package com.xr232cg.corona.services

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import com.xr232cg.corona.core.bus.AssistantWaveState
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.UnlockAnimState
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.data.IslandConfigStore
import com.xr232cg.corona.core.data.PieConfigStore
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieImeMode
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.island.DynamicIslandView
import com.xr232cg.corona.island.EdgeLightingView
import com.xr232cg.corona.island.EnergyRingView
import com.xr232cg.corona.pie.ActionRegistry
import com.xr232cg.corona.pie.EdgeHandleView
import com.xr232cg.corona.pie.PieMenuView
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
    private lateinit var pieConfigStore: PieConfigStore

    private var leftHandleView: EdgeHandleView? = null
    private var leftHandleParams: WindowManager.LayoutParams? = null
    private var rightHandleView: EdgeHandleView? = null
    private var rightHandleParams: WindowManager.LayoutParams? = null
    private var pieMenuView: PieMenuView? = null
    private var pieMenuParams: WindowManager.LayoutParams? = null
    private var currentPieConfig = PieConfig.default()
    private var isPiePaused = false
    private var isImeVisible = false
    private var currentImeHeightPx = 0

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
    private var isIslandPointerActive = false
    private var lastFullscreenCheckMs = 0L
    private var systemEventReceiver: SystemEventReceiver? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioManager: AudioManager? = null
    private var isRecordingCallbackActive = false
    private var isAssistantPlaybackActive = false
    private var isAssistantWindowActive = false
    private var isBiometricWindowVisible = false
    private var biometricStartedWhileLocked = false
    private var biometricCancelClicked = false
    private var biometricGraceScheduled = false
    private var lastBiometricChangeMs = 0L
    private var lastUnlockedTriggerElapsedMs = 0L
    private var lastLockscreenDiagLogMs = 0L

    private val biometricPackages = setOf(
        "com.samsung.android.biometrics.app.setting",
        "com.samsung.android.authfw",
        "com.samsung.android.samsungpass"
    )
    private val biometricKeywords = listOf(
        "biometric", "authcontainer", "authdialog", "fingerprint"
    )

    private val unlockClearRunnable = Runnable {
        if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.UNLOCKED) {
            CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
            android.util.Log.d("CoronaBiometric", "unlockClear -> NONE")
        }
    }
    private val biometricTimeoutRunnable = Runnable {
        if (isBiometricWindowVisible) {
            isBiometricWindowVisible = false
            biometricStartedWhileLocked = false
            biometricCancelClicked = false
            if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.SCANNING) {
                CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
                android.util.Log.d("CoronaBiometric", "biometricTimeout(15s) -> NONE")
            }
        }
    }
    private val biometricGraceExitRunnable = Runnable {
        biometricGraceScheduled = false
        if (!isBiometricWindowVisible) return@Runnable
        val activeNow = isBiometricOverlayActive()
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val lockedNow = km?.isKeyguardLocked == true
        if (activeNow) {
            android.util.Log.d("CoronaBiometric", "graceRecheck still active, keep SCANNING")
            return@Runnable
        }
        val wasLocked = biometricStartedWhileLocked
        val wasCancelled = biometricCancelClicked
        isBiometricWindowVisible = false
        biometricStartedWhileLocked = false
        biometricCancelClicked = false
        mainHandler.removeCallbacks(biometricTimeoutRunnable)

        if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.UNLOCKED) {
            return@Runnable
        }
        if (wasLocked && !lockedNow) {
            triggerUnlockedAnim("keyguard_unlocked_after_bio")
        } else {
            if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.SCANNING) {
                CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
            }
            android.util.Log.d(
                "CoronaBiometric",
                "graceExit -> NONE wasLocked=$wasLocked lockedNow=$lockedNow cancelled=$wasCancelled"
            )
        }
    }
    private val assistantWindowTimeoutRunnable = Runnable {
        endAssistantWindow()
    }
    private val assistantIdleClearRunnable = Runnable {
        if (isAssistantWindowActive && !isRecordingCallbackActive && !isAssistantPlaybackActive) {
            endAssistantWindow()
        }
    }

    private val audioRecordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            val active = !configs.isNullOrEmpty()
            mainHandler.post {
                isRecordingCallbackActive = active
                reconcileAudioAndAssistantState()
            }
        }
    }

    private val audioPlaybackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val assistantSpeaking = configs?.any { cfg ->
                val usage = cfg.audioAttributes?.usage ?: AudioAttributes.USAGE_UNKNOWN
                usage == AudioAttributes.USAGE_ASSISTANT ||
                    usage == AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
            } == true
            mainHandler.post {
                isAssistantPlaybackActive = assistantSpeaking
                reconcileAudioAndAssistantState()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
        configStore = IslandConfigStore(this)
        pieConfigStore = PieConfigStore(this)
        isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        // Strict Z-order: EdgeHandles (bottom) -> Island/Ring/EdgeLight -> PieMenu (top)
        mountEdgeHandles()
        mountDynamicIsland()
        mountEnergyRing()
        mountEdgeLighting()
        mountPieMenu()
        registerSystemReceiver()
        registerAudioCallbacks()
        observeConfig()
        observePieConfig()
        observeEventBus()
    }

    private fun mountEdgeHandles() {
        fun makeHandleParams(side: PieSide): WindowManager.LayoutParams {
            return WindowManager.LayoutParams(
                dpToPx(currentPieConfig.global.handleWidthDp),
                dpToPx(currentPieConfig.global.handleHeightDp),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or if (side == PieSide.LEFT) Gravity.START else Gravity.END
                y = computeHandleY(currentPieConfig.global.handleHeightDp)
            }
        }
        val leftView = EdgeHandleView(
            context = this,
            side = PieSide.LEFT,
            onOpenPie = { s, anchorY -> pieMenuView?.open(s, anchorY) },
            onPointerMove = { rx, ry -> pieMenuView?.onExternalPointerMove(rx, ry) },
            onPointerUp = { rx, ry, cancelled -> pieMenuView?.onExternalPointerUp(rx, ry, cancelled) }
        ).apply { visibility = View.GONE }
        val leftParams = makeHandleParams(PieSide.LEFT)
        leftHandleView = leftView
        leftHandleParams = leftParams
        windowManager.addView(leftView, leftParams)

        val rightView = EdgeHandleView(
            context = this,
            side = PieSide.RIGHT,
            onOpenPie = { s, anchorY -> pieMenuView?.open(s, anchorY) },
            onPointerMove = { rx, ry -> pieMenuView?.onExternalPointerMove(rx, ry) },
            onPointerUp = { rx, ry, cancelled -> pieMenuView?.onExternalPointerUp(rx, ry, cancelled) }
        ).apply { visibility = View.GONE }
        val rightParams = makeHandleParams(PieSide.RIGHT)
        rightHandleView = rightView
        rightHandleParams = rightParams
        windowManager.addView(rightView, rightParams)
    }

    private fun mountPieMenu() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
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
        val view = PieMenuView(
            context = this,
            onExecuteAction = { actionId ->
                ActionRegistry.execute(
                    service = this,
                    action = actionId,
                    hideOverlayBeforeAction = { pieMenuView?.closeImmediately() }
                )
            },
            onClosed = {},
            onBlurStateChanged = { enabled, radiusDp ->
                applyWindowBlur(pieMenuView, pieMenuParams, enabled, radiusDp)
            }
        ).apply {
            visibility = View.GONE
            applyConfig(currentPieConfig)
        }
        pieMenuParams = params
        pieMenuView = view
        windowManager.addView(view, params)
    }

    private fun computeHandleY(heightDp: Float): Int {
        val screenH = resources.displayMetrics.heightPixels
        val handleH = dpToPx(heightDp)
        var targetY = ((screenH * currentPieConfig.global.handleOffsetYPercent) - handleH / 2f).toInt()
        if (isImeVisible && currentPieConfig.global.imeMode == PieImeMode.SHIFT_UP) {
            val imeTop = screenH - currentImeHeightPx
            val maxY = imeTop - handleH - dpToPx(12f)
            targetY = minOf(targetY, maxY)
        }
        return targetY.coerceIn(dpToPx(24f), (screenH - handleH).coerceAtLeast(dpToPx(24f)))
    }

    private fun observePieConfig() {
        serviceScope.launch {
            pieConfigStore.configFlow.collectLatest { cfg ->
                currentPieConfig = cfg
                pieMenuView?.applyConfig(cfg)
                updatePieHandlesLayoutAndVisibility()
            }
        }
        serviceScope.launch {
            CoronaEventBus.piePaused.collectLatest { paused ->
                isPiePaused = paused
                updatePieHandlesLayoutAndVisibility()
            }
        }
    }

    private fun updatePieHandlesLayoutAndVisibility() {
        val g = currentPieConfig.global
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val locked = km?.isKeyguardLocked == true
        val blockedByIme = isImeVisible && g.imeMode == PieImeMode.HIDE
        val globalAllowed = g.pieEnabled && !isPiePaused && !isLandscape && !isFullscreen && !locked && !blockedByIme

        if (!globalAllowed && pieMenuView?.isOpen() == true) {
            pieMenuView?.closeImmediately()
        }

        val wPx = dpToPx(g.handleWidthDp)
        val hPx = dpToPx(g.handleHeightDp)
        val yPx = computeHandleY(g.handleHeightDp)

        leftHandleView?.let { v ->
            val p = leftHandleParams ?: return@let
            v.setHandleAlpha(g.handleAlpha)
            v.setBarThicknessDp(g.handleBarThicknessDp)
            p.width = wPx
            p.height = hPx
            p.y = yPx
            v.visibility = if (globalAllowed && g.leftHandleEnabled) View.VISIBLE else View.GONE
            if (v.isAttachedToWindow) {
                runCatching { windowManager.updateViewLayout(v, p) }
            }
        }
        rightHandleView?.let { v ->
            val p = rightHandleParams ?: return@let
            v.setHandleAlpha(g.handleAlpha)
            v.setBarThicknessDp(g.handleBarThicknessDp)
            p.width = wPx
            p.height = hPx
            p.y = yPx
            v.visibility = if (globalAllowed && g.rightHandleEnabled) View.VISIBLE else View.GONE
            if (v.isAttachedToWindow) {
                runCatching { windowManager.updateViewLayout(v, p) }
            }
        }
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
                    params.flags = params.flags and
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() and
                        WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM.inv() and
                        WindowManager.LayoutParams.FLAG_LOCAL_FOCUS_MODE.inv()
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    params.softInputMode =
                        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
                } else {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
                }
                if (curView.isAttachedToWindow) {
                    windowManager.updateViewLayout(curView, params)
                }
                android.util.Log.d(
                    "CoronaIme",
                    "onInputFocusChanged($focusable) flags=0x${Integer.toHexString(params.flags)} softInput=0x${Integer.toHexString(params.softInputMode)}"
                )
            },
            onOpenNotificationShade = {
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            },
            onLaunchVoiceAssistant = {
                launchSystemVoiceAssistant()
            },
            onDismissAssistantWave = {
                endAssistantWindow()
            },
            onOverlayCoveringCutoutChanged = { covering ->
                if (isIslandCoveringCutout != covering) {
                    isIslandCoveringCutout = covering
                    updateIslandVisibility()
                }
            },
            onBackdropBlurChanged = { enabled, radiusDp ->
                applyWindowBlur(islandView, islandParams, enabled, radiusDp)
            },
            onPointerActiveChanged = { active ->
                isIslandPointerActive = active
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

    private fun applyWindowBlur(
        targetView: View?,
        params: WindowManager.LayoutParams?,
        enabled: Boolean,
        radiusDp: Float
    ) {
        if (targetView == null || params == null) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val supported = com.xr232cg.corona.core.model.SurfaceStyleCompat.isCrossWindowBlurSupported(this)
        val want = enabled && supported && radiusDp > 0.5f
        if (want) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            params.blurBehindRadius = dpToPx(radiusDp).coerceAtLeast(1)
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            params.blurBehindRadius = 0
        }
        if (targetView.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(targetView, params) }
        }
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
        val receiver = SystemEventReceiver(
            isFeedbackEnabled = {
                currentConfig.islandEnabled && currentConfig.hardwareFeedbackEnabled
            },
            isUnlockAnimEnabled = {
                currentConfig.islandEnabled && currentConfig.unlockAnimEnabled
            },
            onUserUnlocked = {
                triggerUnlockedAnim("ACTION_USER_PRESENT")
            },
            onScreenOff = {
                resetBiometricState("ACTION_SCREEN_OFF")
            },
            onScreenOn = {
                updateIslandVisibility()
                logBiometricDiag("ACTION_SCREEN_ON")
            }
        ).apply {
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

    private fun registerAudioCallbacks() {
        val am = audioManager ?: return
        runCatching {
            am.registerAudioRecordingCallback(audioRecordingCallback, mainHandler)
        }
        runCatching {
            am.registerAudioPlaybackCallback(audioPlaybackCallback, mainHandler)
        }
    }

    private fun unregisterAudioCallbacks() {
        val am = audioManager ?: return
        runCatching { am.unregisterAudioRecordingCallback(audioRecordingCallback) }
        runCatching { am.unregisterAudioPlaybackCallback(audioPlaybackCallback) }
    }

    private fun launchSystemVoiceAssistant() {
        if (currentConfig.assistantWaveformEnabled) {
            isAssistantWindowActive = true
            mainHandler.removeCallbacks(assistantWindowTimeoutRunnable)
            mainHandler.removeCallbacks(assistantIdleClearRunnable)
            mainHandler.postDelayed(assistantWindowTimeoutRunnable, 25_000L)
            CoronaEventBus.updateAssistantWaveState(AssistantWaveState.LISTENING)
            mainHandler.postDelayed(assistantIdleClearRunnable, 4_500L)
        }

        val optionsBundle = if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                ).toBundle()
        } else {
            null
        }

        val primaryIntent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launched = runCatching {
            startActivity(primaryIntent, optionsBundle)
            true
        }.getOrDefault(false)
        if (!launched) {
            val fallbackOk = runCatching {
                startActivity(fallbackIntent, optionsBundle)
                true
            }.getOrDefault(false)
            if (!fallbackOk) {
                endAssistantWindow()
            }
        }
    }

    private fun endAssistantWindow() {
        isAssistantWindowActive = false
        mainHandler.removeCallbacks(assistantWindowTimeoutRunnable)
        mainHandler.removeCallbacks(assistantIdleClearRunnable)
        if (CoronaEventBus.assistantWaveState.value != AssistantWaveState.NONE) {
            CoronaEventBus.updateAssistantWaveState(AssistantWaveState.NONE)
        }
        CoronaEventBus.updateSystemRecordingActive(isRecordingCallbackActive)
    }

    private fun reconcileAudioAndAssistantState() {
        if (isAssistantWindowActive && currentConfig.assistantWaveformEnabled && currentConfig.islandEnabled) {
            when {
                isRecordingCallbackActive -> {
                    mainHandler.removeCallbacks(assistantIdleClearRunnable)
                    CoronaEventBus.updateAssistantWaveState(AssistantWaveState.LISTENING)
                }
                isAssistantPlaybackActive -> {
                    mainHandler.removeCallbacks(assistantIdleClearRunnable)
                    CoronaEventBus.updateAssistantWaveState(AssistantWaveState.SPEAKING)
                }
                else -> {
                    mainHandler.removeCallbacks(assistantIdleClearRunnable)
                    mainHandler.postDelayed(assistantIdleClearRunnable, 2_500L)
                }
            }
            CoronaEventBus.updateSystemRecordingActive(false)
        } else {
            CoronaEventBus.updateSystemRecordingActive(isRecordingCallbackActive && currentConfig.ongoingActivitiesEnabled)
        }
    }

    private fun resetBiometricState(reason: String) {
        mainHandler.removeCallbacks(biometricGraceExitRunnable)
        mainHandler.removeCallbacks(biometricTimeoutRunnable)
        mainHandler.removeCallbacks(unlockClearRunnable)
        biometricGraceScheduled = false
        isBiometricWindowVisible = false
        biometricStartedWhileLocked = false
        biometricCancelClicked = false
        if (CoronaEventBus.unlockAnimState.value != UnlockAnimState.NONE) {
            CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
        }
        android.util.Log.d("CoronaBiometric", "$reason -> NONE (full reset)")
    }

    private fun compactWindowSummary(): String {
        val list = runCatching { windows }.getOrNull().orEmpty()
        return list.mapNotNull { w ->
            val pkg = runCatching { w.root?.packageName?.toString().orEmpty() }.getOrDefault("")
            val title = runCatching { w.title?.toString().orEmpty() }.getOrDefault("")
            val cls = runCatching { w.root?.className?.toString().orEmpty() }.getOrDefault("")
            val interesting = pkg.contains("systemui") || pkg.contains("biometric") ||
                pkg.contains("aod") || pkg.contains("keyguard") || pkg.contains("authfw") ||
                pkg.contains("samsungpass")
            if (interesting) "$pkg/${cls.substringAfterLast('.')}/'$title'" else null
        }.joinToString(", ")
    }

    private fun logBiometricDiag(tag: String) {
        val pm = getSystemService(POWER_SERVICE) as? android.os.PowerManager
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val vis = islandView?.visibility
        android.util.Log.d(
            "CoronaBiometric",
            "$tag interactive=${pm?.isInteractive} locked=${km?.isKeyguardLocked} " +
                "state=${CoronaEventBus.unlockAnimState.value} islandVis=$vis wins=[${compactWindowSummary()}]"
        )
    }

    private fun isBiometricOverlayActive(): Boolean {
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val lockedNow = km?.isKeyguardLocked == true
        val windowList = runCatching { windows }.getOrNull().orEmpty()
        for (w in windowList) {
            val rootPkg = runCatching { w.root?.packageName?.toString().orEmpty() }.getOrDefault("")
            val title = runCatching { w.title?.toString().orEmpty() }.getOrDefault("")
            if (rootPkg in biometricPackages) return true
            if (rootPkg == "com.android.systemui" &&
                (biometricKeywords.any { title.contains(it, ignoreCase = true) } ||
                    (lockedNow && (title.contains("lock", ignoreCase = true) && title.contains("bio", ignoreCase = true))))
            ) return true
        }
        val activePkg = runCatching { rootInActiveWindow?.packageName?.toString().orEmpty() }.getOrDefault("")
        return activePkg in biometricPackages
    }

    private fun triggerUnlockedAnim(reason: String = "unknown") {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.UNLOCKED &&
            nowElapsed - lastUnlockedTriggerElapsedMs < 1000L
        ) {
            android.util.Log.d("CoronaBiometric", "triggerUnlockedAnim deduplicated reason=$reason")
            return
        }
        lastUnlockedTriggerElapsedMs = nowElapsed
        isBiometricWindowVisible = false
        biometricStartedWhileLocked = false
        biometricCancelClicked = false
        biometricGraceScheduled = false
        mainHandler.removeCallbacks(biometricGraceExitRunnable)
        mainHandler.removeCallbacks(biometricTimeoutRunnable)
        mainHandler.removeCallbacks(unlockClearRunnable)
        if (!currentConfig.islandEnabled || !currentConfig.unlockAnimEnabled) return
        updateIslandVisibility()
        logBiometricDiag("triggerUnlockedAnim($reason)")
        CoronaEventBus.updateUnlockAnimState(UnlockAnimState.UNLOCKED)
        mainHandler.postDelayed(unlockClearRunnable, 1250L)
    }

    private fun observeConfig() {
        serviceScope.launch {
            configStore.configFlow.collectLatest { cfg ->
                currentConfig = cfg
                CoronaEventBus.latestConfig = cfg
                val params = islandParams ?: return@collectLatest
                val view = islandView ?: return@collectLatest

                baseOffsetXPx = dpToPx(cfg.offsetX)
                params.y = dpToPx(cfg.offsetY)

                if (!cfg.unlockAnimEnabled && isBiometricWindowVisible) {
                    resetBiometricState("unlockAnimEnabled=false")
                }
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
        updatePieHandlesLayoutAndVisibility()
    }

    private fun syncHeadsUpSuppression(suppress: Boolean) {
        if (suppress) {
            if (!didSuppressHeadsUp &&
                (ShizukuBridge.hasWriteSecureSettingsPermission(this) || ShizukuBridge.isShizukuPermissionGranted())
            ) {
                wasHeadsUpEnabledBeforeSuppress = ShizukuBridge.getHeadsUpEnabled(this)
                val ok = ShizukuBridge.setHeadsUpEnabled(this, false)
                android.util.Log.d(
                    "CoronaHeadsUp",
                    "syncHeadsUpSuppression(true): prev=$wasHeadsUpEnabledBeforeSuppress ok=$ok"
                )
                if (ok) {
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
            val ok = ShizukuBridge.setHeadsUpEnabled(this, true)
            android.util.Log.d("CoronaHeadsUp", "restoreHeadsUpIfNeeded: ok=$ok")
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
                islandView?.updateBatteryState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.dndState.collectLatest { state ->
                islandView?.updateDndState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.systemModeState.collectLatest { state ->
                islandView?.updateSystemModeState(state)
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
        serviceScope.launch {
            CoronaEventBus.unlockAnimState.collectLatest { state ->
                islandView?.updateUnlockAnimState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.assistantWaveState.collectLatest { state ->
                islandView?.updateAssistantWaveState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.systemRecordingActive.collectLatest { active ->
                islandView?.updateSystemRecordingFallback(active)
            }
        }
        serviceScope.launch {
            ShizukuBridge.statusFlow.collectLatest { status ->
                if (status == ShizukuStatus.AUTHORIZED && currentConfig.suppressSystemHeadsUp && !didSuppressHeadsUp) {
                    syncHeadsUpSuppression(true)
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

        // Capture cancel click immediately while biometric dialog is visible
        if (event != null && event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED && isBiometricWindowVisible) {
            val clickText = event.text?.joinToString(" ").orEmpty()
            if (clickText.contains("取消") || clickText.contains("cancel", ignoreCase = true)) {
                biometricCancelClicked = true
                android.util.Log.d("CoronaBiometric", "cancel button clicked: '$clickText'")
            }
        }

        if (now - lastFullscreenCheckMs < 150L) return
        lastFullscreenCheckMs = now

        // Throttled debounced biometric scan state machine
        if (event != null && currentConfig.islandEnabled && currentConfig.unlockAnimEnabled) {
            val pkg = event.packageName?.toString().orEmpty()
            val cls = event.className?.toString().orEmpty()
            val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
            val lockedNow = km?.isKeyguardLocked == true

            if (lockedNow && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                now - lastLockscreenDiagLogMs > 300L
            ) {
                lastLockscreenDiagLogMs = now
                logBiometricDiag("lockscreenWin($pkg/${cls.substringAfterLast('.')})")
            }

            val isEventBio = pkg in biometricPackages ||
                (pkg == "com.android.systemui" && biometricKeywords.any { cls.contains(it, ignoreCase = true) })
            val overlayActive = isEventBio || isBiometricOverlayActive()

            if (overlayActive) {
                if (biometricGraceScheduled) {
                    mainHandler.removeCallbacks(biometricGraceExitRunnable)
                    biometricGraceScheduled = false
                }
                if (!isBiometricWindowVisible && CoronaEventBus.unlockAnimState.value != UnlockAnimState.UNLOCKED) {
                    isBiometricWindowVisible = true
                    biometricStartedWhileLocked = lockedNow
                    biometricCancelClicked = false
                    lastBiometricChangeMs = now
                    mainHandler.removeCallbacks(biometricTimeoutRunnable)
                    mainHandler.removeCallbacks(unlockClearRunnable)
                    CoronaEventBus.updateUnlockAnimState(UnlockAnimState.SCANNING)
                    mainHandler.postDelayed(biometricTimeoutRunnable, 15_000L)
                    android.util.Log.d(
                        "CoronaBiometric",
                        "enter SCANNING pkg=$pkg cls=$cls locked=$lockedNow"
                    )
                }
            } else if (isBiometricWindowVisible && now - lastBiometricChangeMs > 180L && !biometricGraceScheduled) {
                // Schedule grace exit ONCE so continuous events cannot starve it to 15s timeout
                biometricGraceScheduled = true
                mainHandler.postDelayed(biometricGraceExitRunnable, 400L)
            }
        }

        val windowList = runCatching { windows }.getOrNull() ?: return
        val rect = Rect()
        var hasStatusBar = false
        var hasAppWindow = false
        var imeDetected = false
        var imeHeight = 0
        val screenH = resources.displayMetrics.heightPixels
        val maxStatusBarHeight = dpToPx(64f)

        for (w in windowList) {
            when (w.type) {
                AccessibilityWindowInfo.TYPE_SYSTEM -> {
                    w.getBoundsInScreen(rect)
                    if (rect.top == 0 && rect.height() in 1..maxStatusBarHeight) {
                        hasStatusBar = true
                    }
                }
                AccessibilityWindowInfo.TYPE_APPLICATION -> {
                    hasAppWindow = true
                }
                AccessibilityWindowInfo.TYPE_INPUT_METHOD -> {
                    w.getBoundsInScreen(rect)
                    if (rect.height() > dpToPx(80f)) {
                        imeDetected = true
                        imeHeight = maxOf(imeHeight, (screenH - rect.top).coerceAtLeast(rect.height()))
                    }
                }
            }
        }

        if (imeDetected != isImeVisible || imeHeight != currentImeHeightPx) {
            isImeVisible = imeDetected
            currentImeHeightPx = imeHeight
            CoronaEventBus.updateImeState(imeDetected, imeHeight)
            updatePieHandlesLayoutAndVisibility()
        }

        // Do not hide or flash the island while user is actively dragging / pulling down
        if (isIslandPointerActive) return

        val nextFullscreen = hasAppWindow && !hasStatusBar
        if (nextFullscreen != isFullscreen) {
            isFullscreen = nextFullscreen
            updateIslandVisibility()
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterSystemReceiver()
        unregisterAudioCallbacks()
        mainHandler.removeCallbacksAndMessages(null)
        restoreHeadsUpIfNeeded()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterSystemReceiver()
        unregisterAudioCallbacks()
        mainHandler.removeCallbacksAndMessages(null)
        restoreHeadsUpIfNeeded()
        serviceScope.cancel()
        islandView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        energyRingView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        edgeLightingView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        leftHandleView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        rightHandleView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        pieMenuView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
