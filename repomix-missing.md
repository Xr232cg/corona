This file is a merged representation of a subset of the codebase, containing specifically included files, combined into a single document by Repomix.

# File Summary

## Purpose
This file contains a packed representation of a subset of the repository's contents that is considered the most important context.
It is designed to be easily consumable by AI systems for analysis, code review,
or other automated processes.

## File Format
The content is organized as follows:
1. This summary section
2. Repository information
3. Directory structure
4. Repository files (if enabled)
5. Multiple file entries, each consisting of:
  a. A header with the file path (## File: path/to/file)
  b. The full contents of the file in a code block

## Usage Guidelines
- This file should be treated as read-only. Any changes should be made to the
  original repository files, not this packed version.
- When processing this file, use the file path to distinguish
  between different files in the repository.
- Be aware that this file may contain sensitive information. Handle it with
  the same level of security as you would the original repository.

## Notes
- Some files may have been excluded based on .gitignore rules and Repomix's configuration
- Binary files are not included in this packed representation. Please refer to the Repository Structure section for a complete list of file paths, including binary files
- Only files matching these patterns are included: app/src/main/java/com/xr232cg/corona/island/DynamicIslandView.kt, app/src/main/java/com/xr232cg/corona/services/UnifiedAccessibilityService.kt, app/src/main/java/com/xr232cg/corona/ui/FeaturesTab.kt, app/build.gradle.kts, docs/STATUS.md
- Files matching patterns in .gitignore are excluded
- Files matching default ignore patterns are excluded
- Files are sorted by Git change count (files with more changes are at the bottom)

# Directory Structure
```
app/
  src/
    main/
      java/
        com/
          xr232cg/
            corona/
              island/
                DynamicIslandView.kt
              services/
                UnifiedAccessibilityService.kt
              ui/
                FeaturesTab.kt
  build.gradle.kts
docs/
  STATUS.md
```

# Files

## File: app/src/main/java/com/xr232cg/corona/island/DynamicIslandView.kt
```kotlin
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
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.MediaState
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.bus.NotificationReplyAction
import com.xr232cg.corona.core.bus.UnlockAnimState
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import com.xr232cg.corona.core.model.SystemEventToast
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
    private val onOverlayCoveringCutoutChanged: (Boolean) -> Unit = {}
) : LinearLayout(context) {

    companion object {
        private const val MEDIA_KEY = "__MEDIA__"
        private const val FALLBACK_RECORDING_KEY = "__SYS_RECORDING__"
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
    private var ongoingActivities: List<IslandActivity> = emptyList()
    private var notificationPayload: NotificationPayload? = null
    private var activeToast: SystemEventToast? = null
    private var activeToastId: Long = -1L
    private var swappedSecondaryKey: String? = null
    private var primaryItem: QueueItem? = null
    private var secondaryItem: QueueItem? = null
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

    private val bgDrawable = GradientDrawable().apply {
        setColor(Color.BLACK)
        cornerRadius = dpToPx(currentConfig.cornerRadiusDp).toFloat()
    }
    private val secondaryBgDrawable = GradientDrawable().apply {
        setColor(Color.BLACK)
        cornerRadius = dpToPx(currentConfig.heightDp / 2f).toFloat()
    }

    private val mainCapsuleContainer = FrameLayout(context).apply {
        background = bgDrawable
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, bgDrawable.cornerRadius)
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
        setPadding(dpToPx(6f), 0, dpToPx(8f), 0)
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
        isClickable = currentConfig.mediaRightTapPlayPauseEnabled
        isFocusable = currentConfig.mediaRightTapPlayPauseEnabled
        setOnClickListener {
            if (currentConfig.mediaRightTapPlayPauseEnabled && mode == DisplayMode.MEDIA_COLLAPSED) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                CoronaEventBus.mediaControlDelegate?.togglePlayPause()
            } else {
                handleRootClick()
            }
        }
    }

    // --- Collapsed Activity 3-Column Views ---
    private val collapsedActivityRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(6f), 0, dpToPx(8f), 0)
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
        setPadding(dpToPx(8f), 0, dpToPx(6f), 0)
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

        currentConfig = config
        if (prevLang != config.appLanguage) {
            localizedContext = CoronaLocale.localizedContext(context, config.appLanguage)
            refreshLocalizedTexts()
        }
        if (prevAccentMode != config.accentColorMode || prevCustomAccent != config.customAccentColor) {
            recomputeEffectiveAccentColor()
        }
        if (prevGlow != config.capsuleBorderGlowEnabled) {
            updateCapsuleBorderGlow()
        }
        if (prevProgressStyle != config.mediaProgressStyle) {
            mediaSeekBar.setStyle(config.mediaProgressStyle)
        }
        if (!config.unlockAnimEnabled && prevUnlockEnabled && unlockAnimState != UnlockAnimState.NONE) {
            unlockAnimState = UnlockAnimState.NONE
            unlockAnimView.setState(UnlockAnimState.NONE)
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

        bgDrawable.cornerRadius = dpToPx(config.cornerRadiusDp).toFloat()
        mainCapsuleContainer.invalidateOutline()
        val pillSize = secondaryPillSizePx()
        secondaryBgDrawable.cornerRadius = pillSize / 2f
        secondaryPillContainer.invalidateOutline()

        if (prevSide != config.splitPillSide) {
            rebuildRootChildOrder()
        } else {
            (secondaryPillContainer.layoutParams as? LayoutParams)?.let { lp ->
                lp.width = pillSize
                lp.height = pillSize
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
            prevSide != config.splitPillSide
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

    fun updateSystemRecordingFallback(active: Boolean) {
        if (systemRecordingFallback != active) {
            systemRecordingFallback = active
            reconcileQueueAndDisplay()
        }
    }

    fun updateUnlockAnimState(state: UnlockAnimState) {
        val isReTriggerUnlocked = state == UnlockAnimState.UNLOCKED
        if (unlockAnimState == state && !isReTriggerUnlocked) return
        if (!currentConfig.unlockAnimEnabled && state != UnlockAnimState.NONE) return
        // Do not interrupt active call, reply input, or notification popup
        val hasActiveCall = ongoingActivities.any { it.type == ActivityType.CALL }
        if (state != UnlockAnimState.NONE && (isReplying || hasActiveCall || mode == DisplayMode.NOTIFICATION)) return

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
        if (mode == DisplayMode.NOTIFICATION) return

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
        list.sortWith(
            compareByDescending<QueueItem> { it.priority }
                .thenByDescending { it.updatedAt }
        )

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
        swappedSecondaryKey = secondary.key
        reconcileQueueAndDisplay(forceTransition = true)
        when (primaryItem) {
            is QueueItem.Media -> transitionTo(DisplayMode.MEDIA_EXPANDED)
            is QueueItem.Activity -> transitionTo(DisplayMode.ACTIVITY_EXPANDED)
            null -> Unit
        }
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
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isSeeking && !swipeTriggered) {
                    val deltaX = event.rawX - touchDownX
                    val deltaY = event.rawY - touchDownY
                    if (isCollapsedState) {
                        if (deltaY > dpToPx(24f) && abs(deltaY) > abs(deltaX) * 1.3f) {
                            swipeTriggered = true
                            mainCapsuleContainer.cancelLongPress()
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            onOpenNotificationShade()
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
                if (item.activity.icon != null) {
                    secondaryIconView.setColorFilter(item.activity.accentColor)
                    secondaryIconView.setImageBitmap(item.activity.icon)
                } else {
                    secondaryIconView.setColorFilter(item.activity.accentColor)
                    secondaryIconView.setImageResource(android.R.drawable.ic_dialog_info)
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
            activityMiniIconView.setColorFilter(act.accentColor)
            activityMiniIconView.setImageResource(android.R.drawable.ic_dialog_info)
            activityExpandedIconView.setColorFilter(act.accentColor)
            activityExpandedIconView.setImageResource(android.R.drawable.ic_dialog_info)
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

    private fun updateCapsuleBorderGlow() {
        when {
            borderFlashActive -> {
                val c = Color.argb(120, Color.red(effectiveAccentColor), Color.green(effectiveAccentColor), Color.blue(effectiveAccentColor))
                bgDrawable.setStroke(dpToPx(1.2f).coerceAtLeast(1), c)
            }
            currentConfig.capsuleBorderGlowEnabled -> {
                val c = Color.argb(150, Color.red(effectiveAccentColor), Color.green(effectiveAccentColor), Color.blue(effectiveAccentColor))
                bgDrawable.setStroke(dpToPx(1.2f).coerceAtLeast(1), c)
            }
            else -> {
                bgDrawable.setStroke(0, Color.TRANSPARENT)
            }
        }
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
        val renderedMirror = if (!isReplying && mirrorActions.isNotEmpty()) {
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

    private fun createPillRippleDrawable(cornerRadiusPx: Float, fillColor: Int = Color.parseColor("#26FFFFFF")): RippleDrawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(fillColor)
            setStroke(dpToPx(1f).coerceAtLeast(1), Color.parseColor("#1FFFFFFF"))
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")), content, mask)
    }

    private fun createCircleRippleDrawable(fillColor: Int = Color.parseColor("#26FFFFFF")): RippleDrawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
            setStroke(dpToPx(1f).coerceAtLeast(1), Color.parseColor("#1FFFFFFF"))
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")), content, mask)
    }

    private fun attachPressScaleFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            val animScale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            if (animScale > 0f) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80L).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                    }
                }
            }
            false
        }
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
```

## File: app/src/main/java/com/xr232cg/corona/services/UnifiedAccessibilityService.kt
```kotlin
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

    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioManager: AudioManager? = null
    private var isRecordingCallbackActive = false
    private var isAssistantPlaybackActive = false
    private var isAssistantWindowActive = false
    private var isBiometricWindowVisible = false
    private var biometricStartedWhileLocked = false
    private var biometricCancelClicked = false
    private var lastBiometricChangeMs = 0L

    private val biometricPackages = setOf(
        "com.samsung.android.biometrics.app.setting",
        "com.samsung.android.authfw",
        "com.samsung.android.samsungpass"
    )
    private val biometricKeywords = listOf(
        "biometric", "authcontainer", "authdialog", "fingerprint", "face", "credential"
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
            // Protect active UNLOCKED animation from delayed SCANNING->NONE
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
        isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        mountDynamicIsland()
        mountEnergyRing()
        mountEdgeLighting()
        registerSystemReceiver()
        registerAudioCallbacks()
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
                mainHandler.removeCallbacks(biometricGraceExitRunnable)
                mainHandler.removeCallbacks(biometricTimeoutRunnable)
                isBiometricWindowVisible = false
                biometricStartedWhileLocked = false
                biometricCancelClicked = false
                if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.SCANNING) {
                    CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
                }
                android.util.Log.d("CoronaBiometric", "ACTION_SCREEN_OFF -> NONE")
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

    private fun isBiometricOverlayActive(): Boolean {
        val windowList = runCatching { windows }.getOrNull().orEmpty()
        for (w in windowList) {
            val rootPkg = runCatching { w.root?.packageName?.toString().orEmpty() }.getOrDefault("")
            val title = runCatching { w.title?.toString().orEmpty() }.getOrDefault("")
            if (rootPkg in biometricPackages) return true
            if (rootPkg == "com.android.systemui" &&
                biometricKeywords.any { title.contains(it, ignoreCase = true) }
            ) return true
        }
        val activePkg = runCatching { rootInActiveWindow?.packageName?.toString().orEmpty() }.getOrDefault("")
        return activePkg in biometricPackages
    }

    private fun triggerUnlockedAnim(reason: String = "unknown") {
        isBiometricWindowVisible = false
        biometricStartedWhileLocked = false
        biometricCancelClicked = false
        mainHandler.removeCallbacks(biometricGraceExitRunnable)
        mainHandler.removeCallbacks(biometricTimeoutRunnable)
        mainHandler.removeCallbacks(unlockClearRunnable)
        if (!currentConfig.islandEnabled || !currentConfig.unlockAnimEnabled) return
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        android.util.Log.d("CoronaBiometric", "triggerUnlockedAnim reason=$reason keyguardLocked=${km?.isKeyguardLocked}")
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

        // Debounced biometric scan state machine
        if (event != null && currentConfig.islandEnabled && currentConfig.unlockAnimEnabled) {
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED && isBiometricWindowVisible) {
                val clickText = event.text?.joinToString(" ").orEmpty()
                if (clickText.contains("取消") || clickText.contains("cancel", ignoreCase = true)) {
                    biometricCancelClicked = true
                    android.util.Log.d("CoronaBiometric", "cancel button clicked: '$clickText'")
                }
            }

            val pkg = event.packageName?.toString().orEmpty()
            val cls = event.className?.toString().orEmpty()
            val isEventBio = pkg in biometricPackages ||
                (pkg == "com.android.systemui" && biometricKeywords.any { cls.contains(it, ignoreCase = true) })
            val overlayActive = isEventBio || isBiometricOverlayActive()
            val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
            val lockedNow = km?.isKeyguardLocked == true

            if (overlayActive) {
                mainHandler.removeCallbacks(biometricGraceExitRunnable)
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
            } else if (isBiometricWindowVisible && now - lastBiometricChangeMs > 180L) {
                // Grace period 400ms to prevent focus jitter from cutting off SCANNING
                mainHandler.removeCallbacks(biometricGraceExitRunnable)
                mainHandler.postDelayed(biometricGraceExitRunnable, 400L)
            }
        }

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
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/FeaturesTab.kt
```kotlin
package com.xr232cg.corona.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xr232cg.corona.R
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.services.ShizukuBridge
import com.xr232cg.corona.services.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeaturesTab(
    config: IslandConfig,
    writeSecureGranted: Boolean,
    shizukuAvailable: Boolean,
    bluetoothConnectGranted: Boolean,
    onShizukuGranted: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onLanguageSelected: (String) -> Unit,
    onUpdateConfig: (IslandConfig) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAppPickerDialog by remember { mutableStateOf(false) }
    val shizukuStatus by ShizukuBridge.statusFlow.collectAsState()
    var localWriteSecure by remember(writeSecureGranted) { mutableStateOf(writeSecureGranted) }
    var verifyMessage by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner, context) {
        ShizukuBridge.ensureListenersRegistered(context)
        ShizukuBridge.setPermissionResultCallback { granted ->
            if (granted) {
                val ok = ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                localWriteSecure = ok || ShizukuBridge.hasWriteSecureSettingsPermission(context)
                onShizukuGranted(localWriteSecure)
                val msg = context.getString(
                    if (localWriteSecure) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                )
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } else {
                verifyMessage = context.getString(R.string.features_shizuku_hint_open)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ShizukuBridge.refreshStatus(context)
                val hasPerm = ShizukuBridge.hasWriteSecureSettingsPermission(context)
                localWriteSecure = hasPerm
                onShizukuGranted(hasPerm)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ShizukuBridge.setPermissionResultCallback(null)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_media_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_enable),
                    subtitle = context.getString(R.string.features_media_enable_sub),
                    checked = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaModuleEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_blur),
                    subtitle = context.getString(R.string.features_media_blur_sub),
                    checked = config.mediaBlurBackgroundEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaBlurBackgroundEnabled = it)) }
                )
                if (config.mediaBlurBackgroundEnabled) {
                    ConfigSlider(
                        label = context.getString(
                            R.string.features_media_blur_radius,
                            config.mediaBlurRadius.toInt()
                        ),
                        value = config.mediaBlurRadius,
                        range = 0f..100f
                    ) {
                        onUpdateConfig(config.copy(mediaBlurRadius = it.coerceIn(0f, 100f)))
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.features_media_right_tap),
                    subtitle = context.getString(R.string.features_media_right_tap_sub),
                    checked = config.mediaRightTapPlayPauseEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaRightTapPlayPauseEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_output),
                    subtitle = context.getString(R.string.features_media_output_sub),
                    checked = config.mediaOutputButtonEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaOutputButtonEnabled = it)) }
                )
                Text(
                    context.getString(R.string.features_output_mode_title),
                    style = MaterialTheme.typography.bodyMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.output_mode_samsung_direct),
                        selected = config.mediaOutputMode == "SAMSUNG_DIRECT",
                        onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SAMSUNG_DIRECT")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.output_mode_system_switcher),
                        selected = config.mediaOutputMode == "SYSTEM_SWITCHER",
                        onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SYSTEM_SWITCHER")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.output_mode_samsung_shizuku),
                        selected = config.mediaOutputMode == "SAMSUNG_SHIZUKU",
                        onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SAMSUNG_SHIZUKU")) }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_long_press_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_long_press_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.long_press_open_app),
                        selected = config.islandLongPressAction == "OPEN_APP",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "OPEN_APP")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_primary_action),
                        selected = config.islandLongPressAction == "PRIMARY_ACTION",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "PRIMARY_ACTION")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_voice_assistant),
                        selected = config.islandLongPressAction == "VOICE_ASSISTANT",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "VOICE_ASSISTANT")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_none),
                        selected = config.islandLongPressAction == "NONE",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "NONE")) }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_activities_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_activities_enable),
                    subtitle = context.getString(R.string.features_activities_enable_sub),
                    checked = config.ongoingActivitiesEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(ongoingActivitiesEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_split_enable),
                    subtitle = context.getString(R.string.features_split_enable_sub),
                    checked = config.splitIslandEnabled,
                    enabled = config.ongoingActivitiesEnabled || config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(splitIslandEnabled = it)) }
                )
                Text(
                    context.getString(R.string.features_split_side),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isLeft = config.splitPillSide == "LEFT"
                    if (isLeft) {
                        Button(onClick = {}) { Text(context.getString(R.string.features_split_left)) }
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "RIGHT")) }
                        ) { Text(context.getString(R.string.features_split_right)) }
                    } else {
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "LEFT")) }
                        ) { Text(context.getString(R.string.features_split_left)) }
                        Button(onClick = {}) { Text(context.getString(R.string.features_split_right)) }
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_hardware_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_hardware_enable),
                    subtitle = context.getString(R.string.features_hardware_enable_sub),
                    checked = config.hardwareFeedbackEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hardwareFeedbackEnabled = it)) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Text(
                        context.getString(
                            if (bluetoothConnectGranted) R.string.features_bt_granted
                            else R.string.features_bt_denied
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!bluetoothConnectGranted) {
                        OutlinedButton(onClick = onRequestBluetoothPermission) {
                            Text(context.getString(R.string.features_bt_btn))
                        }
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_avoidance_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_hide_fullscreen),
                    subtitle = context.getString(R.string.features_hide_fullscreen_sub),
                    checked = config.hideInFullscreenEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hideInFullscreenEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_hide_landscape),
                    subtitle = context.getString(R.string.features_hide_landscape_sub),
                    checked = config.hideInLandscapeEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hideInLandscapeEnabled = it)) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_notif_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_notif_enable),
                    subtitle = context.getString(R.string.features_notif_enable_sub),
                    checked = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationModuleEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_notif_reply),
                    subtitle = context.getString(R.string.features_notif_reply_sub),
                    checked = config.notificationQuickReplyEnabled,
                    enabled = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationQuickReplyEnabled = it)) }
                )
                ConfigSlider(
                    label = context.getString(
                        R.string.features_notif_duration,
                        config.notificationDurationSec
                    ),
                    value = config.notificationDurationSec.toFloat(),
                    range = 2f..15f,
                    steps = 12
                ) {
                    onUpdateConfig(config.copy(notificationDurationSec = it.toInt().coerceIn(2, 15)))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_notif_filter_title),
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_all),
                        selected = config.notifFilterMode == "ALL",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "ALL")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_blacklist),
                        selected = config.notifFilterMode == "BLACKLIST",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "BLACKLIST")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_whitelist),
                        selected = config.notifFilterMode == "WHITELIST",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "WHITELIST")) }
                    )
                }
                ToggleRow(
                    title = context.getString(R.string.notif_filter_protect_critical),
                    subtitle = context.getString(R.string.notif_filter_protect_critical_sub),
                    checked = config.notifFilterProtectCritical,
                    onCheckedChange = { onUpdateConfig(config.copy(notifFilterProtectCritical = it)) }
                )
                OutlinedButton(
                    enabled = config.notifFilterMode != "ALL",
                    onClick = { showAppPickerDialog = true }
                ) {
                    Text(context.getString(R.string.notif_filter_edit_btn, config.notifFilterPackages.size))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_notif_gestures_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_tap_close),
                    subtitle = context.getString(R.string.notif_gesture_tap_close_sub),
                    checked = config.notifTapAnywhereToClose,
                    onCheckedChange = { onUpdateConfig(config.copy(notifTapAnywhereToClose = it)) }
                )
                if (config.notifTapAnywhereToClose) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguageChip(
                            label = context.getString(R.string.notif_gesture_scope_both),
                            selected = config.notifTapCloseScope == "CARD_AND_OUTSIDE",
                            onClick = { onUpdateConfig(config.copy(notifTapCloseScope = "CARD_AND_OUTSIDE")) }
                        )
                        LanguageChip(
                            label = context.getString(R.string.notif_gesture_scope_outside),
                            selected = config.notifTapCloseScope == "OUTSIDE_ONLY",
                            onClick = { onUpdateConfig(config.copy(notifTapCloseScope = "OUTSIDE_ONLY")) }
                        )
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_swipe_up),
                    subtitle = context.getString(R.string.notif_gesture_swipe_up_sub),
                    checked = config.notifSwipeUpCollapse,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeUpCollapse = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_swipe_horiz),
                    subtitle = context.getString(R.string.notif_gesture_swipe_horiz_sub),
                    checked = config.notifSwipeHorizontalDismiss,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeHorizontalDismiss = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_dismiss_system),
                    subtitle = context.getString(R.string.notif_gesture_dismiss_system_sub),
                    checked = config.notifSwipeDismissFromSystem,
                    enabled = config.notifSwipeHorizontalDismiss,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeDismissFromSystem = it)) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_language_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_language_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguageChip(
                        label = context.getString(R.string.lang_system),
                        selected = config.appLanguage == CoronaLocale.MODE_SYSTEM,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_SYSTEM) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.lang_zh_tw),
                        selected = config.appLanguage == CoronaLocale.MODE_ZH_TW,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_ZH_TW) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.lang_en),
                        selected = config.appLanguage == CoronaLocale.MODE_EN,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_EN) }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_advanced_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_advanced_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val secStatus = context.getString(
                    if (localWriteSecure) R.string.status_granted else R.string.status_not_granted
                )
                val shizukuStatusText = context.getString(
                    when (shizukuStatus) {
                        ShizukuStatus.NOT_INSTALLED -> R.string.shizuku_status_not_installed
                        ShizukuStatus.BINDER_DEAD -> R.string.shizuku_status_binder_dead
                        ShizukuStatus.NOT_AUTHORIZED -> R.string.shizuku_status_not_authorized
                        ShizukuStatus.AUTHORIZED -> R.string.shizuku_status_authorized
                    }
                )
                Text(
                    context.getString(R.string.features_adb_status_line, secStatus),
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val (ok, detail) = ShizukuBridge.verifyWriteSecureSettingsActive(context)
                            localWriteSecure = ok
                            onShizukuGranted(ok)
                            val msg = context.getString(
                                if (ok) R.string.features_verify_ok else R.string.features_verify_fail,
                                detail
                            )
                            verifyMessage = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    ) { Text(context.getString(R.string.features_verify_adb_btn)) }

                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val cmd = ShizukuBridge.adbGrantCommand(context)
                            cm.setPrimaryClip(ClipData.newPlainText("ADB Command", cmd))
                            Toast.makeText(
                                context,
                                context.getString(R.string.features_adb_copied),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) { Text(context.getString(R.string.features_adb_btn)) }
                }

                Text(
                    context.getString(R.string.features_shizuku_status_line, shizukuStatusText),
                    style = MaterialTheme.typography.bodySmall
                )
                if (verifyMessage.isNotBlank()) {
                    Text(
                        verifyMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            val st = ShizukuBridge.refreshStatus(context)
                            when (st) {
                                ShizukuStatus.AUTHORIZED -> {
                                    val granted = ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                                    localWriteSecure = granted || ShizukuBridge.hasWriteSecureSettingsPermission(context)
                                    onShizukuGranted(localWriteSecure)
                                    val msg = context.getString(
                                        if (localWriteSecure) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                                    )
                                    verifyMessage = msg
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                                ShizukuStatus.NOT_AUTHORIZED -> {
                                    val started = ShizukuBridge.requestShizukuPermission(context)
                                    if (!started) {
                                        verifyMessage = context.getString(R.string.features_shizuku_hint_open)
                                    }
                                }
                                else -> {
                                    verifyMessage = context.getString(R.string.features_shizuku_hint_open)
                                }
                            }
                        }
                    ) { Text(context.getString(R.string.features_shizuku_retry_btn)) }

                    OutlinedButton(
                        onClick = {
                            val opened = ShizukuBridge.openShizukuApp(context)
                            if (!opened) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.shizuku_status_not_installed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    ) { Text(context.getString(R.string.features_open_shizuku_btn)) }

                    OutlinedButton(
                        onClick = {
                            ShizukuBridge.refreshStatus(context)
                            val hasPerm = ShizukuBridge.hasWriteSecureSettingsPermission(context)
                            localWriteSecure = hasPerm
                            onShizukuGranted(hasPerm)
                        }
                    ) { Text(context.getString(R.string.features_refresh_status_btn)) }
                }

                ToggleRow(
                    title = context.getString(R.string.features_suppress_headsup),
                    checked = config.suppressSystemHeadsUp,
                    enabled = localWriteSecure,
                    onCheckedChange = { onUpdateConfig(config.copy(suppressSystemHeadsUp = it)) }
                )
                Text(
                    context.getString(R.string.features_headsup_oneui_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val allAppsIntent = Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)
                        val started = runCatching {
                            context.startActivity(allAppsIntent)
                            true
                        }.getOrDefault(false)
                        if (!started) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                )
                            }
                        }
                    }
                ) {
                    Text(context.getString(R.string.features_open_notif_settings))
                }
            }
        }
    }

    if (showAppPickerDialog) {
        AppFilterPickerDialog(
            initialSelected = config.notifFilterPackages,
            initialIncludeSystem = config.notifFilterIncludeSystem,
            onDismiss = { showAppPickerDialog = false },
            onSave = { selected, includeSystem ->
                showAppPickerDialog = false
                onUpdateConfig(
                    config.copy(
                        notifFilterPackages = selected,
                        notifFilterIncludeSystem = includeSystem
                    )
                )
            }
        )
    }
}

