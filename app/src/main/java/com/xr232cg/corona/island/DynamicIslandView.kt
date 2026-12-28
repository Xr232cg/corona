package com.xr232cg.corona.island

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.MediaState
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandActivity
import com.xr232cg.corona.core.model.SystemEventToast
import com.xr232cg.corona.services.ShizukuBridge
import java.util.Locale
import kotlin.math.abs

class DynamicIslandView(
    context: Context,
    private val onSizeChanged: (widthPx: Int, heightPx: Int, splitXOffsetPx: Int) -> Unit,
    private val onInputFocusChanged: (focusable: Boolean) -> Unit,
    private val onGlobalAction: (Int) -> Boolean = { false },
    private val onOverlayCoveringCutoutChanged: (Boolean) -> Unit = {}
) : LinearLayout(context) {

    companion object {
        private const val MEDIA_KEY = "__MEDIA__"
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
        QUICK_ACTIONS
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

    private var cutoutWidthPx: Int = dpToPx(36f)
    private var cutoutBottomPx: Int = dpToPx(38f)
    private var windowTopYPx: Int = dpToPx(currentConfig.offsetY)

    private var isReplying = false
    private var isSeeking = false
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var swipeTriggered = false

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
    private val mediaSeekBar = SeekBar(context).apply {
        progressDrawable = createThinSeekDrawable()
        thumb = createSeekThumbDrawable()
        splitTrack = false
        setPadding(dpToPx(6f), dpToPx(4f), dpToPx(6f), dpToPx(4f))
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    mediaElapsedView.text = formatMs(progress.toLong())
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isSeeking = true
            }
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isSeeking = false
                CoronaEventBus.mediaControlDelegate?.seekTo((seekBar?.progress ?: 0).toLong())
            }
        })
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
    private val switchSessionBtn = makeVectorButton(R.drawable.ic_corona_switch) {
        CoronaEventBus.mediaControlDelegate?.switchSession(1)
    }
    private val prevBtn = makeVectorButton(R.drawable.ic_corona_prev) {
        CoronaEventBus.mediaControlDelegate?.skipToPrevious()
    }
    private val playPauseBtn = makeVectorButton(R.drawable.ic_corona_play, circularBg = true) {
        CoronaEventBus.mediaControlDelegate?.togglePlayPause()
    }
    private val nextBtn = makeVectorButton(R.drawable.ic_corona_next) {
        CoronaEventBus.mediaControlDelegate?.skipToNext()
    }
    private val audioOutputBtn = makeVectorButton(R.drawable.ic_corona_output) {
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

    // --- Notification Views ---
    private val notifLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(16f), topSafeZoneHeightPx(), dpToPx(16f), dpToPx(12f))
        visibility = GONE
    }
    private val notifIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(6f).toFloat())
    }
    private val notifHeaderView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val notifCloseBtn = makeTextButton("✕") { dismissActiveNotificationPanel() }
    private val notifBodyView = TextView(context).apply {
        setTextColor(Color.parseColor("#CCFFFFFF"))
        textSize = 12f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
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
    private val replyBtn = makeTextButton(localizedContext.getString(R.string.island_reply)) { enterReplyMode() }
    private val markReadBtn = makeTextButton(localizedContext.getString(R.string.island_mark_read)) {
        val payload = notificationPayload ?: return@makeTextButton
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
            cornerRadius = dpToPx(12f).toFloat()
        }
        setPadding(dpToPx(12f), dpToPx(6f), dpToPx(12f), dpToPx(6f))
        setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitReply()
                true
            } else false
        }
    }
    private val sendReplyBtn = makeTextButton(localizedContext.getString(R.string.island_send)) { submitReply() }

    private val quickActionsView = IslandQuickActions(
        context = context,
        onGlobalAction = onGlobalAction,
        onBriefFocusAction = { block ->
            if (!isReplying) onInputFocusChanged(true)
            mainHandler.post {
                try {
                    block()
                } finally {
                    if (!isReplying) onInputFocusChanged(false)
                }
            }
        },
        onCloseRequested = {
            if (mode == DisplayMode.QUICK_ACTIONS) {
                collapseExpandedPanel()
            }
        }
    ).apply {
        setPadding(dpToPx(16f), topSafeZoneHeightPx(), dpToPx(16f), dpToPx(12f))
        visibility = GONE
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
        buildNotificationLayout()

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
            notifLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            quickActionsView,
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
        val rightWing = FrameLayout(context).apply {
            addView(
                miniMediaStatusView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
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
        val iconSize = dpToPx(36f)
        topRow.addView(activityExpandedIconView, LayoutParams(iconSize, iconSize))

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
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconSize = dpToPx(22f)
        topRow.addView(notifIconView, LayoutParams(iconSize, iconSize))
        topRow.addView(
            notifHeaderView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(8f)
            }
        )
        topRow.addView(notifCloseBtn)

        notifLayout.addView(topRow)
        notifLayout.addView(
            notifBodyView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(4f)
            }
        )
        notifLayout.addView(
            notifBigPictureView,
            LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(140f)).apply {
                topMargin = dpToPx(8f)
            }
        )
        notifActionsRow.addView(markReadBtn)
        notifActionsRow.addView(replyBtn)
        notifLayout.addView(
            notifActionsRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(6f)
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
                topMargin = dpToPx(8f)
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
        return maxOf(dpToPx(currentConfig.heightDp), cutoutRelBottom) + dpToPx(6f)
    }

    private fun collapsedCenterGapPx(): Int = cutoutWidthPx + dpToPx(12f)

    private fun secondaryPillSizePx(): Int = minOf(dpToPx(currentConfig.heightDp), dpToPx(32f))

    private fun applySafeZonePadding() {
        val topPad = topSafeZoneHeightPx()
        mediaExpandedLayout.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))
        activityExpandedLayout.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))
        systemToastLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(10f))
        notifLayout.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))
        quickActionsView.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))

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
        val prevOutputBtn = currentConfig.mediaOutputButtonEnabled
        val prevLang = currentConfig.appLanguage

        currentConfig = config
        if (prevLang != config.appLanguage) {
            localizedContext = CoronaLocale.localizedContext(context, config.appLanguage)
            refreshLocalizedTexts()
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
        if (prevBlur != config.mediaBlurBackgroundEnabled) {
            updateMediaBlurBackground()
        }

        if (!config.quickActionsEnabled && mode == DisplayMode.QUICK_ACTIONS) {
            collapseExpandedPanel()
            return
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
        quickActionsView.refreshLocalizedTexts(localizedContext)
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
        widthSpring.cancel()
        heightSpring.cancel()
        exitReplyMode(retransition = false)
        notificationPayload = null
        activeToast = null
        activeToastId = -1L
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

        mainHandler.removeCallbacks(autoDismissRunnable)
        if (payload == null) {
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
        bindNotificationViews(payload)
        transitionTo(DisplayMode.NOTIFICATION)
        mainHandler.postDelayed(autoDismissRunnable, notificationDurationMs())
    }

    private fun reconcileQueueAndDisplay(forceTransition: Boolean = false) {
        val list = mutableListOf<QueueItem>()
        if (currentConfig.ongoingActivitiesEnabled) {
            ongoingActivities.forEach { list.add(QueueItem.Activity(it)) }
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
            mode == DisplayMode.QUICK_ACTIONS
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
            DisplayMode.MEDIA_EXPANDED, DisplayMode.ACTIVITY_EXPANDED, DisplayMode.QUICK_ACTIONS ->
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

    private fun dismissActiveNotificationPanel() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        exitReplyMode(retransition = false)
        val key = notificationPayload?.key
        notificationPayload = null
        CoronaEventBus.dismissNotification(key)
        reconcileQueueAndDisplay(forceTransition = true)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            when (mode) {
                DisplayMode.MEDIA_EXPANDED, DisplayMode.ACTIVITY_EXPANDED, DisplayMode.QUICK_ACTIONS -> {
                    collapseExpandedPanel()
                    return true
                }
                DisplayMode.NOTIFICATION -> {
                    dismissActiveNotificationPanel()
                    return true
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
        if (mode == DisplayMode.MEDIA_EXPANDED ||
            mode == DisplayMode.ACTIVITY_EXPANDED ||
            mode == DisplayMode.QUICK_ACTIONS ||
            mode == DisplayMode.NOTIFICATION ||
            mode == DisplayMode.SYSTEM_TOAST
        ) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchDownX = event.rawX
                    touchDownY = event.rawY
                    swipeTriggered = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isSeeking && !swipeTriggered) {
                        val deltaX = event.rawX - touchDownX
                        val deltaY = event.rawY - touchDownY
                        if (deltaY < -dpToPx(24f) && abs(deltaY) > abs(deltaX) * 1.2f) {
                            swipeTriggered = true
                            when (mode) {
                                DisplayMode.NOTIFICATION -> dismissActiveNotificationPanel()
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
                    if (swipeTriggered) {
                        swipeTriggered = false
                        return true
                    }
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
            DisplayMode.IDLE -> Unit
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
            DisplayMode.NOTIFICATION -> {
                val contentIntent = notificationPayload?.contentIntent
                if (contentIntent != null && !isReplying) {
                    sendPendingIntent(contentIntent)
                    dismissActiveNotificationPanel()
                }
            }
            DisplayMode.QUICK_ACTIONS -> Unit
        }
    }

    private fun handleRootLongClick(): Boolean {
        if (!currentConfig.quickActionsEnabled) return false
        if (mode == DisplayMode.IDLE || mode == DisplayMode.MEDIA_COLLAPSED || mode == DisplayMode.ACTIVITY_COLLAPSED) {
            quickActionsView.onOpened()
            transitionTo(DisplayMode.QUICK_ACTIONS)
            return true
        }
        return false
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
        toastIconView.setImageResource(toast.iconRes)
        toastIconView.setColorFilter(toast.accentColor)
        toastTitleView.text = if (toast.titleRes != 0) {
            localizedContext.getString(toast.titleRes)
        } else {
            toast.titleText
        }
        val sub = if (toast.subtitleRes != 0) {
            localizedContext.getString(toast.subtitleRes)
        } else {
            toast.subtitleText
        }
        if (sub.isBlank()) {
            toastSubtitleView.visibility = GONE
        } else {
            toastSubtitleView.visibility = VISIBLE
            toastSubtitleView.text = sub
        }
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
    }

    private fun bindMediaViews(state: MediaState) {
        if (state.albumArt != null) {
            miniArtView.setImageBitmap(state.albumArt)
            mediaArtView.setImageBitmap(state.albumArt)
        } else {
            miniArtView.setImageResource(R.drawable.ic_corona_play)
            mediaArtView.setImageResource(R.drawable.ic_corona_play)
        }
        miniMediaStatusView.setStatus(state.isPlaying, state.isBuffering, Color.WHITE)
        mediaTitleView.text = state.title.ifEmpty { localizedContext.getString(R.string.island_unknown_track) }
        mediaArtistView.text = state.artist.ifEmpty { state.packageName }

        switchSessionBtn.visibility = if (state.sessionCount > 1) VISIBLE else INVISIBLE
        audioOutputBtn.visibility = if (currentConfig.mediaOutputButtonEnabled) VISIBLE else INVISIBLE
        playPauseBtn.setImageResource(
            if (state.isPlaying) R.drawable.ic_corona_pause else R.drawable.ic_corona_play
        )

        val maxDur = state.durationMs.coerceAtLeast(1L).toInt()
        if (!isSeeking) {
            mediaSeekBar.max = maxDur
            mediaSeekBar.progress = state.positionMs.coerceIn(0L, maxDur.toLong()).toInt()
            mediaElapsedView.text = formatMs(state.positionMs)
            mediaDurationView.text = formatMs(state.durationMs)
        }
        updateMediaBlurBackground()
    }

    private fun updateMediaBlurBackground() {
        val showBlur = mode == DisplayMode.MEDIA_EXPANDED &&
            currentConfig.mediaBlurBackgroundEnabled &&
            mediaState.albumArt != null
        if (showBlur) {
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

        val showReply = currentConfig.notificationQuickReplyEnabled && payload.replyAction != null
        val showMarkRead = currentConfig.notificationQuickReplyEnabled && payload.markReadIntent != null
        replyBtn.visibility = if (showReply) VISIBLE else GONE
        markReadBtn.visibility = if (showMarkRead) VISIBLE else GONE
        if (!isReplying) {
            notifActionsRow.visibility = if (showReply || showMarkRead) VISIBLE else GONE
        }
    }

    private fun enterReplyMode() {
        isReplying = true
        mainHandler.removeCallbacks(autoDismissRunnable)
        replyInputRow.visibility = VISIBLE
        notifActionsRow.visibility = GONE
        onInputFocusChanged(true)
        transitionTo(DisplayMode.NOTIFICATION)
        replyEditText.requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        replyEditText.post {
            imm.showSoftInput(replyEditText, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun exitReplyMode(retransition: Boolean = true) {
        if (!isReplying) return
        isReplying = false
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(replyEditText.windowToken, 0)
        replyEditText.setText("")
        replyInputRow.visibility = GONE
        val hasActions = replyBtn.visibility == VISIBLE || markReadBtn.visibility == VISIBLE
        notifActionsRow.visibility = if (hasActions) VISIBLE else GONE
        onInputFocusChanged(false)
        if (retransition && mode == DisplayMode.NOTIFICATION) {
            transitionTo(DisplayMode.NOTIFICATION)
        }
    }

    private fun openSystemAudioOutputPanel() {
        collapseExpandedPanel()
        val pkg = mediaState.packageName
        if (ShizukuBridge.isShizukuPermissionGranted()) {
            Thread {
                val ok = ShizukuBridge.launchMediaOutputViaShizuku(pkg)
                if (!ok) {
                    mainHandler.post { openVolumePanelOrSlider() }
                }
            }.start()
            return
        }
        openVolumePanelOrSlider()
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
        val payload = notificationPayload ?: return
        val action = payload.replyAction ?: return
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
        notifLayout.visibility = GONE
        quickActionsView.visibility = GONE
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
                systemToastLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.NOTIFICATION -> {
                notifLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.QUICK_ACTIONS -> {
                quickActionsView.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
        }

        val coveringCutout = nextMode == DisplayMode.MEDIA_EXPANDED ||
            nextMode == DisplayMode.ACTIVITY_EXPANDED ||
            nextMode == DisplayMode.SYSTEM_TOAST ||
            nextMode == DisplayMode.NOTIFICATION ||
            nextMode == DisplayMode.QUICK_ACTIONS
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
                val w = expandedWidthPx()
                w to measureContentHeightPx(systemToastLayout, w, minHeightDp = 64f, maxHeightDp = 120f)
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
            DisplayMode.QUICK_ACTIONS -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(quickActionsView, w, minHeightDp = 148f, maxHeightDp = 240f)
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        quickActionsView.release()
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

    private fun createThinSeekDrawable(): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(2f).toFloat()
            setColor(Color.parseColor("#4DFFFFFF"))
            setSize(-1, dpToPx(3f))
        }
    }

    private fun createSeekThumbDrawable(): GradientDrawable {
        val size = dpToPx(10f)
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
            setSize(size, size)
        }
    }

    private fun makeTextButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dpToPx(10f), dpToPx(4f), dpToPx(10f), dpToPx(4f))
            setOnClickListener { onClick() }
        }

    private fun makeVectorButton(
        resId: Int,
        circularBg: Boolean = false,
        onClick: () -> Unit
    ): ImageButton =
        ImageButton(context).apply {
            setImageResource(resId)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val outValue = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
            if (circularBg) {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#2EFFFFFF"))
                }
            } else {
                setBackgroundResource(outValue.resourceId)
            }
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
