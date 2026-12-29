package com.xr232cg.corona.island

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.xr232cg.corona.MainActivity
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.AssistantWaveState
import com.xr232cg.corona.core.bus.BatteryState
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.DndState
import com.xr232cg.corona.core.bus.MediaState
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.bus.NotificationReplyAction
import com.xr232cg.corona.core.bus.SystemModeState
import com.xr232cg.corona.core.bus.UnlockAnimState
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import com.xr232cg.corona.core.model.SurfaceStyle
import com.xr232cg.corona.core.model.SurfaceStyleCompat
import com.xr232cg.corona.core.model.SystemEventToast
import com.xr232cg.corona.core.util.CoronaHaptics
import com.xr232cg.corona.services.OutputSwitcherActivity
import com.xr232cg.corona.services.ShizukuBridge
import java.util.Locale
import kotlin.math.abs

class DynamicIslandView(
    context: Context,
    private val onSizeChanged: (widthPx: Int, heightPx: Int, splitXOffsetPx: Int) -> Unit,
    private val onInputFocusChanged: (focusable: Boolean) -> Unit,
    private val onOpenNotificationShade: () -> Unit = {},
    private val onLaunchVoiceAssistant: () -> Unit = {},
    private val onDismissAssistantWave: () -> Unit = {},
    private val onOverlayCoveringCutoutChanged: (Boolean) -> Unit = {},
    private val onBackdropBlurChanged: (enabled: Boolean, radiusDp: Float) -> Unit = { _, _ -> },
    private val onPointerActiveChanged: (Boolean) -> Unit = {}
) : LinearLayout(context) {

    companion object {
        private const val MEDIA_KEY = "__MEDIA__"
        private const val FALLBACK_RECORDING_KEY = "__SYS_RECORDING__"
        private const val DND_KEY = "__STATUS_DND__"
        private const val MODE_KEY = "__STATUS_MODE__"
        private const val CHARGING_KEY = "__STATUS_CHARGING__"
        private const val MEDIA_COLLAPSED_WIDTH_RATIO = 1.45f
        private const val MEDIA_COLLAPSED_MIN_EXTRA_DP = 56f
        private const val MEDIA_COLLAPSED_MIN_TOTAL_DP = 148f
        private const val MEDIA_COLLAPSED_MAX_SCREEN_RATIO = 0.62f
        private const val SPLIT_GAP_DP = 5f
    }

    private enum class DisplayMode {
        IDLE,
        MEDIA_COLLAPSED,
        MEDIA_EXPANDED,
        ACTIVITY_COLLAPSED,
        ACTIVITY_EXPANDED,
        NOTIFICATION,
        SYSTEM_TOAST,
        UNLOCK_ANIM,
        ASSISTANT_WAVE
    }

    private sealed class QueueItem(val key: String, val priority: Int, val updatedAt: Long) {
        class Media(val state: MediaState) : QueueItem(MEDIA_KEY, ActivityType.MEDIA.priority, 0L)
        class Activity(val activity: IslandActivity) :
            QueueItem(activity.key, activity.type.priority, activity.updatedAt)
    }

    private var currentConfig = IslandConfig()
    private var localizedContext: Context = CoronaLocale.localizedContext(context, currentConfig.appLanguage)
    private var mode = DisplayMode.IDLE
    private var mediaState = MediaState()
    private var batteryState = BatteryState()
    private var dndState = DndState()
    private var systemModeState = SystemModeState()
    private var ongoingActivities: List<IslandActivity> = emptyList()
    private var allCandidateItems: List<QueueItem> = emptyList()
    private var notificationPayload: NotificationPayload? = null
    private var activeToast: SystemEventToast? = null
    private var activeToastId: Long = -1L
    private var swappedSecondaryKey: String? = null
    private var primaryItem: QueueItem? = null
    private var secondaryItem: QueueItem? = null
    private var lastBackdropBlurEnabled = false
    private var lastBackdropBlurRadius = -1f
    private var unlockAnimState: UnlockAnimState = UnlockAnimState.NONE
    private var assistantWaveState: AssistantWaveState = AssistantWaveState.NONE
    private var systemRecordingFallback = false
    private var sampledArtRef: Bitmap? = null
    private var dynamicAccentColor: Int = Color.parseColor("#0A84FF")
    private var effectiveAccentColor: Int = Color.parseColor("#0A84FF")
    private var borderFlashActive = false
    private var appliedMediaBlurRadius: Float = -1f

    private var cutoutWidthPx: Int = dpToPx(36f)
    private var cutoutBottomPx: Int = dpToPx(38f)
    private var windowTopYPx: Int = dpToPx(currentConfig.offsetY)

    private var isReplying = false
    private var activeReplyAction: NotificationReplyAction? = null
    private var pendingNotificationWhileReplying: NotificationPayload? = null
    private var replyKeyboardRunnable: Runnable? = null
    private var isSeeking = false
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var swipeTriggered = false
    private var horizontalDraggingNotif = false
    private var touchDownInNotifActions = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val tempRect = Rect()
    private val tempScreenLoc = IntArray(2)
    private val ignoredNotifSignatures = LinkedHashSet<String>()

    private var currentMainWidthPx = dpToPx(currentConfig.widthDp)
    private var currentHeightPx = dpToPx(currentConfig.heightDp)

    private val widthSpringHolder = FloatValueHolder(currentMainWidthPx.toFloat())
    private val heightSpringHolder = FloatValueHolder(currentHeightPx.toFloat())
    private val widthSpring = SpringAnimation(widthSpringHolder).apply {
        spring = SpringForce().apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
        }
        addUpdateListener { _, value, _ ->
            currentMainWidthPx = value.toInt().coerceAtLeast(1)
            dispatchLayoutSize()
        }
    }
    private val heightSpring = SpringAnimation(heightSpringHolder).apply {
        spring = SpringForce().apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
        }
        addUpdateListener { _, value, _ ->
            currentHeightPx = value.toInt().coerceAtLeast(1)
            dispatchLayoutSize()
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoDismissRunnable = Runnable {
        if (!isReplying && mode == DisplayMode.NOTIFICATION) {
            dismissActiveNotificationPanel()
        }
    }
    private val toastDismissRunnable = Runnable {
        val targetId = activeToastId
        if (targetId != -1L) {
            CoronaEventBus.clearSystemToast(targetId)
            exitSystemToastIfActive(targetId)
        }
    }
    private val chronometerRunnable = object : Runnable {
        override fun run() {
            val act = (primaryItem as? QueueItem.Activity)?.activity
            if (act != null && !act.isPaused && act.chronometerTargetEpochMs > 0L &&
                (mode == DisplayMode.ACTIVITY_COLLAPSED || mode == DisplayMode.ACTIVITY_EXPANDED)
            ) {
                if (act.isCountDown && act.chronometerTargetEpochMs - System.currentTimeMillis() <= 0L) {
                    activityBadgeView.text = "00:00"
                    activityExpandedBadgeView.text = "00:00"
                    return
                }
                val formatted = ActivityParser.formatChronometer(act.chronometerTargetEpochMs, act.isCountDown)
                activityBadgeView.text = formatted
                activityExpandedBadgeView.text = formatted
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val bgDrawable = IslandCapsuleDrawable(resources.displayMetrics.density).apply {
        cornerRadiusPx = dpToPx(currentConfig.cornerRadiusDp).toFloat()
    }
    private val secondaryBgDrawable = IslandCapsuleDrawable(resources.displayMetrics.density).apply {
        cornerRadiusPx = dpToPx(currentConfig.heightDp / 2f).toFloat()
    }

    private val mainCapsuleContainer = FrameLayout(context).apply {
        background = bgDrawable
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, bgDrawable.cornerRadiusPx)
            }
        }
    }

    private val bounceScaleXSpring = SpringAnimation(mainCapsuleContainer, DynamicAnimation.SCALE_X, 1f).apply {
        spring = SpringForce(1f).apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = 0.42f
        }
    }
    private val bounceScaleYSpring = SpringAnimation(mainCapsuleContainer, DynamicAnimation.SCALE_Y, 1f).apply {
        spring = SpringForce(1f).apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = 0.42f
        }
    }
    private val borderFlashResetRunnable = Runnable {
        borderFlashActive = false
        updateCapsuleBorderGlow()
    }

    private val secondaryPillContainer = FrameLayout(context).apply {
        background = secondaryBgDrawable
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        visibility = GONE
        setOnClickListener { handleSecondaryPillClick() }
    }
    private val secondaryIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(10f).toFloat())
    }

    // --- Media Blurred Background Layer ---
    private val mediaBgImageView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        visibility = GONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRenderEffect(RenderEffect.createBlurEffect(48f, 48f, Shader.TileMode.CLAMP))
        }
    }
    private val mediaBgScrimView = View(context).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#E6000000"),
                Color.parseColor("#99000000"),
                Color.parseColor("#D9000000")
            )
        )
        visibility = GONE
    }

    // --- Top Safe Zone Tap-to-Collapse Overlay ---
    private val collapseTapZone = View(context).apply {
        visibility = GONE
        setOnClickListener { handleTopSafeZoneClick() }
    }

    // --- Collapsed Media 3-Column Views ---
    private val collapsedMediaRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(8f), 0)
        visibility = GONE
    }
    private val miniArtView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(6f).toFloat())
    }
    private val mediaCutoutGapView = View(context)
    private val miniMediaStatusView = MiniMediaStatusView(context)
    private val miniMediaTouchArea = FrameLayout(context).apply {
        setPadding(dpToPx(8f), 0, dpToPx(8f), 0)
        setOnClickListener {
            if (currentConfig.mediaRightTapPlayPauseEnabled && mode == DisplayMode.MEDIA_COLLAPSED) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                CoronaEventBus.mediaControlDelegate?.togglePlayPause()
            } else {
                handleRootClick()
            }
        }
        setOnLongClickListener { handleRootLongClick() }
        // Must come AFTER setOnClickListener/setOnLongClickListener because Android forces clickable=true when setting listeners
        isClickable = currentConfig.mediaRightTapPlayPauseEnabled
        isFocusable = currentConfig.mediaRightTapPlayPauseEnabled
    }

    // --- Collapsed Activity 3-Column Views ---
    private val collapsedActivityRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(8f), 0)
        visibility = GONE
    }
    private val activityMiniIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(6f).toFloat())
    }
    private val activityRecordingDotView = RecordingDotView(context).apply {
        visibility = GONE
    }
    private val activityCutoutGapView = View(context)
    private val activityBadgeView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 11f
        fontFeatureSettings = "tnum"
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }

    // --- Expanded Media Views ---
    private val mediaExpandedLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(16f), topSafeZoneHeightPx(), dpToPx(16f), dpToPx(12f))
        visibility = GONE
        setOnClickListener { openActiveMediaApp() }
    }
    private val mediaArtView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(12f).toFloat())
    }
    private val mediaTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 15f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val mediaArtistView = TextView(context).apply {
        setTextColor(Color.parseColor("#B8FFFFFF"))
        textSize = 12.5f
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val mediaSeekBar = MediaWaveSeekBar(context).apply {
        setStyle(currentConfig.mediaProgressStyle)
        setAccentColor(effectiveAccentColor)
        onSeekListener = object : MediaWaveSeekBar.OnSeekListener {
            override fun onStartTracking(seekBar: MediaWaveSeekBar) {
                isSeeking = true
            }
            override fun onProgressChanged(seekBar: MediaWaveSeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    mediaElapsedView.text = formatMs(progress.toLong())
                }
            }
            override fun onStopTracking(seekBar: MediaWaveSeekBar, progress: Int) {
                isSeeking = false
                CoronaEventBus.mediaControlDelegate?.seekTo(progress.toLong())
            }
        }
    }
    private val mediaElapsedView = TextView(context).apply {
        setTextColor(Color.parseColor("#B3FFFFFF"))
        textSize = 11f
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        fontFeatureSettings = "tnum"
        minWidth = dpToPx(38f)
    }
    private val mediaDurationView = TextView(context).apply {
        setTextColor(Color.parseColor("#B3FFFFFF"))
        textSize = 11f
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        fontFeatureSettings = "tnum"
        minWidth = dpToPx(38f)
    }
    private val switchSessionBtn = makeCircleIconButton(R.drawable.ic_corona_switch) {
        CoronaEventBus.mediaControlDelegate?.switchSession(1)
    }
    private val prevBtn = makeCircleIconButton(R.drawable.ic_corona_prev) {
        CoronaEventBus.mediaControlDelegate?.skipToPrevious()
    }
    private val playPauseBtn = makeCircleIconButton(R.drawable.ic_corona_play, emphasized = true) {
        CoronaEventBus.mediaControlDelegate?.togglePlayPause()
    }
    private val nextBtn = makeCircleIconButton(R.drawable.ic_corona_next) {
        CoronaEventBus.mediaControlDelegate?.skipToNext()
    }
    private val audioOutputBtn = makeCircleIconButton(R.drawable.ic_corona_output) {
        openSystemAudioOutputPanel()
    }.apply {
        setOnLongClickListener {
            showMusicVolumeSlider()
            true
        }
    }

    // --- Expanded Activity Views ---
    private val activityExpandedLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(16f), topSafeZoneHeightPx(), dpToPx(16f), dpToPx(12f))
        visibility = GONE
    }
    private val activityExpandedIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(8f).toFloat())
    }
    private val activityExpandedRecDotView = RecordingDotView(context).apply {
        visibility = GONE
    }
    private val activityExpandedTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val activityExpandedSubtitleView = TextView(context).apply {
        setTextColor(Color.parseColor("#B3FFFFFF"))
        textSize = 12f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    private val activityExpandedBadgeView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }
    private val activityProgressBar = ProgressBar(
        context,
        null,
        android.R.attr.progressBarStyleHorizontal
    ).apply {
        visibility = GONE
    }
    private val activityActionsContainer = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val activityActionsScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        visibility = GONE
        addView(activityActionsContainer)
    }

    // --- System Event Toast Views (Below Safe Zone) ---
    private val systemToastLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(10f))
        visibility = GONE
    }
    private val toastIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }
    private val toastTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val toastSubtitleView = TextView(context).apply {
        setTextColor(Color.parseColor("#CCFFFFFF"))
        textSize = 12f
        fontFeatureSettings = "tnum"
        maxLines = 1
    }

    // --- Compact System Event Pill (3-Column centered on cutout) ---
    private val compactToastRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(8f), 0)
        visibility = GONE
    }
    private val compactToastIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }
    private val compactToastCutoutGap = View(context)
    private val compactToastBadgeView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 11f
        setTypeface(typeface, Typeface.BOLD)
        fontFeatureSettings = "tnum"
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }

    // --- Compact Unlock Pill (3-Column centered on cutout) ---
    private val compactUnlockRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(8f), 0)
        visibility = GONE
    }
    private val compactUnlockLabelView = TextView(context).apply {
        setTextColor(Color.parseColor("#B8E6FF"))
        textSize = 10.5f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
    }
    private val compactUnlockCutoutGap = View(context)
    private val compactUnlockAnimView = UnlockAnimView(context)

    // --- Notification Views ---
    private val notifLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(12f))
        visibility = GONE
    }
    private val notifIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(10f).toFloat())
    }
    private val notifHeaderView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val notifCloseBtn = makeCircleTextButton("✕") { dismissActiveNotificationPanel() }
    private val notifBodyView = TextView(context).apply {
        setTextColor(Color.parseColor("#CCFFFFFF"))
        textSize = 12f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        setLineSpacing(dpToPx(2f).toFloat(), 1f)
    }
    private val notifBigPictureView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(10f).toFloat())
        visibility = GONE
    }
    private val notifActionsRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    private val replyBtn = makePillActionButton(localizedContext.getString(R.string.island_reply)) { enterReplyMode() }
    private val markReadBtn = makePillActionButton(localizedContext.getString(R.string.island_mark_read)) {
        val payload = notificationPayload ?: return@makePillActionButton
        payload.markReadIntent?.let { ReplyHandler.triggerMarkRead(it) }
        CoronaEventBus.notificationActionDelegate?.dismissSystemNotification(payload.key)
        dismissActiveNotificationPanel()
    }
    private val replyInputRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = GONE
    }
    private val replyEditText = EditText(context).apply {
        hint = localizedContext.getString(R.string.island_reply_hint)
        setHintTextColor(Color.parseColor("#80FFFFFF"))
        setTextColor(Color.WHITE)
        textSize = 13f
        imeOptions = EditorInfo.IME_ACTION_SEND
        setSingleLine(true)
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#26FFFFFF"))
            setStroke(dpToPx(1f), Color.parseColor("#1FFFFFFF"))
            cornerRadius = dpToPx(14f).toFloat()
        }
        setPadding(dpToPx(12f), dpToPx(7f), dpToPx(12f), dpToPx(7f))
        setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitReply()
                true
            } else false
        }
    }
    private val notifActionsContainer = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val notifActionsScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        visibility = GONE
        addView(notifActionsContainer)
    }
    private val sendReplyBtn = makePillActionButton(localizedContext.getString(R.string.island_send)) { submitReply() }

    // --- Unlock Animation Overlay Views ---
    private val unlockAnimLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(10f))
        visibility = GONE
    }
    private val unlockAnimView = UnlockAnimView(context)
    private val unlockAnimLabelView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
    }

    // --- Voice Assistant Waveform Views ---
    private val assistantWaveLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(10f))
        visibility = GONE
    }
    private val assistantWaveView = AssistantWaveformView(context)
    private val assistantLabelView = TextView(context).apply {
        setTextColor(Color.parseColor("#E6FFFFFF"))
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = null

        buildCollapsedMediaRow()
        buildCollapsedActivityRow()
        buildMediaExpandedLayout()
        buildActivityExpandedLayout()
        buildSystemToastLayout()
        buildCompactToastRow()
        buildNotificationLayout()
        buildUnlockAnimLayout()
        buildCompactUnlockRow()
        buildAssistantWaveLayout()

        mainCapsuleContainer.addView(
            mediaBgImageView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            mediaBgScrimView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            collapsedMediaRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            collapsedActivityRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            mediaExpandedLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            activityExpandedLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            systemToastLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            compactToastRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            notifLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            unlockAnimLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            compactUnlockRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            assistantWaveLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            collapseTapZone,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, topSafeZoneHeightPx())
        )

        val pillIconSize = dpToPx(18f)
        secondaryPillContainer.addView(
            secondaryIconView,
            FrameLayout.LayoutParams(pillIconSize, pillIconSize, Gravity.CENTER)
        )

        rebuildRootChildOrder()
        mainCapsuleContainer.setOnClickListener { handleRootClick() }
        mainCapsuleContainer.setOnLongClickListener { handleRootLongClick() }
    }

    private fun rebuildRootChildOrder() {
        removeAllViews()
        val pillSize = secondaryPillSizePx()
        val gap = dpToPx(SPLIT_GAP_DP)
        val mainLp = LayoutParams(currentMainWidthPx, currentHeightPx)
        val pillLp = LayoutParams(pillSize, pillSize).apply {
            if (currentConfig.splitPillSide == "RIGHT") {
                marginStart = gap
                marginEnd = 0
            } else {
                marginStart = 0
                marginEnd = gap
            }
        }
        if (currentConfig.splitPillSide == "RIGHT") {
            addView(mainCapsuleContainer, mainLp)
            addView(secondaryPillContainer, pillLp)
        } else {
            addView(secondaryPillContainer, pillLp)
            addView(mainCapsuleContainer, mainLp)
        }
    }

    private fun buildCollapsedMediaRow() {
        val leftWing = FrameLayout(context).apply {
            val artSize = dpToPx(20f)
            addView(
                miniArtView,
                FrameLayout.LayoutParams(artSize, artSize, Gravity.START or Gravity.CENTER_VERTICAL)
            )
        }
        miniMediaTouchArea.addView(
            miniMediaStatusView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        val rightWing = FrameLayout(context).apply {
            addView(
                miniMediaTouchArea,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            )
        }
        collapsedMediaRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        collapsedMediaRow.addView(mediaCutoutGapView, LayoutParams(collapsedCenterGapPx(), 1))
        collapsedMediaRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }

    private fun buildCollapsedActivityRow() {
        val leftWing = FrameLayout(context).apply {
            val iconSize = dpToPx(18f)
            addView(
                activityMiniIconView,
                FrameLayout.LayoutParams(iconSize, iconSize, Gravity.START or Gravity.CENTER_VERTICAL)
            )
            addView(
                activityRecordingDotView,
                FrameLayout.LayoutParams(dpToPx(14f), dpToPx(14f), Gravity.START or Gravity.CENTER_VERTICAL).apply {
                    marginStart = dpToPx(2f)
                }
            )
        }
        val rightWing = FrameLayout(context).apply {
            addView(
                activityBadgeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            )
        }
        collapsedActivityRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        collapsedActivityRow.addView(activityCutoutGapView, LayoutParams(collapsedCenterGapPx(), 1))
        collapsedActivityRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }

    private fun buildMediaExpandedLayout() {
        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val artSize = dpToPx(52f)
        topRow.addView(mediaArtView, LayoutParams(artSize, artSize))

        val infoCol = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(12f), 0, dpToPx(4f), 0)
        }
        infoCol.addView(mediaTitleView)
        infoCol.addView(mediaArtistView)
        topRow.addView(infoCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        val seekRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpToPx(8f), 0, dpToPx(4f))
        }
        seekRow.addView(mediaElapsedView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        seekRow.addView(
            mediaSeekBar,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(6f)
                marginEnd = dpToPx(6f)
            }
        )
        seekRow.addView(mediaDurationView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        val controlsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(4f), 0, 0)
        }
        val sideBtnSize = dpToPx(36f)
        val skipBtnSize = dpToPx(40f)
        val playBtnSize = dpToPx(48f)

        controlsRow.addView(switchSessionBtn, LayoutParams(sideBtnSize, sideBtnSize))
        controlsRow.addView(View(context), LayoutParams(0, 1, 1f))
        controlsRow.addView(prevBtn, LayoutParams(skipBtnSize, skipBtnSize))
        controlsRow.addView(
            playPauseBtn,
            LayoutParams(playBtnSize, playBtnSize).apply {
                marginStart = dpToPx(14f)
                marginEnd = dpToPx(14f)
            }
        )
        controlsRow.addView(nextBtn, LayoutParams(skipBtnSize, skipBtnSize))
        controlsRow.addView(View(context), LayoutParams(0, 1, 1f))
        controlsRow.addView(audioOutputBtn, LayoutParams(sideBtnSize, sideBtnSize))

        mediaExpandedLayout.addView(topRow)
        mediaExpandedLayout.addView(seekRow)
        mediaExpandedLayout.addView(controlsRow)
    }

    private fun buildActivityExpandedLayout() {
        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconWrap = FrameLayout(context)
        val iconSize = dpToPx(36f)
        iconWrap.addView(activityExpandedIconView, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
        iconWrap.addView(
            activityExpandedRecDotView,
            FrameLayout.LayoutParams(dpToPx(14f), dpToPx(14f), Gravity.BOTTOM or Gravity.END)
        )
        topRow.addView(iconWrap, LayoutParams(iconSize, iconSize))

        val infoCol = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(10f), 0, dpToPx(8f), 0)
        }
        infoCol.addView(activityExpandedTitleView)
        infoCol.addView(activityExpandedSubtitleView)
        topRow.addView(infoCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topRow.addView(activityExpandedBadgeView)

        activityExpandedLayout.addView(topRow)
        activityExpandedLayout.addView(
            activityProgressBar,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(8f)
            }
        )
        activityExpandedLayout.addView(
            activityActionsScroll,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(8f)
            }
        )
    }

    private fun buildSystemToastLayout() {
        val iconSize = dpToPx(18f)
        systemToastLayout.addView(toastIconView, LayoutParams(iconSize, iconSize))
        systemToastLayout.addView(
            toastTitleView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(8f)
            }
        )
        systemToastLayout.addView(
            toastSubtitleView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dpToPx(6f)
            }
        )
    }

    private fun buildNotificationLayout() {
        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.TOP
        }
        val iconSize = dpToPx(36f)
        topRow.addView(
            notifIconView,
            LayoutParams(iconSize, iconSize).apply {
                marginEnd = dpToPx(10f)
                topMargin = dpToPx(2f)
            }
        )

        val textCol = LinearLayout(context).apply {
            orientation = VERTICAL
        }
        val headerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(
            notifHeaderView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(8f)
            }
        )
        val closeSize = dpToPx(28f)
        headerRow.addView(notifCloseBtn, LayoutParams(closeSize, closeSize))

        textCol.addView(headerRow)
        textCol.addView(
            notifBodyView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(3f)
            }
        )
        topRow.addView(textCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        notifLayout.addView(topRow)
        notifLayout.addView(
            notifBigPictureView,
            LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(132f)).apply {
                topMargin = dpToPx(10f)
            }
        )
        notifLayout.addView(
            notifActionsScroll,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(10f)
            }
        )
        notifActionsRow.addView(
            markReadBtn,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dpToPx(8f)
            }
        )
        notifActionsRow.addView(replyBtn)
        notifLayout.addView(
            notifActionsRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(10f)
            }
        )

        replyInputRow.addView(replyEditText, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        replyInputRow.addView(
            sendReplyBtn,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dpToPx(8f)
            }
        )
        notifLayout.addView(
            replyInputRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(10f)
            }
        )
    }

    private fun buildCompactToastRow() {
        val leftWing = FrameLayout(context).apply {
            val iconSize = dpToPx(16f)
            addView(
                compactToastIconView,
                FrameLayout.LayoutParams(iconSize, iconSize, Gravity.START or Gravity.CENTER_VERTICAL)
            )
        }
        val rightWing = FrameLayout(context).apply {
            addView(
                compactToastBadgeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            )
        }
        compactToastRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        compactToastRow.addView(compactToastCutoutGap, LayoutParams(collapsedCenterGapPx(), 1))
        compactToastRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }

    private fun buildCompactUnlockRow() {
        val leftWing = FrameLayout(context).apply {
            addView(
                compactUnlockLabelView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            )
        }
        val rightWing = FrameLayout(context).apply {
            val animSize = dpToPx(22f)
            addView(
                compactUnlockAnimView,
                FrameLayout.LayoutParams(animSize, animSize, Gravity.END or Gravity.CENTER_VERTICAL)
            )
        }
        compactUnlockRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        compactUnlockRow.addView(compactUnlockCutoutGap, LayoutParams(collapsedCenterGapPx(), 1))
        compactUnlockRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }

    private fun buildUnlockAnimLayout() {
        val animSize = dpToPx(34f)
        unlockAnimLayout.addView(unlockAnimView, LayoutParams(animSize, animSize))
        unlockAnimLayout.addView(
            unlockAnimLabelView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dpToPx(10f)
            }
        )
    }

    private fun buildAssistantWaveLayout() {
        assistantWaveLayout.addView(assistantWaveView, LayoutParams(dpToPx(72f), dpToPx(24f)))
        assistantWaveLayout.addView(
            assistantLabelView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(12f)
            }
        )
    }

    fun updateCutoutMetrics(widthPx: Int, bottomPx: Int, windowTopY: Int) {
        val changed = cutoutWidthPx != widthPx || cutoutBottomPx != bottomPx || windowTopYPx != windowTopY
        cutoutWidthPx = widthPx
        cutoutBottomPx = bottomPx
        windowTopYPx = windowTopY
        if (changed) {
            applySafeZonePadding()
            if (mode != DisplayMode.IDLE) {
                transitionTo(mode)
            }
        }
    }

    private fun topSafeZoneHeightPx(): Int {
        val cutoutRelBottom = (cutoutBottomPx - windowTopYPx).coerceAtLeast(0)
        return maxOf(dpToPx(24f), cutoutRelBottom) + dpToPx(6f)
    }

    private fun collapsedCenterGapPx(): Int = cutoutWidthPx + dpToPx(12f)

    private fun secondaryPillSizePx(): Int = minOf(dpToPx(currentConfig.heightDp), dpToPx(32f))

    private fun applySafeZonePadding() {
        val topPad = topSafeZoneHeightPx()
        mediaExpandedLayout.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))
        activityExpandedLayout.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))
        systemToastLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(10f))
        notifLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(12f))
        unlockAnimLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(10f))
        assistantWaveLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(10f))

        (collapseTapZone.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            lp.height = topPad
            collapseTapZone.layoutParams = lp
        }
        val gapW = collapsedCenterGapPx()
        (mediaCutoutGapView.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            mediaCutoutGapView.layoutParams = lp
        }
        (activityCutoutGapView.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            activityCutoutGapView.layoutParams = lp
        }
        (compactToastCutoutGap.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            compactToastCutoutGap.layoutParams = lp
        }
        (compactUnlockCutoutGap.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            compactUnlockCutoutGap.layoutParams = lp
        }
    }

    fun currentTotalWidthPxValue(): Int {
        return if (secondaryPillContainer.visibility == VISIBLE) {
            currentMainWidthPx + dpToPx(SPLIT_GAP_DP) + secondaryPillSizePx()
        } else {
            currentMainWidthPx
        }
    }

    fun currentHeightPxValue(): Int = currentHeightPx

    fun currentSplitXOffsetPxValue(): Int {
        if (secondaryPillContainer.visibility != VISIBLE) return 0
        val offset = (dpToPx(SPLIT_GAP_DP) + secondaryPillSizePx()) / 2
        return if (currentConfig.splitPillSide == "RIGHT") offset else -offset
    }

    fun applyConfig(config: IslandConfig, notifySizeChanged: Boolean = true) {
        val prevQuickReply = currentConfig.notificationQuickReplyEnabled
        val prevSplit = currentConfig.splitIslandEnabled
        val prevSide = currentConfig.splitPillSide
        val prevOngoing = currentConfig.ongoingActivitiesEnabled
        val prevMedia = currentConfig.mediaModuleEnabled
        val prevBlur = currentConfig.mediaBlurBackgroundEnabled
        val prevBlurRadius = currentConfig.mediaBlurRadius
        val prevRightTap = currentConfig.mediaRightTapPlayPauseEnabled
        val prevOutputBtn = currentConfig.mediaOutputButtonEnabled
        val prevLang = currentConfig.appLanguage
        val prevAccentMode = currentConfig.accentColorMode
        val prevCustomAccent = currentConfig.customAccentColor
        val prevGlow = currentConfig.capsuleBorderGlowEnabled
        val prevProgressStyle = currentConfig.mediaProgressStyle
        val prevUnlockEnabled = currentConfig.unlockAnimEnabled
        val prevAssistantEnabled = currentConfig.assistantWaveformEnabled
        val prevCompactEvents = currentConfig.compactSystemEventsEnabled
        val prevSurfaceStyle = currentConfig.islandSurfaceStyle
        val prevGlassOpacity = currentConfig.islandGlassOpacity
        val prevBackdropBlur = currentConfig.islandBackdropBlurOnExpand
        val prevRetroDepth = currentConfig.islandRetroDepthDp
        val prevDndPill = currentConfig.showDndStatusPill
        val prevModePill = currentConfig.showSystemModePill
        val prevChargingPill = currentConfig.showChargingOngoingPill

        currentConfig = config
        if (prevLang != config.appLanguage) {
            localizedContext = CoronaLocale.localizedContext(context, config.appLanguage)
            refreshLocalizedTexts()
        }
        if (prevAccentMode != config.accentColorMode || prevCustomAccent != config.customAccentColor) {
            recomputeEffectiveAccentColor()
        }
        if (prevGlow != config.capsuleBorderGlowEnabled ||
            prevSurfaceStyle != config.islandSurfaceStyle ||
            prevGlassOpacity != config.islandGlassOpacity ||
            prevRetroDepth != config.islandRetroDepthDp
        ) {
            updateCapsuleBorderGlow()
            if (prevSurfaceStyle != config.islandSurfaceStyle) {
                reapplyButtonStyles()
            }
        }
        if (prevBackdropBlur != config.islandBackdropBlurOnExpand ||
            prevSurfaceStyle != config.islandSurfaceStyle
        ) {
            updateBackdropBlurState(mode)
        }
        if (prevProgressStyle != config.mediaProgressStyle) {
            mediaSeekBar.setStyle(config.mediaProgressStyle)
        }
        if (!config.unlockAnimEnabled && prevUnlockEnabled && unlockAnimState != UnlockAnimState.NONE) {
            unlockAnimState = UnlockAnimState.NONE
            unlockAnimView.setState(UnlockAnimState.NONE)
            compactUnlockAnimView.setState(UnlockAnimState.NONE)
            reconcileQueueAndDisplay(forceTransition = true)
        }
        if (!config.assistantWaveformEnabled && prevAssistantEnabled && assistantWaveState != AssistantWaveState.NONE) {
            assistantWaveState = AssistantWaveState.NONE
            assistantWaveView.setState(AssistantWaveState.NONE)
            reconcileQueueAndDisplay(forceTransition = true)
        }
        if (prevCompactEvents != config.compactSystemEventsEnabled &&
            (mode == DisplayMode.SYSTEM_TOAST || mode == DisplayMode.UNLOCK_ANIM)
        ) {
            transitionTo(mode)
            return
        }

        bgDrawable.cornerRadiusPx = dpToPx(config.cornerRadiusDp).toFloat()
        updateCapsuleBorderGlow()
        mainCapsuleContainer.invalidateOutline()
        val pillSize = secondaryPillSizePx()
        secondaryBgDrawable.cornerRadiusPx = pillSize / 2f
        secondaryBgDrawable.updateStyle(
            nextStyle = SurfaceStyle.fromName(config.islandSurfaceStyle),
            cornerRadiusPx = pillSize / 2f,
            glassOpacity = config.islandGlassOpacity,
            retroDepthDp = config.islandRetroDepthDp,
            isExpanded = false,
            accentGlowColor = Color.TRANSPARENT,
            accentGlowWidthPx = 0f
        )
        secondaryPillContainer.invalidateOutline()

        if (prevSide != config.splitPillSide) {
            rebuildRootChildOrder()
        } else {
            (secondaryPillContainer.layoutParams as? LayoutParams)?.let { lp ->
                lp.width = pillSize
                lp.height = pillSize
                secondaryPillContainer.layoutParams = lp
            }
        }

        applySafeZonePadding()

        if (prevOutputBtn != config.mediaOutputButtonEnabled) {
            audioOutputBtn.visibility = if (config.mediaOutputButtonEnabled) VISIBLE else INVISIBLE
        }
        if (prevBlur != config.mediaBlurBackgroundEnabled || prevBlurRadius != config.mediaBlurRadius) {
            updateMediaBlurBackground()
        }
        if (prevRightTap != config.mediaRightTapPlayPauseEnabled) {
            miniMediaTouchArea.isClickable = config.mediaRightTapPlayPauseEnabled
            miniMediaTouchArea.isFocusable = config.mediaRightTapPlayPauseEnabled
        }

        if (!config.notificationModuleEnabled && mode == DisplayMode.NOTIFICATION) {
            dismissActiveNotificationPanel()
            return
        }

        if (mode == DisplayMode.NOTIFICATION && prevQuickReply != config.notificationQuickReplyEnabled) {
            notificationPayload?.let { bindNotificationViews(it) }
            transitionTo(DisplayMode.NOTIFICATION)
            return
        }

        if (prevSplit != config.splitIslandEnabled ||
            prevOngoing != config.ongoingActivitiesEnabled ||
            prevMedia != config.mediaModuleEnabled ||
            prevSide != config.splitPillSide ||
            prevDndPill != config.showDndStatusPill ||
            prevModePill != config.showSystemModePill ||
            prevChargingPill != config.showChargingOngoingPill
        ) {
            reconcileQueueAndDisplay(forceTransition = true)
            return
        }

        if (mode == DisplayMode.IDLE || mode == DisplayMode.MEDIA_COLLAPSED || mode == DisplayMode.ACTIVITY_COLLAPSED) {
            widthSpring.cancel()
            heightSpring.cancel()
            val (w, h) = targetSizeFor(mode)
            currentMainWidthPx = w
            currentHeightPx = h
            widthSpringHolder.value = w.toFloat()
            heightSpringHolder.value = h.toFloat()
            updateMainContainerLayoutParams()
            if (notifySizeChanged) {
                dispatchLayoutSize()
            }
        }
    }

    private fun refreshLocalizedTexts() {
        replyBtn.text = localizedContext.getString(R.string.island_reply)
        markReadBtn.text = localizedContext.getString(R.string.island_mark_read)
        sendReplyBtn.text = localizedContext.getString(R.string.island_send)
        replyEditText.hint = localizedContext.getString(R.string.island_reply_hint)
        if (mediaState.hasActiveSession) {
            bindMediaViews(mediaState)
        }
        (primaryItem as? QueueItem.Activity)?.let { bindActivityViews(it.activity) }
        activeToast?.let { bindSystemToastViews(it) }
    }

    fun forceIdleAndClose() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        mainHandler.removeCallbacks(toastDismissRunnable)
        mainHandler.removeCallbacks(chronometerRunnable)
        mainHandler.removeCallbacks(borderFlashResetRunnable)
        widthSpring.cancel()
        heightSpring.cancel()
        bounceScaleXSpring.cancel()
        bounceScaleYSpring.cancel()
        mainCapsuleContainer.scaleX = 1f
        mainCapsuleContainer.scaleY = 1f
        mainCapsuleContainer.translationX = 0f
        mainCapsuleContainer.alpha = 1f
        borderFlashActive = false
        updateCapsuleBorderGlow()
        cancelReplyKeyboardRetry()
        pendingNotificationWhileReplying = null
        exitReplyMode(retransition = false)
        notificationPayload = null
        activeToast = null
        activeToastId = -1L
        unlockAnimState = UnlockAnimState.NONE
        unlockAnimView.setState(UnlockAnimState.NONE)
        compactUnlockAnimView.setState(UnlockAnimState.NONE)
        assistantWaveState = AssistantWaveState.NONE
        assistantWaveView.setState(AssistantWaveState.NONE)
        swappedSecondaryKey = null
        secondaryPillContainer.visibility = GONE
        mode = DisplayMode.IDLE
        hideAllInnerLayouts()
        onOverlayCoveringCutoutChanged(false)
        val (w, h) = targetSizeFor(DisplayMode.IDLE)
        currentMainWidthPx = w
        currentHeightPx = h
        widthSpringHolder.value = w.toFloat()
        heightSpringHolder.value = h.toFloat()
        updateMainContainerLayoutParams()
        dispatchLayoutSize()
    }

    fun updateMediaState(state: MediaState) {
        mediaState = state
        bindMediaViews(state)
        reconcileQueueAndDisplay()
    }

    fun updateOngoingActivities(activities: List<IslandActivity>) {
        ongoingActivities = activities
        reconcileQueueAndDisplay()
    }

    fun updateBatteryState(state: BatteryState) {
        val changed = batteryState.isCharging != state.isCharging || batteryState.levelPct != state.levelPct
        batteryState = state
        if (changed && currentConfig.showChargingOngoingPill) {
            reconcileQueueAndDisplay()
        }
    }

    fun updateDndState(state: DndState) {
        if (dndState != state) {
            dndState = state
            if (currentConfig.showDndStatusPill) {
                reconcileQueueAndDisplay()
            }
        }
    }

    fun updateSystemModeState(state: SystemModeState) {
        if (systemModeState != state) {
            systemModeState = state
            if (currentConfig.showSystemModePill) {
                reconcileQueueAndDisplay()
            }
        }
    }

    fun updateSystemRecordingFallback(active: Boolean) {
        if (systemRecordingFallback != active) {
            systemRecordingFallback = active
            reconcileQueueAndDisplay()
        }
    }

    fun updateUnlockAnimState(state: UnlockAnimState) {
        if (unlockAnimState == state) return
        if (!currentConfig.unlockAnimEnabled && state != UnlockAnimState.NONE) return
        // Do not interrupt active call, reply input, or notification popup
        val hasActiveCall = ongoingActivities.any { it.type == ActivityType.CALL }
        if (state != UnlockAnimState.NONE && (isReplying || hasActiveCall || mode == DisplayMode.NOTIFICATION)) {
            Log.d(
                "CoronaBiometric",
                "updateUnlockAnimState($state) blocked by isReplying=$isReplying hasCall=$hasActiveCall mode=$mode"
            )
            return
        }

        unlockAnimState = state
        when (state) {
            UnlockAnimState.SCANNING -> {
                val label = localizedContext.getString(R.string.unlock_scanning)
                unlockAnimLabelView.text = label
                unlockAnimLabelView.setTextColor(Color.parseColor("#B8E6FF"))
                compactUnlockLabelView.text = label
                compactUnlockLabelView.setTextColor(Color.parseColor("#B8E6FF"))
                transitionTo(DisplayMode.UNLOCK_ANIM)
                unlockAnimView.visibility = VISIBLE
                compactUnlockAnimView.visibility = VISIBLE
                unlockAnimView.setState(state)
                compactUnlockAnimView.setState(state)
            }
            UnlockAnimState.UNLOCKED -> {
                val label = localizedContext.getString(R.string.unlock_unlocked)
                unlockAnimLabelView.text = label
                unlockAnimLabelView.setTextColor(Color.parseColor("#34C759"))
                compactUnlockLabelView.text = label
                compactUnlockLabelView.setTextColor(Color.parseColor("#34C759"))
                transitionTo(DisplayMode.UNLOCK_ANIM)
                unlockAnimView.visibility = VISIBLE
                compactUnlockAnimView.visibility = VISIBLE
                unlockAnimView.setState(state)
                compactUnlockAnimView.setState(state)
            }
            UnlockAnimState.NONE -> {
                unlockAnimView.setState(state)
                compactUnlockAnimView.setState(state)
                if (mode == DisplayMode.UNLOCK_ANIM) {
                    reconcileQueueAndDisplay(forceTransition = true)
                }
            }
        }
    }

    fun updateAssistantWaveState(state: AssistantWaveState) {
        if (assistantWaveState == state) return
        if (!currentConfig.assistantWaveformEnabled && state != AssistantWaveState.NONE) return
        if (isReplying && state != AssistantWaveState.NONE) return

        assistantWaveState = state
        assistantWaveView.setState(state)
        when (state) {
            AssistantWaveState.LISTENING -> {
                assistantLabelView.text = localizedContext.getString(R.string.assistant_listening)
                transitionTo(DisplayMode.ASSISTANT_WAVE)
            }
            AssistantWaveState.SPEAKING -> {
                assistantLabelView.text = localizedContext.getString(R.string.assistant_speaking)
                transitionTo(DisplayMode.ASSISTANT_WAVE)
            }
            AssistantWaveState.NONE -> {
                if (mode == DisplayMode.ASSISTANT_WAVE) {
                    reconcileQueueAndDisplay(forceTransition = true)
                }
            }
        }
    }

    fun updateSystemToast(toast: SystemEventToast?) {
        if (toast == null) {
            activeToast = null
            activeToastId = -1L
            mainHandler.removeCallbacks(toastDismissRunnable)
            if (mode == DisplayMode.SYSTEM_TOAST || systemToastLayout.visibility == VISIBLE) {
                reconcileQueueAndDisplay(forceTransition = true)
            }
            return
        }
        if (toast.id == activeToastId) return
        if (mode == DisplayMode.NOTIFICATION ||
            mode == DisplayMode.UNLOCK_ANIM ||
            mode == DisplayMode.ASSISTANT_WAVE
        ) return

        activeToast = toast
        activeToastId = toast.id
        mainHandler.removeCallbacks(toastDismissRunnable)
        bindSystemToastViews(toast)
        transitionTo(DisplayMode.SYSTEM_TOAST)
        mainHandler.postDelayed(toastDismissRunnable, toast.durationMs.coerceIn(1200L, 4000L))
    }

    private fun exitSystemToastIfActive(targetId: Long) {
        mainHandler.removeCallbacks(toastDismissRunnable)
        if (activeToastId == targetId || mode == DisplayMode.SYSTEM_TOAST) {
            activeToast = null
            activeToastId = -1L
            reconcileQueueAndDisplay(forceTransition = true)
        }
    }

    fun updateNotification(payload: NotificationPayload?) {
        if (!currentConfig.notificationModuleEnabled && payload != null) return

        if (payload != null) {
            val sig = notifSignature(payload)
            if (sig in ignoredNotifSignatures) return
        }

        // Protect active reply input from being interrupted by incoming notifications
        if (isReplying && payload != null && payload.key != notificationPayload?.key) {
            pendingNotificationWhileReplying = payload
            return
        }

        mainHandler.removeCallbacks(autoDismissRunnable)
        if (payload == null) {
            pendingNotificationWhileReplying = null
            notificationPayload = null
            exitReplyMode(retransition = false)
            reconcileQueueAndDisplay(forceTransition = true)
            return
        }

        mainHandler.removeCallbacks(toastDismissRunnable)
        activeToast = null
        activeToastId = -1L

        val isNewNotification = notificationPayload?.key != payload.key
        notificationPayload = payload
        if (isNewNotification) {
            exitReplyMode(retransition = false)
        }
        mainCapsuleContainer.translationX = 0f
        mainCapsuleContainer.alpha = 1f
        bindNotificationViews(payload)
        transitionTo(DisplayMode.NOTIFICATION)
        mainHandler.postDelayed(autoDismissRunnable, notificationDurationMs())
    }

    private fun notifSignature(payload: NotificationPayload): String =
        "${payload.key}|${payload.postTime}"

    private fun markNotificationIgnoredLocally(payload: NotificationPayload) {
        if (ignoredNotifSignatures.size > 64) {
            val first = ignoredNotifSignatures.iterator().next()
            ignoredNotifSignatures.remove(first)
        }
        ignoredNotifSignatures.add(notifSignature(payload))
    }

    private fun reconcileQueueAndDisplay(forceTransition: Boolean = false) {
        val list = mutableListOf<QueueItem>()
        if (currentConfig.ongoingActivitiesEnabled) {
            ongoingActivities.forEach { list.add(QueueItem.Activity(it)) }
            val hasRecordingNotif = ongoingActivities.any { it.type == ActivityType.RECORDING }
            if (systemRecordingFallback && !hasRecordingNotif && assistantWaveState == AssistantWaveState.NONE) {
                list.add(
                    QueueItem.Activity(
                        IslandActivity(
                            key = FALLBACK_RECORDING_KEY,
                            packageName = "",
                            type = ActivityType.RECORDING,
                            title = "",
                            titleResId = R.string.activity_recording,
                            badgeResId = R.string.activity_recording_short
                        )
                    )
                )
            }
        }
        if (currentConfig.mediaModuleEnabled && mediaState.hasActiveSession) {
            list.add(QueueItem.Media(mediaState))
        }
        // System status pills: System Mode / DND (merged if both active) and ongoing Charging
        val modeActive = currentConfig.showSystemModePill && systemModeState.isActive
        val dndActive = currentConfig.showDndStatusPill && dndState.isActive
        if (modeActive || dndActive) {
            val title = if (modeActive && systemModeState.title.isNotBlank()) {
                systemModeState.title
            } else {
                localizedContext.getString(R.string.status_dnd_label)
            }
            val badge = if (modeActive && dndActive) {
                systemModeState.title.ifBlank { localizedContext.getString(R.string.status_dnd_short) }.take(6)
            } else if (modeActive) {
                systemModeState.title.ifBlank { localizedContext.getString(R.string.status_mode_short) }.take(6)
            } else {
                localizedContext.getString(R.string.status_dnd_short)
            }
            list.add(
                QueueItem.Activity(
                    IslandActivity(
                        key = if (modeActive) MODE_KEY else DND_KEY,
                        packageName = "com.samsung.android.app.routines",
                        type = ActivityType.MEDIA,
                        title = title,
                        subtitle = if (modeActive && dndActive) localizedContext.getString(R.string.status_dnd_label) else "",
                        badgeText = badge,
                        accentColor = if (modeActive) Color.parseColor("#BF5AF2") else Color.parseColor("#5E5CE6"),
                        updatedAt = 0L
                    )
                )
            )
        }
        if (currentConfig.showChargingOngoingPill && batteryState.isCharging) {
            list.add(
                QueueItem.Activity(
                    IslandActivity(
                        key = CHARGING_KEY,
                        packageName = "android",
                        type = ActivityType.MEDIA,
                        title = localizedContext.getString(R.string.status_charging_label),
                        subtitle = "${batteryState.levelPct}%",
                        badgeText = "${batteryState.levelPct}%",
                        accentColor = Color.parseColor("#30D158"),
                        updatedAt = 0L
                    )
                )
            )
        }
        list.sortWith(
            compareByDescending<QueueItem> { item ->
                when {
                    item is QueueItem.Activity && (item.key == MODE_KEY || item.key == DND_KEY) -> 15
                    item is QueueItem.Activity && item.key == CHARGING_KEY -> 10
                    else -> item.priority
                }
            }.thenByDescending { it.updatedAt }
        )
        allCandidateItems = list

        val swapKey = swappedSecondaryKey
        if (swapKey != null && list.size >= 2) {
            val swapIdx = list.indexOfFirst { it.key == swapKey }
            if (swapIdx > 0) {
                val chosen = list.removeAt(swapIdx)
                list.add(0, chosen)
            } else if (swapIdx < 0) {
                swappedSecondaryKey = null
            }
        } else if (list.size < 2) {
            swappedSecondaryKey = null
        }

        primaryItem = list.getOrNull(0)
        secondaryItem = if (currentConfig.splitIslandEnabled) list.getOrNull(1) else null

        bindSecondaryPill(secondaryItem)
        (primaryItem as? QueueItem.Activity)?.let { bindActivityViews(it.activity) }

        if ((mode == DisplayMode.NOTIFICATION && notificationPayload != null) ||
            (mode == DisplayMode.SYSTEM_TOAST && activeToast != null) ||
            (mode == DisplayMode.UNLOCK_ANIM && unlockAnimState != UnlockAnimState.NONE) ||
            (mode == DisplayMode.ASSISTANT_WAVE && assistantWaveState != AssistantWaveState.NONE)
        ) return

        val nextMode = when (primaryItem) {
            null -> DisplayMode.IDLE
            is QueueItem.Media -> {
                if (mode == DisplayMode.MEDIA_EXPANDED) DisplayMode.MEDIA_EXPANDED
                else DisplayMode.MEDIA_COLLAPSED
            }
            is QueueItem.Activity -> {
                if (mode == DisplayMode.ACTIVITY_EXPANDED) DisplayMode.ACTIVITY_EXPANDED
                else DisplayMode.ACTIVITY_COLLAPSED
            }
        }

        if (forceTransition || nextMode != mode || nextMode == DisplayMode.ACTIVITY_COLLAPSED || nextMode == DisplayMode.ACTIVITY_EXPANDED) {
            transitionTo(nextMode)
        } else {
            updateSecondaryPillVisibility(nextMode)
            dispatchLayoutSize()
        }
    }

    private fun handleSecondaryPillClick() {
        val secondary = secondaryItem ?: return
        CoronaHaptics.tick(context, secondaryPillContainer, enabled = true)
        swappedSecondaryKey = secondary.key
        reconcileQueueAndDisplay(forceTransition = true)
        if (currentConfig.secondaryPillTapBehavior == "EXPAND") {
            when (primaryItem) {
                is QueueItem.Media -> transitionTo(DisplayMode.MEDIA_EXPANDED)
                is QueueItem.Activity -> transitionTo(DisplayMode.ACTIVITY_EXPANDED)
                null -> Unit
            }
        }
    }

    private fun cycleCollapsedCandidate(direction: Int) {
        if (allCandidateItems.size < 2) return
        val currentKey = primaryItem?.key ?: return
        val idx = allCandidateItems.indexOfFirst { it.key == currentKey }.coerceAtLeast(0)
        val nextIdx = (idx + direction + allCandidateItems.size) % allCandidateItems.size
        swappedSecondaryKey = allCandidateItems[nextIdx].key
        CoronaHaptics.tick(context, mainCapsuleContainer, enabled = true)
        reconcileQueueAndDisplay(forceTransition = true)
    }

    private fun handleTopSafeZoneClick() {
        when (mode) {
            DisplayMode.MEDIA_EXPANDED, DisplayMode.ACTIVITY_EXPANDED ->
                collapseExpandedPanel()
            DisplayMode.NOTIFICATION -> dismissActiveNotificationPanel()
            DisplayMode.SYSTEM_TOAST -> {
                val id = activeToastId
                CoronaEventBus.clearSystemToast(id)
                exitSystemToastIfActive(id)
            }
            else -> Unit
        }
    }

    private fun collapseExpandedPanel() {
        val fallback = when (primaryItem) {
            is QueueItem.Media -> DisplayMode.MEDIA_COLLAPSED
            is QueueItem.Activity -> DisplayMode.ACTIVITY_COLLAPSED
            null -> DisplayMode.IDLE
        }
        transitionTo(fallback)
    }

    private fun dismissActiveNotificationPanel(dismissFromSystemIfAllowed: Boolean = false) {
        mainHandler.removeCallbacks(autoDismissRunnable)
        exitReplyMode(retransition = false)
        val payload = notificationPayload
        val key = payload?.key
        if (payload != null) {
            markNotificationIgnoredLocally(payload)
            if (dismissFromSystemIfAllowed && currentConfig.notifSwipeDismissFromSystem) {
                if (payload.isClearable) {
                    CoronaEventBus.notificationActionDelegate?.dismissSystemNotification(payload.key)
                } else {
                    Log.d("CoronaNotifSkip", "swipe_dismiss_non_clearable key=${payload.key} pkg=${payload.packageName}")
                }
            }
        }
        notificationPayload = null
        mainCapsuleContainer.translationX = 0f
        mainCapsuleContainer.alpha = 1f
        CoronaEventBus.dismissNotification(key)
        val pending = pendingNotificationWhileReplying
        pendingNotificationWhileReplying = null
        if (pending != null) {
            updateNotification(pending)
        } else {
            reconcileQueueAndDisplay(forceTransition = true)
        }
    }

    private fun isPointInsideView(view: View, rawX: Float, rawY: Float): Boolean {
        if (view.visibility != VISIBLE || view.width <= 0 || view.height <= 0) return false
        view.getLocationOnScreen(tempScreenLoc)
        tempRect.set(
            tempScreenLoc[0],
            tempScreenLoc[1],
            tempScreenLoc[0] + view.width,
            tempScreenLoc[1] + view.height
        )
        return tempRect.contains(rawX.toInt(), rawY.toInt())
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            when (mode) {
                DisplayMode.MEDIA_EXPANDED, DisplayMode.ACTIVITY_EXPANDED -> {
                    collapseExpandedPanel()
                    return true
                }
                DisplayMode.NOTIFICATION -> {
                    if (currentConfig.notifTapAnywhereToClose) {
                        dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                        return true
                    }
                    return false
                }
                DisplayMode.SYSTEM_TOAST -> {
                    val id = activeToastId
                    CoronaEventBus.clearSystemToast(id)
                    exitSystemToastIfActive(id)
                    return true
                }
                else -> return false
            }
        }
        return super.onTouchEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val isCollapsedState = mode == DisplayMode.IDLE ||
            mode == DisplayMode.MEDIA_COLLAPSED ||
            mode == DisplayMode.ACTIVITY_COLLAPSED

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.rawX
                touchDownY = event.rawY
                swipeTriggered = false
                horizontalDraggingNotif = false
                touchDownInNotifActions = mode == DisplayMode.NOTIFICATION &&
                    isPointInsideView(notifActionsScroll, event.rawX, event.rawY)
                onPointerActiveChanged(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isSeeking && !swipeTriggered) {
                    val deltaX = event.rawX - touchDownX
                    val deltaY = event.rawY - touchDownY
                    if (isCollapsedState) {
                        val pullThreshold = maxOf(touchSlop * 1.4f, dpToPx(20f).toFloat())
                        if (deltaY > pullThreshold && deltaY >= abs(deltaX) * 0.85f) {
                            swipeTriggered = true
                            mainCapsuleContainer.cancelLongPress()
                            CoronaHaptics.tick(context, mainCapsuleContainer, enabled = true)
                            if (currentConfig.verboseDiagnosticLogs) {
                                Log.d("CoronaGesture", "pull_down_shade mode=$mode dy=$deltaY dx=$deltaX thr=$pullThreshold")
                            }
                            onOpenNotificationShade()
                            return true
                        }
                        if (allCandidateItems.size >= 2 &&
                            abs(deltaX) > dpToPx(36f) &&
                            abs(deltaX) > abs(deltaY) * 1.4f
                        ) {
                            swipeTriggered = true
                            mainCapsuleContainer.cancelLongPress()
                            cycleCollapsedCandidate(if (deltaX < 0f) 1 else -1)
                            return true
                        }
                    } else if (mode == DisplayMode.NOTIFICATION && !isReplying && !touchDownInNotifActions) {
                        if (currentConfig.notifSwipeHorizontalDismiss &&
                            (horizontalDraggingNotif || (abs(deltaX) > touchSlop && abs(deltaX) > abs(deltaY) * 1.3f))
                        ) {
                            horizontalDraggingNotif = true
                            mainCapsuleContainer.cancelLongPress()
                            mainCapsuleContainer.translationX = deltaX
                            val fadeDist = dpToPx(160f).toFloat().coerceAtLeast(1f)
                            mainCapsuleContainer.alpha = (1f - abs(deltaX) / fadeDist).coerceIn(0.25f, 1f)
                            return true
                        }
                        if (currentConfig.notifSwipeUpCollapse &&
                            deltaY < -dpToPx(24f) && abs(deltaY) > abs(deltaX) * 1.3f
                        ) {
                            swipeTriggered = true
                            dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                            return true
                        }
                    } else if (mode != DisplayMode.NOTIFICATION &&
                        deltaY < -dpToPx(24f) && abs(deltaY) > abs(deltaX) * 1.2f
                    ) {
                        swipeTriggered = true
                        when (mode) {
                            DisplayMode.SYSTEM_TOAST -> {
                                val id = activeToastId
                                CoronaEventBus.clearSystemToast(id)
                                exitSystemToastIfActive(id)
                            }
                            else -> collapseExpandedPanel()
                        }
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                onPointerActiveChanged(false)
                if (horizontalDraggingNotif) {
                    val deltaX = event.rawX - touchDownX
                    horizontalDraggingNotif = false
                    val threshold = dpToPx(64f).toFloat()
                    if (event.actionMasked == MotionEvent.ACTION_UP && abs(deltaX) >= threshold) {
                        val animScale = Settings.Global.getFloat(
                            context.contentResolver,
                            Settings.Global.ANIMATOR_DURATION_SCALE,
                            1f
                        )
                        if (animScale > 0f) {
                            val dir = if (deltaX >= 0f) 1f else -1f
                            mainCapsuleContainer.animate()
                                .translationX(dir * resources.displayMetrics.widthPixels * 0.6f)
                                .alpha(0f)
                                .setDuration(140L)
                                .withEndAction {
                                    dismissActiveNotificationPanel(dismissFromSystemIfAllowed = true)
                                }
                                .start()
                        } else {
                            dismissActiveNotificationPanel(dismissFromSystemIfAllowed = true)
                        }
                    } else {
                        mainCapsuleContainer.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(160L)
                            .start()
                    }
                    return true
                }
                if (swipeTriggered) {
                    swipeTriggered = false
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isReplying && event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            exitReplyMode()
            mainHandler.removeCallbacks(autoDismissRunnable)
            mainHandler.postDelayed(autoDismissRunnable, notificationDurationMs())
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleRootClick() {
        when (mode) {
            DisplayMode.IDLE -> {
                if (currentConfig.idleTapBounceEnabled) {
                    triggerIdleTapBounce()
                }
            }
            DisplayMode.MEDIA_COLLAPSED -> transitionTo(DisplayMode.MEDIA_EXPANDED)
            DisplayMode.MEDIA_EXPANDED -> openActiveMediaApp()
            DisplayMode.ACTIVITY_COLLAPSED -> transitionTo(DisplayMode.ACTIVITY_EXPANDED)
            DisplayMode.ACTIVITY_EXPANDED -> {
                val intent = (primaryItem as? QueueItem.Activity)?.activity?.contentIntent
                if (intent != null) {
                    sendPendingIntent(intent)
                }
                collapseExpandedPanel()
            }
            DisplayMode.SYSTEM_TOAST -> {
                val id = activeToastId
                CoronaEventBus.clearSystemToast(id)
                exitSystemToastIfActive(id)
            }
            DisplayMode.UNLOCK_ANIM -> {
                unlockAnimState = UnlockAnimState.NONE
                unlockAnimView.setState(UnlockAnimState.NONE)
                compactUnlockAnimView.setState(UnlockAnimState.NONE)
                CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
                reconcileQueueAndDisplay(forceTransition = true)
            }
            DisplayMode.ASSISTANT_WAVE -> {
                onDismissAssistantWave()
            }
            DisplayMode.NOTIFICATION -> {
                if (isReplying) return
                val contentIntent = notificationPayload?.contentIntent
                if (currentConfig.notifTapAnywhereToClose &&
                    currentConfig.notifTapCloseScope == "CARD_AND_OUTSIDE"
                ) {
                    dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                } else if (contentIntent != null) {
                    sendPendingIntent(contentIntent)
                    dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                }
            }
        }
    }

    private fun handleRootLongClick(): Boolean {
        if (swipeTriggered) return false
        return when (currentConfig.islandLongPressAction) {
            "NONE" -> false
            "PRIMARY_ACTION" -> performLongPressPrimaryAction()
            "VOICE_ASSISTANT" -> {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onLaunchVoiceAssistant()
                true
            }
            else -> performLongPressOpenApp()
        }
    }

    private fun performLongPressOpenApp(): Boolean {
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        when (mode) {
            DisplayMode.MEDIA_COLLAPSED, DisplayMode.MEDIA_EXPANDED -> openActiveMediaApp()
            DisplayMode.ACTIVITY_COLLAPSED, DisplayMode.ACTIVITY_EXPANDED -> {
                val act = (primaryItem as? QueueItem.Activity)?.activity ?: return false
                val intent = act.contentIntent
                if (intent != null) {
                    sendPendingIntent(intent)
                } else if (act.packageName.isNotBlank()) {
                    context.packageManager.getLaunchIntentForPackage(act.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }?.let { runCatching { context.startActivity(it) } }
                }
                collapseExpandedPanel()
            }
            DisplayMode.NOTIFICATION -> {
                val payload = notificationPayload ?: return false
                val intent = payload.contentIntent
                if (intent != null) {
                    sendPendingIntent(intent)
                } else if (payload.packageName.isNotBlank()) {
                    context.packageManager.getLaunchIntentForPackage(payload.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }?.let { runCatching { context.startActivity(it) } }
                }
                dismissActiveNotificationPanel()
            }
            DisplayMode.IDLE -> {
                val settingsIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(settingsIntent) }
            }
            DisplayMode.SYSTEM_TOAST, DisplayMode.UNLOCK_ANIM, DisplayMode.ASSISTANT_WAVE -> return false
        }
        return true
    }

    private fun performLongPressPrimaryAction(): Boolean {
        when (mode) {
            DisplayMode.MEDIA_COLLAPSED, DisplayMode.MEDIA_EXPANDED -> {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                CoronaEventBus.mediaControlDelegate?.togglePlayPause()
                return true
            }
            DisplayMode.ACTIVITY_COLLAPSED, DisplayMode.ACTIVITY_EXPANDED -> {
                val act = (primaryItem as? QueueItem.Activity)?.activity ?: return false
                val firstAction = act.actions.firstOrNull { it.remoteInput == null } ?: return false
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                sendPendingIntent(firstAction.actionIntent)
                return true
            }
            DisplayMode.NOTIFICATION -> {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                dismissActiveNotificationPanel()
                return true
            }
            else -> return false
        }
    }

    private fun openActiveMediaApp() {
        val sessionPending = mediaState.sessionActivity
        if (sessionPending != null) {
            sendPendingIntent(sessionPending)
            collapseExpandedPanel()
            return
        }
        val pkg = mediaState.packageName
        if (pkg.isNotBlank()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null) {
                runCatching { context.startActivity(launchIntent) }
            }
        }
        collapseExpandedPanel()
    }

    private fun sendPendingIntent(pendingIntent: PendingIntent) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 36) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                    )
                pendingIntent.send(context, 0, null, null, null, null, options.toBundle())
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                pendingIntent.send(context, 0, null, null, null, null, options.toBundle())
            } else {
                pendingIntent.send()
            }
        }
    }

    private fun notificationDurationMs(): Long =
        currentConfig.notificationDurationSec.coerceIn(2, 15) * 1000L

    private fun bindSystemToastViews(toast: SystemEventToast) {
        val titleStr = if (toast.titleRes != 0) {
            localizedContext.getString(toast.titleRes)
        } else {
            toast.titleText
        }
        val sub = if (toast.subtitleRes != 0) {
            localizedContext.getString(toast.subtitleRes)
        } else {
            toast.subtitleText
        }
        toastIconView.setImageResource(toast.iconRes)
        toastIconView.setColorFilter(toast.accentColor)
        toastTitleView.text = titleStr
        if (sub.isBlank()) {
            toastSubtitleView.visibility = GONE
        } else {
            toastSubtitleView.visibility = VISIBLE
            toastSubtitleView.text = sub
        }

        // Compact 3-column pill views
        compactToastIconView.setImageResource(toast.iconRes)
        compactToastIconView.setColorFilter(toast.accentColor)
        compactToastBadgeView.text = if (sub.isNotBlank()) sub.take(8) else titleStr.take(6)
        compactToastBadgeView.setTextColor(toast.accentColor)
    }

    private fun bindSecondaryPill(item: QueueItem?) {
        when (item) {
            is QueueItem.Media -> {
                if (item.state.albumArt != null) {
                    secondaryIconView.clearColorFilter()
                    secondaryIconView.setImageBitmap(item.state.albumArt)
                } else {
                    secondaryIconView.setColorFilter(Color.WHITE)
                    secondaryIconView.setImageResource(R.drawable.ic_corona_play)
                }
            }
            is QueueItem.Activity -> {
                val resIcon = when (item.key) {
                    DND_KEY -> R.drawable.ic_corona_dnd
                    MODE_KEY -> R.drawable.ic_corona_mode
                    CHARGING_KEY -> R.drawable.ic_corona_charge
                    else -> android.R.drawable.ic_dialog_info
                }
                if (item.activity.icon != null) {
                    secondaryIconView.setColorFilter(item.activity.accentColor)
                    secondaryIconView.setImageBitmap(item.activity.icon)
                } else {
                    secondaryIconView.setColorFilter(item.activity.accentColor)
                    secondaryIconView.setImageResource(resIcon)
                }
            }
            null -> Unit
        }
    }

    private fun bindActivityViews(act: IslandActivity) {
        val isRecording = act.type == ActivityType.RECORDING
        activityRecordingDotView.visibility = if (isRecording) VISIBLE else GONE
        activityMiniIconView.visibility = if (isRecording) GONE else VISIBLE
        activityExpandedRecDotView.visibility = if (isRecording) VISIBLE else GONE

        if (act.icon != null) {
            activityMiniIconView.setColorFilter(act.accentColor)
            activityMiniIconView.setImageBitmap(act.icon)
            activityExpandedIconView.setColorFilter(act.accentColor)
            activityExpandedIconView.setImageBitmap(act.icon)
        } else {
            val resIcon = when (act.key) {
                DND_KEY -> R.drawable.ic_corona_dnd
                MODE_KEY -> R.drawable.ic_corona_mode
                CHARGING_KEY -> R.drawable.ic_corona_charge
                else -> android.R.drawable.ic_dialog_info
            }
            activityMiniIconView.setColorFilter(act.accentColor)
            activityMiniIconView.setImageResource(resIcon)
            activityExpandedIconView.setColorFilter(act.accentColor)
            activityExpandedIconView.setImageResource(resIcon)
        }

        val badge = when {
            act.isPaused && act.displayTimeText.isNotBlank() -> act.displayTimeText
            !act.isPaused && act.chronometerTargetEpochMs > 0L ->
                ActivityParser.formatChronometer(act.chronometerTargetEpochMs, act.isCountDown)
            act.badgeResId != 0 -> localizedContext.getString(act.badgeResId)
            else -> act.badgeText
        }
        activityBadgeView.text = badge
        activityBadgeView.setTextColor(act.accentColor)
        activityExpandedBadgeView.text = badge
        activityExpandedBadgeView.setTextColor(act.accentColor)

        val resolvedTitle = if (act.titleResId != 0) {
            localizedContext.getString(act.titleResId)
        } else {
            act.title.ifBlank { localizedContext.getString(ActivityType.defaultTitleRes(act.type)) }
        }
        activityExpandedTitleView.text = resolvedTitle
        if (act.subtitle.isBlank() || act.subtitle == resolvedTitle) {
            activityExpandedSubtitleView.visibility = GONE
        } else {
            activityExpandedSubtitleView.visibility = VISIBLE
            activityExpandedSubtitleView.text = act.subtitle
        }

        if (act.progressMax > 0 || act.indeterminate) {
            activityProgressBar.visibility = VISIBLE
            activityProgressBar.isIndeterminate = act.indeterminate
            if (!act.indeterminate) {
                activityProgressBar.max = act.progressMax
                activityProgressBar.progress = act.progress.coerceIn(0, act.progressMax)
            }
            activityProgressBar.progressTintList = ColorStateList.valueOf(act.accentColor)
        } else {
            activityProgressBar.visibility = GONE
        }

        populateActionChips(
            container = activityActionsContainer,
            scroll = activityActionsScroll,
            actions = act.actions,
            isNotification = false
        )
    }

    private fun bindMediaViews(state: MediaState) {
        if (state.albumArt != null) {
            miniArtView.setImageBitmap(state.albumArt)
            mediaArtView.setImageBitmap(state.albumArt)
            if (state.albumArt !== sampledArtRef) {
                sampledArtRef = state.albumArt
                extractDynamicAccentColorAsync(state.albumArt)
            }
        } else {
            sampledArtRef = null
            dynamicAccentColor = Color.parseColor("#0A84FF")
            recomputeEffectiveAccentColor()
            miniArtView.setImageResource(R.drawable.ic_corona_play)
            mediaArtView.setImageResource(R.drawable.ic_corona_play)
        }
        miniMediaStatusView.setStatus(state.isPlaying, state.isBuffering, effectiveAccentColor)
        mediaSeekBar.setAccentColor(effectiveAccentColor)
        mediaSeekBar.setStyle(currentConfig.mediaProgressStyle)
        mediaSeekBar.setPlaying(state.isPlaying)
        mediaTitleView.text = state.title.ifEmpty { localizedContext.getString(R.string.island_unknown_track) }
        mediaArtistView.text = state.artist.ifEmpty { state.packageName }

        switchSessionBtn.visibility = if (state.sessionCount > 1) VISIBLE else INVISIBLE
        audioOutputBtn.visibility = if (currentConfig.mediaOutputButtonEnabled) VISIBLE else INVISIBLE
        playPauseBtn.setImageResource(
            if (state.isPlaying) R.drawable.ic_corona_pause else R.drawable.ic_corona_play
        )

        val maxDur = state.durationMs.coerceAtLeast(1L).toInt()
        if (!isSeeking) {
            mediaSeekBar.setMax(maxDur)
            mediaSeekBar.setProgress(state.positionMs.coerceIn(0L, maxDur.toLong()).toInt())
            mediaElapsedView.text = formatMs(state.positionMs)
            mediaDurationView.text = formatMs(state.durationMs)
        }
        updateMediaBlurBackground()
    }

    private fun extractDynamicAccentColorAsync(bitmap: Bitmap) {
        Thread {
            val color = sampleDominantAccentColor(bitmap)
            mainHandler.post {
                if (sampledArtRef === bitmap) {
                    dynamicAccentColor = color
                    recomputeEffectiveAccentColor()
                }
            }
        }.start()
    }

    private fun sampleDominantAccentColor(bitmap: Bitmap): Int {
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(bitmap, 12, 12, true)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            for (y in 2 until 10) {
                for (x in 2 until 10) {
                    val px = scaled.getPixel(x, y)
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    val sat = if (maxC > 0) (maxC - minC).toFloat() / maxC else 0f
                    val weight = if (sat > 0.25f) 3L else 1L
                    rSum += r * weight
                    gSum += g * weight
                    bSum += b * weight
                    count += weight
                }
            }
            if (scaled !== bitmap) scaled.recycle()
            if (count == 0L) return@runCatching Color.parseColor("#0A84FF")
            val avg = Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
            val hsv = FloatArray(3)
            Color.colorToHSV(avg, hsv)
            hsv[1] = hsv[1].coerceAtLeast(0.42f).coerceAtMost(0.95f)
            hsv[2] = hsv[2].coerceAtLeast(0.78f).coerceAtMost(1.0f)
            Color.HSVToColor(hsv)
        }.getOrDefault(Color.parseColor("#0A84FF"))
    }

    private fun recomputeEffectiveAccentColor() {
        effectiveAccentColor = if (currentConfig.accentColorMode == "CUSTOM") {
            currentConfig.customAccentColor
        } else {
            dynamicAccentColor
        }
        mediaSeekBar.setAccentColor(effectiveAccentColor)
        miniMediaStatusView.setStatus(mediaState.isPlaying, mediaState.isBuffering, effectiveAccentColor)
        updateCapsuleBorderGlow()
    }

    private fun isExpandedSurfaceMode(targetMode: DisplayMode): Boolean =
        targetMode == DisplayMode.MEDIA_EXPANDED ||
            targetMode == DisplayMode.ACTIVITY_EXPANDED ||
            targetMode == DisplayMode.NOTIFICATION ||
            (targetMode == DisplayMode.SYSTEM_TOAST && !currentConfig.compactSystemEventsEnabled)

    private fun updateCapsuleBorderGlow() {
        val style = SurfaceStyle.fromName(currentConfig.islandSurfaceStyle)
        val glowColor: Int
        val glowWidthPx: Float
        when {
            borderFlashActive -> {
                glowColor = Color.argb(120, Color.red(effectiveAccentColor), Color.green(effectiveAccentColor), Color.blue(effectiveAccentColor))
                glowWidthPx = dpToPx(1.2f).coerceAtLeast(1).toFloat()
            }
            currentConfig.capsuleBorderGlowEnabled -> {
                glowColor = Color.argb(150, Color.red(effectiveAccentColor), Color.green(effectiveAccentColor), Color.blue(effectiveAccentColor))
                glowWidthPx = dpToPx(1.2f).coerceAtLeast(1).toFloat()
            }
            else -> {
                glowColor = Color.TRANSPARENT
                glowWidthPx = 0f
            }
        }
        bgDrawable.updateStyle(
            nextStyle = style,
            cornerRadiusPx = dpToPx(currentConfig.cornerRadiusDp).toFloat(),
            glassOpacity = currentConfig.islandGlassOpacity,
            retroDepthDp = currentConfig.islandRetroDepthDp,
            isExpanded = isExpandedSurfaceMode(mode),
            accentGlowColor = glowColor,
            accentGlowWidthPx = glowWidthPx
        )
    }

    private fun updateBackdropBlurState(targetMode: DisplayMode) {
        val style = SurfaceStyle.fromName(currentConfig.islandSurfaceStyle)
        val shouldBlur = style == SurfaceStyle.FROSTED_GLASS &&
            currentConfig.islandBackdropBlurOnExpand &&
            (targetMode == DisplayMode.MEDIA_EXPANDED || targetMode == DisplayMode.ACTIVITY_EXPANDED) &&
            SurfaceStyleCompat.isCrossWindowBlurSupported(context)
        val radiusDp = if (shouldBlur) 14f else 0f
        if (shouldBlur != lastBackdropBlurEnabled || radiusDp != lastBackdropBlurRadius) {
            lastBackdropBlurEnabled = shouldBlur
            lastBackdropBlurRadius = radiusDp
            onBackdropBlurChanged(shouldBlur, radiusDp)
        }
    }

    private fun reapplyButtonStyles() {
        val pillRadius = dpToPx(16f).toFloat()
        replyBtn.background = createPillRippleDrawable(pillRadius)
        markReadBtn.background = createPillRippleDrawable(pillRadius)
        sendReplyBtn.background = createPillRippleDrawable(pillRadius)
        playPauseBtn.background = createCircleRippleDrawable(Color.parseColor("#38FFFFFF"))
        prevBtn.background = createCircleRippleDrawable()
        nextBtn.background = createCircleRippleDrawable()
        audioOutputBtn.background = createCircleRippleDrawable()
        switchSessionBtn.background = createCircleRippleDrawable()
    }

    private fun triggerIdleTapBounce() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        borderFlashActive = true
        updateCapsuleBorderGlow()
        mainHandler.removeCallbacks(borderFlashResetRunnable)
        mainHandler.postDelayed(borderFlashResetRunnable, 220L)

        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (animScale == 0f) return

        bounceScaleXSpring.cancel()
        bounceScaleYSpring.cancel()
        mainCapsuleContainer.scaleX = 1.08f
        mainCapsuleContainer.scaleY = 0.94f
        bounceScaleXSpring.animateToFinalPosition(1f)
        bounceScaleYSpring.animateToFinalPosition(1f)
    }

    private fun updateMediaBlurBackground() {
        val showBlur = mode == DisplayMode.MEDIA_EXPANDED &&
            currentConfig.mediaBlurBackgroundEnabled &&
            mediaState.albumArt != null
        if (showBlur) {
            val radius = currentConfig.mediaBlurRadius.coerceIn(0f, 100f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && appliedMediaBlurRadius != radius) {
                appliedMediaBlurRadius = radius
                if (radius <= 1f) {
                    mediaBgImageView.setRenderEffect(null)
                } else {
                    mediaBgImageView.setRenderEffect(
                        RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
                    )
                }
            }
            mediaBgImageView.setImageBitmap(mediaState.albumArt)
            mediaBgImageView.visibility = VISIBLE
            mediaBgScrimView.visibility = VISIBLE
        } else {
            mediaBgImageView.visibility = GONE
            mediaBgScrimView.visibility = GONE
        }
    }

    private fun bindNotificationViews(payload: NotificationPayload) {
        if (payload.appIcon != null) {
            notifIconView.setImageBitmap(payload.appIcon)
        } else {
            notifIconView.setImageResource(android.R.drawable.ic_dialog_info)
        }
        notifHeaderView.text = "${payload.appName} · ${payload.title}"
        if (payload.text.isBlank() || payload.text == payload.title) {
            notifBodyView.visibility = GONE
        } else {
            notifBodyView.visibility = VISIBLE
            notifBodyView.text = payload.text
        }

        if (payload.bigPicture != null) {
            notifBigPictureView.setImageBitmap(payload.bigPicture)
            notifBigPictureView.visibility = VISIBLE
        } else {
            notifBigPictureView.setImageDrawable(null)
            notifBigPictureView.visibility = GONE
        }

        val mirrorActions = if (currentConfig.notificationQuickReplyEnabled) {
            payload.actions
        } else {
            payload.actions.filter { it.remoteInput == null && !isMarkReadTitle(it.title) }
        }
        val renderedMirror = if (isReplying) {
            // Preserve existing action chips while user is actively replying
            notifActionsContainer.childCount > 0
        } else if (mirrorActions.isNotEmpty()) {
            populateActionChips(
                container = notifActionsContainer,
                scroll = notifActionsScroll,
                actions = mirrorActions,
                isNotification = true
            )
            true
        } else {
            notifActionsContainer.removeAllViews()
            notifActionsScroll.visibility = GONE
            false
        }

        val showLegacyReply = !renderedMirror && currentConfig.notificationQuickReplyEnabled && payload.replyAction != null
        val showLegacyMarkRead = !renderedMirror && currentConfig.notificationQuickReplyEnabled && payload.markReadIntent != null
        replyBtn.visibility = if (showLegacyReply) VISIBLE else GONE
        markReadBtn.visibility = if (showLegacyMarkRead) VISIBLE else GONE
        if (!isReplying) {
            notifActionsRow.visibility = if (showLegacyReply || showLegacyMarkRead) VISIBLE else GONE
        }
    }

    private fun isMarkReadTitle(title: String): Boolean {
        val lower = title.lowercase(Locale.ROOT)
        return lower.contains("已讀") || lower.contains("read")
    }

    private fun populateActionChips(
        container: LinearLayout,
        scroll: HorizontalScrollView,
        actions: List<IslandAction>,
        isNotification: Boolean
    ) {
        container.removeAllViews()
        if (actions.isEmpty()) {
            scroll.visibility = GONE
            return
        }
        actions.forEachIndexed { idx, action ->
            val chip = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = createPillRippleDrawable(dpToPx(16f).toFloat())
                setPadding(dpToPx(12f), dpToPx(7f), dpToPx(14f), dpToPx(7f))
                attachPressScaleFeedback(this)
                setOnClickListener {
                    handleIslandActionClick(action, isNotification)
                }
            }
            if (action.icon != null) {
                val iconView = ImageView(context).apply {
                    setImageBitmap(action.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                val iconSize = dpToPx(14f)
                chip.addView(
                    iconView,
                    LayoutParams(iconSize, iconSize).apply { marginEnd = dpToPx(5f) }
                )
            }
            val labelText = TextView(context).apply {
                text = action.title.ifBlank { localizedContext.getString(R.string.island_reply) }
                setTextColor(Color.WHITE)
                textSize = 11.5f
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
            }
            chip.addView(labelText)
            container.addView(
                chip,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    if (idx < actions.lastIndex) marginEnd = dpToPx(6f)
                }
            )
        }
        scroll.visibility = VISIBLE
    }

    private fun handleIslandActionClick(action: IslandAction, isNotification: Boolean) {
        if (action.remoteInput != null && isNotification) {
            enterReplyMode(
                NotificationReplyAction(
                    label = action.title.ifBlank { localizedContext.getString(R.string.island_reply) },
                    remoteInput = action.remoteInput,
                    actionIntent = action.actionIntent
                )
            )
            return
        }
        sendPendingIntent(action.actionIntent)
        if (isNotification) {
            dismissActiveNotificationPanel()
        }
    }

    private fun cancelReplyKeyboardRetry() {
        replyKeyboardRunnable?.let { mainHandler.removeCallbacks(it) }
        replyKeyboardRunnable = null
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && isReplying) {
            requestReplyKeyboard(0)
        }
    }

    private fun requestReplyKeyboard(attempt: Int = 0) {
        cancelReplyKeyboardRetry()
        if (!isReplying) return
        val runnable = Runnable {
            if (!isReplying) return@Runnable
            if (replyEditText.visibility != VISIBLE || replyEditText.width <= 0 || replyEditText.height <= 0) {
                if (attempt < 6) requestReplyKeyboard(attempt + 1)
                return@Runnable
            }
            replyEditText.requestFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            var shown = false
            val winFocus = hasWindowFocus()
            if (winFocus) {
                ViewCompat.getWindowInsetsController(replyEditText)?.show(WindowInsetsCompat.Type.ime())
                if (imm.isActive(replyEditText)) {
                    shown = imm.showSoftInput(replyEditText, InputMethodManager.SHOW_IMPLICIT)
                }
            }
            Log.d(
                "CoronaIme",
                "attempt=$attempt winFocus=$winFocus viewFocus=${replyEditText.isFocused} immActive=${imm.isActive(replyEditText)} shown=$shown"
            )
            if (!shown && attempt < 6) {
                requestReplyKeyboard(attempt + 1)
            }
        }
        replyKeyboardRunnable = runnable
        mainHandler.postDelayed(runnable, if (attempt == 0) 0L else 50L)
    }

    private fun enterReplyMode(overrideAction: NotificationReplyAction? = null) {
        isReplying = true
        activeReplyAction = overrideAction ?: notificationPayload?.replyAction
        mainHandler.removeCallbacks(autoDismissRunnable)
        replyInputRow.visibility = VISIBLE
        notifActionsRow.visibility = GONE
        notifActionsScroll.visibility = GONE
        onInputFocusChanged(true)
        transitionTo(DisplayMode.NOTIFICATION)
        requestReplyKeyboard(0)
    }

    private fun exitReplyMode(retransition: Boolean = true) {
        if (!isReplying) return
        isReplying = false
        activeReplyAction = null
        cancelReplyKeyboardRetry()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(replyEditText.windowToken, 0)
        replyEditText.setText("")
        replyInputRow.visibility = GONE
        val hasMirror = notifActionsContainer.childCount > 0
        notifActionsScroll.visibility = if (hasMirror) VISIBLE else GONE
        val hasActions = !hasMirror && (replyBtn.visibility == VISIBLE || markReadBtn.visibility == VISIBLE)
        notifActionsRow.visibility = if (hasActions) VISIBLE else GONE
        onInputFocusChanged(false)
        if (retransition && mode == DisplayMode.NOTIFICATION) {
            transitionTo(DisplayMode.NOTIFICATION)
        }
    }

    private fun sendSamsungMediaOutputBroadcast(pkg: String): Boolean {
        return try {
            val intent = Intent("com.android.systemui.action.OPEN_MEDIA_OUTPUT").apply {
                setPackage("com.android.systemui")
                putExtra("extra_isOccluded", false)
                putExtra("extra_from", 60)
                if (pkg.isNotBlank()) {
                    putExtra("extra_cp_package", pkg)
                }
            }
            context.sendBroadcast(intent)
            Log.d("OutputSwitcher", "direct OPEN_MEDIA_OUTPUT sent=true pkg=$pkg")
            true
        } catch (t: Throwable) {
            Log.w("OutputSwitcher", "direct OPEN_MEDIA_OUTPUT sent=false pkg=$pkg", t)
            false
        }
    }

    private fun launchOutputSwitcherActivity() {
        val intent = Intent(context, OutputSwitcherActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        val optionsBundle = if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                ).toBundle()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                ).toBundle()
        } else {
            null
        }
        val started = runCatching {
            context.startActivity(intent, optionsBundle)
            true
        }.onFailure {
            Log.w("OutputSwitcher", "launchOutputSwitcherActivity failed", it)
        }.getOrDefault(false)
        if (!started) {
            openVolumePanelOrSlider()
        }
    }

    private fun openSystemAudioOutputPanel() {
        collapseExpandedPanel()
        val pkg = mediaState.packageName
        when (currentConfig.mediaOutputMode) {
            "SYSTEM_SWITCHER" -> {
                launchOutputSwitcherActivity()
            }
            "SAMSUNG_SHIZUKU" -> {
                if (ShizukuBridge.isShizukuPermissionGranted()) {
                    Thread {
                        val ok = ShizukuBridge.launchMediaOutputViaShizuku(pkg)
                        Log.d("OutputSwitcher", "shizuku OPEN_MEDIA_OUTPUT ok=$ok pkg=$pkg")
                        if (!ok) {
                            mainHandler.post {
                                if (!sendSamsungMediaOutputBroadcast(pkg)) {
                                    openVolumePanelOrSlider()
                                }
                            }
                        }
                    }.start()
                } else {
                    if (!sendSamsungMediaOutputBroadcast(pkg)) {
                        openVolumePanelOrSlider()
                    }
                }
            }
            else -> {
                if (!sendSamsungMediaOutputBroadcast(pkg)) {
                    openVolumePanelOrSlider()
                }
            }
        }
    }

    private fun openVolumePanelOrSlider() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val panelIntent = Intent(Settings.Panel.ACTION_VOLUME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(panelIntent)
                true
            }.getOrDefault(false)
            if (started) return
        }
        showMusicVolumeSlider()
    }

    private fun showMusicVolumeSlider() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )
    }

    private fun submitReply() {
        val action = activeReplyAction ?: notificationPayload?.replyAction ?: return
        val text = replyEditText.text?.toString().orEmpty()
        if (ReplyHandler.sendReply(context, action, text)) {
            dismissActiveNotificationPanel()
        }
    }

    private fun hideAllInnerLayouts() {
        collapsedMediaRow.visibility = GONE
        collapsedActivityRow.visibility = GONE
        mediaExpandedLayout.visibility = GONE
        activityExpandedLayout.visibility = GONE
        systemToastLayout.visibility = GONE
        compactToastRow.visibility = GONE
        notifLayout.visibility = GONE
        unlockAnimLayout.visibility = GONE
        compactUnlockRow.visibility = GONE
        assistantWaveLayout.visibility = GONE
        collapseTapZone.visibility = GONE
        mediaBgImageView.visibility = GONE
        mediaBgScrimView.visibility = GONE
    }

    private fun updateSecondaryPillVisibility(targetMode: DisplayMode) {
        val showSplit = (targetMode == DisplayMode.MEDIA_COLLAPSED || targetMode == DisplayMode.ACTIVITY_COLLAPSED) &&
            secondaryItem != null &&
            currentConfig.splitIslandEnabled
        secondaryPillContainer.visibility = if (showSplit) VISIBLE else GONE
    }

    private fun transitionTo(nextMode: DisplayMode) {
        mode = nextMode
        hideAllInnerLayouts()
        when (nextMode) {
            DisplayMode.IDLE -> Unit
            DisplayMode.MEDIA_COLLAPSED -> collapsedMediaRow.visibility = VISIBLE
            DisplayMode.MEDIA_EXPANDED -> {
                mediaExpandedLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.ACTIVITY_COLLAPSED -> collapsedActivityRow.visibility = VISIBLE
            DisplayMode.ACTIVITY_EXPANDED -> {
                activityExpandedLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.SYSTEM_TOAST -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    compactToastRow.visibility = VISIBLE
                } else {
                    systemToastLayout.visibility = VISIBLE
                    collapseTapZone.visibility = VISIBLE
                }
            }
            DisplayMode.NOTIFICATION -> {
                notifLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.UNLOCK_ANIM -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    compactUnlockRow.visibility = VISIBLE
                } else {
                    unlockAnimLayout.visibility = VISIBLE
                }
            }
            DisplayMode.ASSISTANT_WAVE -> {
                assistantWaveLayout.visibility = VISIBLE
            }
        }

        val coveringCutout = nextMode == DisplayMode.MEDIA_EXPANDED ||
            nextMode == DisplayMode.ACTIVITY_EXPANDED ||
            (nextMode == DisplayMode.SYSTEM_TOAST && !currentConfig.compactSystemEventsEnabled) ||
            nextMode == DisplayMode.NOTIFICATION ||
            (nextMode == DisplayMode.UNLOCK_ANIM && !currentConfig.compactSystemEventsEnabled) ||
            nextMode == DisplayMode.ASSISTANT_WAVE
        onOverlayCoveringCutoutChanged(coveringCutout)

        updateCapsuleBorderGlow()
        updateBackdropBlurState(nextMode)
        updateMediaBlurBackground()
        updateSecondaryPillVisibility(nextMode)

        mainHandler.removeCallbacks(chronometerRunnable)
        val act = (primaryItem as? QueueItem.Activity)?.activity
        if (act != null && !act.isPaused && act.chronometerTargetEpochMs > 0L &&
            (nextMode == DisplayMode.ACTIVITY_COLLAPSED || nextMode == DisplayMode.ACTIVITY_EXPANDED)
        ) {
            mainHandler.postDelayed(chronometerRunnable, 1000L)
        }

        val (targetW, targetH) = targetSizeFor(nextMode)
        animateSize(targetW, targetH)
    }

    private fun targetSizeFor(targetMode: DisplayMode): Pair<Int, Int> {
        return when (targetMode) {
            DisplayMode.IDLE -> dpToPx(currentConfig.widthDp) to dpToPx(currentConfig.heightDp)
            DisplayMode.MEDIA_COLLAPSED, DisplayMode.ACTIVITY_COLLAPSED ->
                computeCollapsedWidthPx() to dpToPx(currentConfig.heightDp)
            DisplayMode.SYSTEM_TOAST -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    computeCompactEventWidthPx() to dpToPx(currentConfig.heightDp)
                } else {
                    val w = expandedWidthPx()
                    w to measureContentHeightPx(systemToastLayout, w, minHeightDp = 64f, maxHeightDp = 120f)
                }
            }
            DisplayMode.MEDIA_EXPANDED -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(mediaExpandedLayout, w, minHeightDp = 148f, maxHeightDp = 240f)
            }
            DisplayMode.ACTIVITY_EXPANDED -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(activityExpandedLayout, w, minHeightDp = 88f, maxHeightDp = 190f)
            }
            DisplayMode.NOTIFICATION -> {
                val w = expandedWidthPx()
                val maxNotifDp = (resources.displayMetrics.heightPixels * 0.45f) / resources.displayMetrics.density
                w to measureContentHeightPx(
                    notifLayout,
                    w,
                    minHeightDp = 80f,
                    maxHeightDp = maxOf(240f, maxNotifDp)
                )
            }
            DisplayMode.UNLOCK_ANIM -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    computeCompactEventWidthPx() to dpToPx(currentConfig.heightDp)
                } else {
                    val w = minOf(dpToPx(196f), expandedWidthPx())
                    w to measureContentHeightPx(unlockAnimLayout, w, minHeightDp = 64f, maxHeightDp = 96f)
                }
            }
            DisplayMode.ASSISTANT_WAVE -> {
                val w = minOf(dpToPx(248f), expandedWidthPx())
                w to measureContentHeightPx(assistantWaveLayout, w, minHeightDp = 62f, maxHeightDp = 94f)
            }
        }
    }

    private fun expandedWidthPx(): Int {
        val screenWidthPx = resources.displayMetrics.widthPixels
        return minOf(dpToPx(336f), screenWidthPx - dpToPx(24f))
    }

    private fun measureContentHeightPx(
        targetView: View,
        widthPx: Int,
        minHeightDp: Float,
        maxHeightDp: Float
    ): Int {
        val wSpec = MeasureSpec.makeMeasureSpec(widthPx, MeasureSpec.EXACTLY)
        val hSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        targetView.measure(wSpec, hSpec)
        return targetView.measuredHeight.coerceIn(dpToPx(minHeightDp), dpToPx(maxHeightDp))
    }

    private fun computeCompactEventWidthPx(): Int {
        val dm = resources.displayMetrics
        val gapDp = collapsedCenterGapPx() / dm.density
        val wingDp = 64f
        val targetDp = maxOf(currentConfig.widthDp + 68f, gapDp + wingDp * 2f)
        val maxDp = (dm.widthPixels / dm.density) * 0.68f
        return dpToPx(targetDp.coerceAtMost(maxDp))
    }

    private fun computeCollapsedWidthPx(): Int {
        val baseWidthDp = currentConfig.widthDp
        val dm = resources.displayMetrics
        val screenWidthDp = dm.widthPixels / dm.density
        val splitActive = secondaryItem != null && currentConfig.splitIslandEnabled
        val maxScreenRatio = if (splitActive) 0.48f else MEDIA_COLLAPSED_MAX_SCREEN_RATIO

        val gapDp = collapsedCenterGapPx() / dm.density
        val minWingsTotalDp = gapDp + 64f
        val maxWidthDp = maxOf(baseWidthDp, screenWidthDp * maxScreenRatio)
        val scaledWidthDp = maxOf(
            baseWidthDp * MEDIA_COLLAPSED_WIDTH_RATIO,
            baseWidthDp + MEDIA_COLLAPSED_MIN_EXTRA_DP,
            minWingsTotalDp
        )
        val clampedWidthDp = scaledWidthDp.coerceIn(
            minOf(maxOf(MEDIA_COLLAPSED_MIN_TOTAL_DP, baseWidthDp), maxWidthDp),
            maxWidthDp
        )
        return dpToPx(clampedWidthDp)
    }

    private fun animateSize(targetW: Int, targetH: Int) {
        widthSpring.cancel()
        heightSpring.cancel()
        if (currentMainWidthPx == targetW && currentHeightPx == targetH) {
            updateMainContainerLayoutParams()
            dispatchLayoutSize()
            return
        }

        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (animScale == 0f) {
            currentMainWidthPx = targetW
            currentHeightPx = targetH
            widthSpringHolder.value = targetW.toFloat()
            heightSpringHolder.value = targetH.toFloat()
            updateMainContainerLayoutParams()
            dispatchLayoutSize()
            return
        }

        widthSpringHolder.value = currentMainWidthPx.toFloat()
        heightSpringHolder.value = currentHeightPx.toFloat()
        widthSpring.animateToFinalPosition(targetW.toFloat())
        heightSpring.animateToFinalPosition(targetH.toFloat())
    }

    private fun updateMainContainerLayoutParams() {
        (mainCapsuleContainer.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = currentMainWidthPx
            lp.height = currentHeightPx
            mainCapsuleContainer.layoutParams = lp
        }
    }

    private fun dispatchLayoutSize() {
        updateMainContainerLayoutParams()
        onSizeChanged(currentTotalWidthPxValue(), currentHeightPx, currentSplitXOffsetPxValue())
    }

    private fun createPillRippleDrawable(cornerRadiusPx: Float, fillColor: Int = Color.parseColor("#26FFFFFF")): android.graphics.drawable.Drawable =
        IslandSurfaceDecorator.createButtonBackground(
            context = context,
            style = SurfaceStyle.fromName(currentConfig.islandSurfaceStyle),
            cornerRadiusPx = cornerRadiusPx,
            isCircle = false,
            emphasized = Color.alpha(fillColor) > 0x30
        )

    private fun createCircleRippleDrawable(fillColor: Int = Color.parseColor("#26FFFFFF")): android.graphics.drawable.Drawable =
        IslandSurfaceDecorator.createButtonBackground(
            context = context,
            style = SurfaceStyle.fromName(currentConfig.islandSurfaceStyle),
            cornerRadiusPx = 0f,
            isCircle = true,
            emphasized = Color.alpha(fillColor) > 0x30
        )

    private fun attachPressScaleFeedback(view: View) {
        IslandSurfaceDecorator.attachPressFeedback(view, SurfaceStyle.fromName(currentConfig.islandSurfaceStyle))
    }

    private fun makePillActionButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = createPillRippleDrawable(dpToPx(16f).toFloat())
            setPadding(dpToPx(14f), dpToPx(7f), dpToPx(14f), dpToPx(7f))
            attachPressScaleFeedback(this)
            setOnClickListener { onClick() }
        }

    private fun makeCircleTextButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = createCircleRippleDrawable()
            attachPressScaleFeedback(this)
            setOnClickListener { onClick() }
        }

    private fun makeCircleIconButton(
        resId: Int,
        emphasized: Boolean = false,
        onClick: () -> Unit
    ): ImageButton =
        ImageButton(context).apply {
            setImageResource(resId)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val fill = if (emphasized) Color.parseColor("#38FFFFFF") else Color.parseColor("#26FFFFFF")
            background = createCircleRippleDrawable(fill)
            attachPressScaleFeedback(this)
            setOnClickListener { onClick() }
        }

    private fun roundedOutlineProvider(radius: Float) = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
    }

    private fun formatMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", min, sec)
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