@Composable
private fun AppFilterPickerDialog(
    initialSelected: Set<String>,
    initialIncludeSystem: Boolean,
    onDismiss: () -> Unit,
    onSave: (Set<String>, Boolean) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var includeSystem by remember { mutableStateOf(initialIncludeSystem) }
    var selectedPackages by remember { mutableStateOf(initialSelected) }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(includeSystem) {
        loading = true
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherPkgs = pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                PackageManager.MATCH_ALL
            ).mapTo(HashSet()) { it.activityInfo.packageName }

            val allInfos = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            allInfos.mapNotNull { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isLauncher = info.packageName in launcherPkgs
                if (!includeSystem && !isLauncher) return@mapNotNull null
                if (info.packageName == context.packageName) return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(info).toString() }
                    .getOrDefault(info.packageName)
                InstalledAppEntry(info.packageName, label, isSystem)
            }.sortedWith(compareByDescending<InstalledAppEntry> { it.packageName in selectedPackages }.thenBy { it.label.lowercase() })
        }
        loading = false
    }

    val filtered = remember(apps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.notif_filter_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(context.getString(R.string.notif_filter_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeSystem = !includeSystem }
                ) {
                    Checkbox(
                        checked = includeSystem,
                        onCheckedChange = { includeSystem = it }
                    )
                    Text(context.getString(R.string.notif_filter_include_system))
                }
                if (loading) {
                    Text(
                        context.getString(R.string.notif_filter_loading),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val checked = app.packageName in selectedPackages
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPackages = if (checked) {
                                            selectedPackages - app.packageName
                                        } else {
                                            selectedPackages + app.packageName
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNowChecked ->
                                        selectedPackages = if (isNowChecked) {
                                            selectedPackages + app.packageName
                                        } else {
                                            selectedPackages - app.packageName
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedPackages, includeSystem) }) {
                Text(context.getString(R.string.notif_filter_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.notif_filter_cancel))
            }
        }
    )
}

@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}
```

## File: app/build.gradle.kts
```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.xr232cg.corona"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.xr232cg.corona"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "0.3.7-phase3g"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.datastore:datastore-preferences:1.1.2")
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")

    implementation(platform("androidx.compose:compose-bom:2025.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")

    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
```

## File: docs/STATUS.md
```markdown
<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目前版本**：`0.3.7-phase3g`（`versionCode = 6`）
- **目前階段**：Phase 3G（Shizuku 授權生命週期重構與 ADB 雙軌驗證、媒體右側點擊開關與模糊程度滑桿、計時器過濾 `DateTimeView`/`TextClock` 系統時間、Quick Share 優先放行與四層進度解析、生物辨識防抖狀態機與解鎖綠勾修復已完成，`:app:assembleDebug` 編譯與打包成功）
- **最後驗證裝置**：Samsung Galaxy A56 5G（待實機驗證 Phase 3G）

## 已完成項目
- [x] Phase 1–3B.1 核心功能（動態島、媒體控制、通知與 `RemoteInput`、進行中活動解析、Priority Queue、Split Island、硬體回饋、`SpringAnimation`、智慧避讓、前相機孔安全區、模糊封面、中英雙語即時切換、Energy Ring、Edge Lighting）。
- [x] **任務 1：計時器深層解析補強**（`island/ActivityParser.kt`）：
  - `parseFromRemoteViews()` 優先使用 `createPackageContext(pkg, CONTEXT_IGNORE_SECURITY)` inflate（失敗退回本體 `context`），若 `bigContentView` / `contentView` / `headsUpContentView` 皆空則透過 `Notification.Builder.recoverBuilder()` 嘗試取得候選視圖。
  - 過濾隱藏佔位節點（`visibility != View.VISIBLE`），掃描全部 `Chronometer` 與可見 `TextView` 不提早中斷。
  - 補充 `CLOCK_PACKAGES` 在 `usesChronometer == false` 時對 `notification.when > now + 2000L` 的檢查。
  - 倒數超時安全防護，並於 `CoronaTimer` Log 清楚印出實際資料來源、`pkgContext`/`recoverBuilder` 例外與 `actions` 資訊。
- [x] **任務 2：Heads-up 抑制排查與補強**（`services/ShizukuBridge.kt`、`services/UnifiedAccessibilityService.kt`、`ui/FeaturesTab.kt`）：
  - `setHeadsUpEnabled()` 寫入後立即回讀驗證並記錄 `CoronaHeadsUp` Log；若 `Settings.Global.putInt` 失敗但已授權 Shizuku，自動 fallback 執行 `settings put global heads_up_notifications_enabled 0/1`。
  - `FeaturesTab.kt` 補上 One UI 精簡彈出與個別分類說明，以及跳轉系統通知設定的快捷按鈕。
- [x] **任務 3：支援 Discord / LINE / Instagram 通話中狀態**（`island/ActivityParser.kt`、`services/UnifiedNotificationListener.kt`）：
  - 鎖定 `com.discord`、`jp.naver.line.android`、`com.instagram.android`，擴充通話語意／動作關鍵字與 `SEMANTIC_ACTION_CALL` 判斷。
  - 通話類型若無 `Chronometer` 但有 `notification.when > 0L`，以 `when` 作為正計時起點。
  - 新增 `CoronaCall` 診斷 Log。
- [x] **任務 4：通用通知互動按鍵轉發（`notification.actions` 全量鏡像）**：
  - `core/model/IslandActivity.kt` 新增 `IslandAction`，並於 `IslandActivity` 與 `NotificationPayload` 新增 `actions: List<IslandAction>`。
  - `island/ActivityParser.kt` 新增 `extractActions()`，`UnifiedNotificationListener.kt` 與 `ActivityParser.kt` 共用全量轉換。
  - `island/DynamicIslandView.kt` 於 `notifLayout` 與 `activityExpandedLayout` 新增橫向可捲動膠囊按鈕列（有 `remoteInput` 時綁定回覆輸入列；否則以 `sendPendingIntent()` 觸發）。
- [x] **任務 5：移除快捷工具列並重設膠囊手勢**：
  - 刪除 `island/IslandQuickActions.kt`、`AndroidManifest.xml` 移除 `ACCESS_NOTIFICATION_POLICY`、移除 `quickActionsEnabled` 與 `DisplayMode.QUICK_ACTIONS`。
  - `DynamicIslandView.kt` 與 `UnifiedAccessibilityService.kt` 新增收合態垂直下拉（`deltaY > 24dp && abs(deltaY) > abs(deltaX) * 1.3f`）觸發 `GLOBAL_ACTION_NOTIFICATIONS` 開啟系統通知欄。
  - `IslandConfigStore.kt` 與 `FeaturesTab.kt` 新增 `islandLongPressAction`（`OPEN_APP` / `PRIMARY_ACTION` / `NONE`）。
- [x] 版本號更新為 `versionCode = 3`、`versionName = "0.3.4-phase3d"`，並更新 `docs/ARCHITECTURE.md`。
- [x] **Batch B / Phase 3E（`0.3.5-phase3e`，`versionCode = 4`）**：
  - **新增檔案**：
    - `island/MediaWaveSeekBar.kt`：支援 `WAVE`（動態正弦波形、暫停平滑拉平）與 `PILL`（加粗發光圓條）的可拖曳進度條，`onDraw()` 零配置且相容 `animator_duration_scale == 0`。
    - `island/IslandEffectViews.kt`：`UnlockAnimView`（四角掃描框／翠綠打勾微彈解鎖動畫）、`AssistantWaveformView`（`LISTENING` / `SPEAKING` 多波段彩條波形）、`RecordingDotView`（錄音紅點脈動）。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 4`、`versionName = "0.3.5-phase3e"`。
    - `core/model/IslandActivity.kt`：新增 `ActivityType.RECORDING`（優先級 90，強調色 `#FF453A`）。
    - `core/bus/CoronaEventBus.kt`：新增 `UnlockAnimState`、`AssistantWaveState`、`systemRecordingActive`。
    - `core/data/IslandConfigStore.kt`：新增 `accentColorMode`、`customAccentColor`、`capsuleBorderGlowEnabled`、`mediaProgressStyle`、`idleTapBounceEnabled`、`unlockAnimEnabled`、`assistantWaveformEnabled`，並擴充 `islandLongPressAction` 支援 `VOICE_ASSISTANT`。
    - `island/ActivityParser.kt`：辨識三星語音錄製、Google Recorder 及其他進行中錄音通知，保留計時與動作按鍵。
    - `services/SystemEventReceiver.kt`：註冊 `Intent.ACTION_USER_PRESENT` 觸發 `UNLOCKED` 動畫。
    - `services/UnifiedAccessibilityService.kt`：監聽 `AudioRecordingCallback` / `AudioPlaybackCallback`（不搶佔麥克風）、長按啟動語音助理（含 `25s` 逾時與 `2.5s` 靜止收起）、生物辨識視窗防抖與逾時偵測。
    - `island/DynamicIslandView.kt`：修正通知展開排版（緊貼挖孔安全區、左 `36dp` 圓角圖示 + 右兩行排版與圓形關閉鈕）、統一 `makePillActionButton()` / `makeCircleIconButton()` / `makeCircleTextButton()` 半透明底圖與 Ripple/縮放微回饋、整合 `MediaWaveSeekBar`、背景輕量抽樣 `albumArt` 強調色與外框微光描邊、媒體收合右側獨立播放/暫停點擊、閒置點擊果凍回彈、`UNLOCK_ANIM` / `ASSISTANT_WAVE` 覆蓋態、`RecordingDotView` 與無通知系統錄音提示。
    - `ui/AppearanceTab.kt`、`ui/FeaturesTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增雙語設定介面（色彩來源與 8 色票、外框微光、進度條樣式、微互動與特效開關、長按 `VOICE_ASSISTANT` 選項）。
    - `docs/ARCHITECTURE.md`：補列 `MediaWaveSeekBar.kt`、`IslandEffectViews.kt`。

- [x] **Phase 3F（`0.3.6-phase3f`，`versionCode = 5`）**：
  - **新增檔案**：
    - `services/OutputSwitcherActivity.kt`：透明無轉場 Activity（API 34+ 使用 `overrideActivityTransition` 避開 deprecated），呼叫 `MediaRouter2.showSystemOutputSwitcher()`，失敗依序退回 `ACTION_VOLUME` → 浮動音量條。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 5`、`versionName = "0.3.6-phase3f"`。
    - `AndroidManifest.xml`：註冊 `OutputSwitcherActivity` 並新增 `QUERY_ALL_PACKAGES`（僅供側載自用列出無啟動圖示之系統套件如 `android`，**若上架 Google Play 須改用 `<queries>`**）。
    - `core/data/IslandConfigStore.kt`：新增 `mediaOutputMode`、`notifFilterMode`、`notifFilterPackages`、`notifFilterIncludeSystem`、`notifFilterProtectCritical`、`notifTapAnywhereToClose`、`notifTapCloseScope`、`notifSwipeUpCollapse`、`notifSwipeHorizontalDismiss`、`notifSwipeDismissFromSystem`、`compactSystemEventsEnabled`。
    - `core/bus/CoronaEventBus.kt`：`NotificationPayload` 新增 `isClearable`，並新增 `@Volatile var latestConfig: IslandConfig` 供 `UnifiedNotificationListener` 同步讀取過濾設定。
    - `island/MiniMediaStatusView.kt`：移除 `onDraw()` 內每幀 `Settings.Global.getFloat(...)` IPC 查詢，改用 `cachedAnimScale`。
    - `island/ActivityParser.kt`：新增 `parseWithActions()` 避免重複呼叫 `extractActions()`；收緊 `notification.when` 回退（排除 `< 5000ms` 建立時間戳與未帶 `EXTRA_SHOW_CHRONOMETER` 之系統時間）；`RemoteViews` 掃描明確跳過 `TextClock`、忽略佔位 `"00:00"` `Chronometer`；加入 `com.samsung.android.app.sharelive` 與 Quick Share 關鍵字及下載百分比正則回退；強化 `CoronaTimer` Log（`EXTRAS_CHRONO` / `RV_CHRONO` / `RV_TEXT` / `WHEN_FALLBACK` / `REJECTED`）。
    - `services/UnifiedNotificationListener.kt`：套用黑白名單與 `CALL`/`TIMER`/`RECORDING` 保護、放行具實質內容或按鈕之 `android`/USB 通知、新增 `CoronaNotifSkip` 診斷 Log、帶入 `sbn.isClearable`。
    - `services/UnifiedAccessibilityService.kt`：修正回覆輸入視窗旗標（清除 `FLAG_NOT_FOCUSABLE` / `FLAG_ALT_FOCUSABLE_IM` / `FLAG_LOCAL_FOCUS_MODE`、保留 `FLAG_NOT_TOUCH_MODAL`、設定 `SOFT_INPUT_STATE_ALWAYS_VISIBLE | SOFT_INPUT_ADJUST_PAN`）；新增 `wasKeyguardLockedAtBioStart` 防止 App 內生物辨識取消誤觸解鎖綠勾；同步更新 `CoronaEventBus.latestConfig`。
    - `island/DynamicIslandView.kt`：
      - `openSystemAudioOutputPanel()` 支援 `SAMSUNG_DIRECT` / `SYSTEM_SWITCHER` / `SAMSUNG_SHIZUKU` 三模式。
      - 回覆模式改用 `requestReplyKeyboard()`（最多 6 次 `50ms` 重試）+ `onWindowFocusChanged()` + `WindowInsetsControllerCompat` / `SHOW_IMPLICIT` + `CoronaIme` Log；回覆期間暫存新通知不中斷輸入。
      - 通知展開互動手勢獨立開關（`notifTapAnywhereToClose`、`notifTapCloseScope`、`notifSwipeUpCollapse`、`notifSwipeHorizontalDismiss` + 水平按鈕列觸控仲裁、`notifSwipeDismissFromSystem` + `isClearable` 檢查）。
      - 新增精簡三欄式 `compactToastRow` 與 `compactUnlockRow`（`compactSystemEventsEnabled`）。
      - `updateUnlockAnimState()` 排除 `DisplayMode.NOTIFICATION`；`bindMediaViews()` 無封面時重設 `dynamicAccentColor = #0A84FF`。
    - `ui/FeaturesTab.kt`、`ui/AppearanceTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增媒體輸出模式、App 通知過濾（含搜尋／系統 App 勾選 Dialog，使用 `PackageManager.GET_META_DATA`）、通知互動手勢與精簡系統事件膠囊設定。
    - `docs/ARCHITECTURE.md`：補列 `OutputSwitcherActivity.kt`。

- [x] **Phase 3G（`0.3.7-phase3g`，`versionCode = 6`）**：
  - `app/build.gradle.kts`：更新 `versionCode = 6`、`versionName = "0.3.7-phase3g"`。
  - `services/ShizukuBridge.kt`：拆清 `WRITE_SECURE_SETTINGS`（新增零副作用主動寫回測試 `verifyWriteSecureSettingsActive()`）與 `ShizukuStatus`（`NOT_INSTALLED` / `BINDER_DEAD` / `NOT_AUTHORIZED` / `AUTHORIZED` + `statusFlow`）；統一管理 Binder / 權限監聽並於各種結果與例外確實重設請求旗標，支援隨時重試授權與 `openShizukuApp()`。
  - `core/data/IslandConfigStore.kt`：新增 `mediaRightTapPlayPauseEnabled`（預設 `true`）與 `mediaBlurRadius`（預設 `48f`，範圍 `0..100`）。
  - `island/ActivityParser.kt`：於 `collectViews()` 明確跳過 `DateTimeView`、`TextClock` 與資源 ID 為 `time`/`header_time`/`when` 之 `TextView`；嚴格限制僅 `EXTRA_SHOW_CHRONOMETER == true` 時才採用 `notification.when`；`Chronometer.base` 嚴格使用 `elapsedRealtime` 時基；文字正則優先匹配 `HH:MM:SS` 並排除目前系統時刻與時刻語境；補齊 Quick Share 多套件（`sharelive`、`aware.service`、`allshare.service.fileshare`、`gms`）與四層進度回退（Extras / 文字 `%`·容量比·檔案數 / `ProgressBar` / 標題回退 `#0A84FF`）及 `CoronaQuickShare`、`CoronaTimer` 詳細 Log。
  - `services/UnifiedNotificationListener.kt`：將 Quick Share / 進度條 / 關鍵活動前置放行於 `IMPORTANCE_DEFAULT`、`FLAG_ONLY_ALERT_ONCE`、黑名單與 `(title, text)` 去重之前，確保進度更新即時 `upsertActivity()`。
  - `res/xml/accessibility_service_config.xml`、`services/SystemEventReceiver.kt`、`services/UnifiedAccessibilityService.kt`：啟用 `typeWindowStateChanged|typeWindowsChanged|typeViewClicked` 與 `canRetrieveWindowContent="true"`；監聽 `ACTION_SCREEN_OFF`；建立生物辨識防抖狀態機（`15s` 逾時、`400ms` 寬限期、鎖屏僅認 `ACTION_USER_PRESENT`/解鎖轉換、App 內偵測取消點擊不誤播綠勾、保護 `UNLOCKED` 停留 `1250ms`）與 `CoronaBiometric` Log。
  - `island/IslandEffectViews.kt`：`UnlockAnimView` 重構 `650ms` 兩段式 `UNLOCKED` 動畫（先取消並歸零 `progress`，`0..0.35` 翠綠圓底微彈、`0.35..1.0` 白色打勾），關閉動畫時直接繪製完整綠勾。
  - `island/DynamicIslandView.kt`：支援 `mediaRightTapPlayPauseEnabled` 切換與 `mediaBlurRadius` 即時模糊（`<= 1f` 設為 `null`）；確保 `compactUnlockRow` 清楚顯示 `22dp × 22dp` `UnlockAnimView` 綠勾；`updateUnlockAnimState()` 允許重新觸發 `UNLOCKED`。
  - `ui/FeaturesTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增雙列權限狀態（驗證 ADB 權限 / 透過 Shizuku 授權可重試 / 開啟 Shizuku / 重新整理狀態）、收合右側點擊播放開關與封面模糊程度滑桿。

## 驗證方式
- 執行 `.\gradlew.bat assembleDebug --no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx1024m -XX:+UseSerialGC -XX:TieredStopAtLevel=1" "-Pkotlin.compiler.execution.strategy=in-process"`（搭配 Android Studio JBR，避開 OpenJDK 25 C2 JIT 原生記憶體尖峰），`:app:assembleDebug` 成功完成（`BUILD SUCCESSFUL in 1m 36s`，已產出 APK）。
- 警告：僅既有 `IslandActivity.kt` 之 `@StringRes` annotation target 提示、`DynamicIslandView.kt` 第 2331 行 `ViewCompat.getWindowInsetsController` deprecation 提示，以及既有 AGP 9.0/10.0 deprecation 警告。
- 備註：Build 完成後 Gradle 在釋放前一次中斷殘留的 `.gradle` lock 時顯示 `Could not stop all services`，不影響 APK 產出；下次編譯前可先關閉殘留 Java 程序或正常執行即可。

## 下一步（實機驗證與進入 Phase 4）
1. 在 Galaxy A56 5G 實機驗證 Phase 3E：
   - 通知展開排版、圓角圖示、動作按鈕底圖與按壓回饋。
   - `MediaWaveSeekBar` 兩種風格（`WAVE` / `PILL`）拖曳與播放／暫停過渡、媒體收合右側點擊暫停／播放。
   - 動態封面取色、自選色票與膠囊外框微光描邊。
   - 閒置點擊回彈動畫、臉部／指紋掃描與 `ACTION_USER_PRESENT` 解鎖動畫（確認不打斷通話與回覆）。
   - 三星語音錄製 / Google Recorder 錄音紅點計時、長按膠囊叫出語音助理與 `LISTENING` / `SPEAKING` 波形切換。
2. 確認無誤後進入 **Phase 4**：單手扇形選單核心（`EdgeHandleView`、`PieMenuView`、`ActionRegistry`、`PiePauseTileService`）。

## 已知問題 / 待辦備忘
- Windows 開發機記憶體分頁檔偏小，若直接執行 `.\gradlew.bat assembleDebug` 發生 Kotlin daemon / Dex 記憶體不足（DOS error 1455），可加上 `--no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx768m" "-Pkotlin.compiler.execution.strategy=in-process"`。
- `EnergyRingView` 目前仍與動態島總開關（`islandEnabled`）及智慧避讓耦合。
```
