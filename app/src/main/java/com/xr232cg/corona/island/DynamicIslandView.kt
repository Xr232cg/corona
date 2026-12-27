package com.xr232cg.corona.island

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.MediaState
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandActivity
import com.xr232cg.corona.core.model.SystemEventToast
import java.util.Locale
import kotlin.math.abs

class DynamicIslandView(
    context: Context,
    private val onSizeChanged: (widthPx: Int, heightPx: Int, xDeltaPx: Int) -> Unit,
    private val onInputFocusChanged: (focusable: Boolean) -> Unit
) : LinearLayout(context) {

    companion object {
        private const val MEDIA_KEY = "__MEDIA__"
        private const val MEDIA_COLLAPSED_WIDTH_RATIO = 1.45f
        private const val MEDIA_COLLAPSED_MIN_EXTRA_DP = 56f
        private const val MEDIA_COLLAPSED_MIN_TOTAL_DP = 140f
        private const val MEDIA_COLLAPSED_MAX_SCREEN_RATIO = 0.65f
        private const val SPLIT_GAP_DP = 8f
    }

    private enum class DisplayMode {
        IDLE,
        MEDIA_COLLAPSED,
        MEDIA_EXPANDED,
        ACTIVITY_COLLAPSED,
        ACTIVITY_EXPANDED,
        NOTIFICATION,
        SYSTEM_TOAST
    }

    private sealed class QueueItem(val key: String, val priority: Int, val updatedAt: Long) {
        class Media(val state: MediaState) : QueueItem(MEDIA_KEY, ActivityType.MEDIA.priority, 0L)
        class Activity(val activity: IslandActivity) :
            QueueItem(activity.key, activity.type.priority, activity.updatedAt)
    }

    private var currentConfig = IslandConfig()
    private var mode = DisplayMode.IDLE
    private var mediaState = MediaState()
    private var ongoingActivities: List<IslandActivity> = emptyList()
    private var notificationPayload: NotificationPayload? = null
    private var activeToast: SystemEventToast? = null
    private var swappedSecondaryKey: String? = null
    private var primaryItem: QueueItem? = null
    private var secondaryItem: QueueItem? = null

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
            CoronaEventBus.dismissNotification(notificationPayload?.key)
        }
    }
    private val toastDismissRunnable = Runnable {
        activeToast?.let { CoronaEventBus.clearSystemToast(it.id) }
    }
    private val chronometerRunnable = object : Runnable {
        override fun run() {
            val act = (primaryItem as? QueueItem.Activity)?.activity
            if (act != null && act.chronometerBase > 0L &&
                (mode == DisplayMode.ACTIVITY_COLLAPSED || mode == DisplayMode.ACTIVITY_EXPANDED)
            ) {
                val formatted = ActivityParser.formatChronometer(act.chronometerBase, act.isCountDown)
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

    // --- Collapsed Media Views ---
    private val collapsedMediaRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(10f), 0)
        visibility = GONE
    }
    private val miniArtView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(6f).toFloat())
    }
    private val miniStatusText = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 11f
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }

    // --- Collapsed Activity Views ---
    private val collapsedActivityRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(10f), 0)
        visibility = GONE
    }
    private val activityMiniIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(6f).toFloat())
    }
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
        setPadding(dpToPx(16f), dpToPx(12f), dpToPx(16f), dpToPx(12f))
        visibility = GONE
    }
    private val mediaArtView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(10f).toFloat())
    }
    private val mediaTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val mediaArtistView = TextView(context).apply {
        setTextColor(Color.parseColor("#B3FFFFFF"))
        textSize = 12f
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val switchSessionBtn = makeTextButton("⇄") {
        CoronaEventBus.mediaControlDelegate?.switchSession(1)
    }
    private val audioOutputBtn = makeIconButton(android.R.drawable.ic_lock_silent_mode_off) {
        openSystemAudioOutputPanel()
    }.apply {
        setOnLongClickListener {
            showMusicVolumeSlider()
            true
        }
    }
    private val mediaSeekBar = SeekBar(context).apply {
        progressTintList = ColorStateList.valueOf(Color.WHITE)
        thumbTintList = ColorStateList.valueOf(Color.WHITE)
        progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#4DFFFFFF"))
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
        setTextColor(Color.parseColor("#99FFFFFF"))
        textSize = 11f
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        fontFeatureSettings = "tnum"
        minWidth = dpToPx(38f)
    }
    private val mediaDurationView = TextView(context).apply {
        setTextColor(Color.parseColor("#99FFFFFF"))
        textSize = 11f
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        fontFeatureSettings = "tnum"
        minWidth = dpToPx(38f)
    }
    private val playPauseBtn = makeIconButton(android.R.drawable.ic_media_play) {
        CoronaEventBus.mediaControlDelegate?.togglePlayPause()
    }

    // --- Expanded Activity Views ---
    private val activityExpandedLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(16f), dpToPx(12f), dpToPx(16f), dpToPx(12f))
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

    // --- System Event Toast Views ---
    private val systemToastLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(12f), 0, dpToPx(12f), 0)
        visibility = GONE
    }
    private val toastIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }
    private val toastTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 12f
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
        setPadding(dpToPx(16f), dpToPx(12f), dpToPx(16f), dpToPx(12f))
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
    private val notifBodyView = TextView(context).apply {
        setTextColor(Color.parseColor("#CCFFFFFF"))
        textSize = 12f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    private val notifActionsRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    private val replyBtn = makeTextButton("回覆") { enterReplyMode() }
    private val markReadBtn = makeTextButton("已讀") {
        val payload = notificationPayload ?: return@makeTextButton
        payload.markReadIntent?.let { ReplyHandler.triggerMarkRead(it) }
        CoronaEventBus.notificationActionDelegate?.dismissSystemNotification(payload.key)
        CoronaEventBus.dismissNotification(payload.key)
    }
    private val replyInputRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = GONE
    }
    private val replyEditText = EditText(context).apply {
        hint = "輸入回覆..."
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
    private val sendReplyBtn = makeTextButton("傳送") { submitReply() }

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
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            notifLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )

        val pillIconSize = dpToPx(20f)
        secondaryPillContainer.addView(
            secondaryIconView,
            FrameLayout.LayoutParams(pillIconSize, pillIconSize, Gravity.CENTER)
        )

        addView(mainCapsuleContainer, LayoutParams(currentMainWidthPx, currentHeightPx))
        val pillSize = dpToPx(currentConfig.heightDp)
        addView(secondaryPillContainer, LayoutParams(pillSize, pillSize).apply {
            marginStart = dpToPx(SPLIT_GAP_DP)
        })

        mainCapsuleContainer.setOnClickListener { handleRootClick() }
    }

    private fun buildCollapsedMediaRow() {
        val artSize = dpToPx(20f)
        collapsedMediaRow.addView(miniArtView, LayoutParams(artSize, artSize))
        collapsedMediaRow.addView(View(context), LayoutParams(0, 1, 1f))
        collapsedMediaRow.addView(miniStatusText, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    private fun buildCollapsedActivityRow() {
        val iconSize = dpToPx(18f)
        collapsedActivityRow.addView(activityMiniIconView, LayoutParams(iconSize, iconSize))
        collapsedActivityRow.addView(View(context), LayoutParams(0, 1, 1f))
        collapsedActivityRow.addView(activityBadgeView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    private fun buildMediaExpandedLayout() {
        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val artSize = dpToPx(44f)
        topRow.addView(mediaArtView, LayoutParams(artSize, artSize))

        val infoCol = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(10f), 0, dpToPx(8f), 0)
        }
        infoCol.addView(mediaTitleView)
        infoCol.addView(mediaArtistView)
        topRow.addView(infoCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topRow.addView(switchSessionBtn)
        val outputBtnSize = dpToPx(36f)
        topRow.addView(audioOutputBtn, LayoutParams(outputBtnSize, outputBtnSize))

        val seekRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpToPx(6f), 0, dpToPx(2f))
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
        }
        val prevBtn = makeIconButton(android.R.drawable.ic_media_previous) {
            CoronaEventBus.mediaControlDelegate?.skipToPrevious()
        }
        val nextBtn = makeIconButton(android.R.drawable.ic_media_next) {
            CoronaEventBus.mediaControlDelegate?.skipToNext()
        }
        val btnSize = dpToPx(40f)
        controlsRow.addView(prevBtn, LayoutParams(btnSize, btnSize))
        controlsRow.addView(playPauseBtn, LayoutParams(btnSize, btnSize).apply {
            marginStart = dpToPx(16f)
            marginEnd = dpToPx(16f)
        })
        controlsRow.addView(nextBtn, LayoutParams(btnSize, btnSize))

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
        val closeBtn = makeTextButton("✕") { dismissActiveNotificationPanel() }
        topRow.addView(closeBtn)

        notifLayout.addView(topRow)
        notifLayout.addView(
            notifBodyView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(4f)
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

    fun currentTotalWidthPxValue(): Int {
        return if (secondaryPillContainer.visibility == VISIBLE) {
            currentMainWidthPx + dpToPx(SPLIT_GAP_DP) + dpToPx(currentConfig.heightDp)
        } else {
            currentMainWidthPx
        }
    }

    fun currentHeightPxValue(): Int = currentHeightPx

    fun currentXDeltaPxValue(): Int {
        return if (secondaryPillContainer.visibility == VISIBLE) {
            (dpToPx(SPLIT_GAP_DP) + dpToPx(currentConfig.heightDp)) / 2
        } else {
            0
        }
    }

    fun applyConfig(config: IslandConfig, notifySizeChanged: Boolean = true) {
        val prevQuickReply = currentConfig.notificationQuickReplyEnabled
        val prevSplit = currentConfig.splitIslandEnabled
        val prevOngoing = currentConfig.ongoingActivitiesEnabled
        val prevMedia = currentConfig.mediaModuleEnabled
        currentConfig = config

        bgDrawable.cornerRadius = dpToPx(config.cornerRadiusDp).toFloat()
        mainCapsuleContainer.invalidateOutline()
        val pillSize = dpToPx(config.heightDp)
        secondaryBgDrawable.cornerRadius = pillSize / 2f
        (secondaryPillContainer.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = pillSize
            lp.height = pillSize
        }
        secondaryPillContainer.invalidateOutline()

        audioOutputBtn.visibility = if (config.mediaOutputButtonEnabled) VISIBLE else GONE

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
            prevMedia != config.mediaModuleEnabled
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

    fun forceIdleAndClose() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        mainHandler.removeCallbacks(toastDismissRunnable)
        mainHandler.removeCallbacks(chronometerRunnable)
        widthSpring.cancel()
        heightSpring.cancel()
        exitReplyMode(retransition = false)
        notificationPayload = null
        activeToast = null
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
        mainHandler.removeCallbacks(toastDismissRunnable)
        activeToast = toast
        if (toast == null) {
            if (mode == DisplayMode.SYSTEM_TOAST) {
                reconcileQueueAndDisplay(forceTransition = true)
            }
            return
        }
        if (mode == DisplayMode.NOTIFICATION) return

        toastIconView.setImageResource(toast.iconRes)
        toastIconView.setColorFilter(toast.accentColor)
        toastTitleView.text = toast.title
        if (toast.subtitle.isBlank()) {
            toastSubtitleView.visibility = GONE
        } else {
            toastSubtitleView.visibility = VISIBLE
            toastSubtitleView.text = toast.subtitle
        }
        transitionTo(DisplayMode.SYSTEM_TOAST)
        mainHandler.postDelayed(toastDismissRunnable, toast.durationMs)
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

        if (mode == DisplayMode.NOTIFICATION || mode == DisplayMode.SYSTEM_TOAST) return

        val nextMode = when (val primary = primaryItem) {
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
        CoronaEventBus.dismissNotification(notificationPayload?.key)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            when (mode) {
                DisplayMode.MEDIA_EXPANDED, DisplayMode.ACTIVITY_EXPANDED -> {
                    collapseExpandedPanel()
                    return true
                }
                DisplayMode.NOTIFICATION -> {
                    dismissActiveNotificationPanel()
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
            mode == DisplayMode.NOTIFICATION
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
                            if (mode == DisplayMode.NOTIFICATION) {
                                dismissActiveNotificationPanel()
                            } else {
                                collapseExpandedPanel()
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
            DisplayMode.MEDIA_EXPANDED -> collapseExpandedPanel()
            DisplayMode.ACTIVITY_COLLAPSED -> transitionTo(DisplayMode.ACTIVITY_EXPANDED)
            DisplayMode.ACTIVITY_EXPANDED -> {
                val intent = (primaryItem as? QueueItem.Activity)?.activity?.contentIntent
                if (intent != null) {
                    sendPendingIntent(intent)
                    collapseExpandedPanel()
                } else {
                    collapseExpandedPanel()
                }
            }
            DisplayMode.SYSTEM_TOAST -> {
                activeToast?.let { CoronaEventBus.clearSystemToast(it.id) }
            }
            DisplayMode.NOTIFICATION -> {
                val contentIntent = notificationPayload?.contentIntent
                if (contentIntent != null && !isReplying) {
                    sendPendingIntent(contentIntent)
                    dismissActiveNotificationPanel()
                }
            }
        }
    }

    private fun sendPendingIntent(pendingIntent: PendingIntent) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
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

    private fun bindSecondaryPill(item: QueueItem?) {
        when (item) {
            is QueueItem.Media -> {
                if (item.state.albumArt != null) {
                    secondaryIconView.clearColorFilter()
                    secondaryIconView.setImageBitmap(item.state.albumArt)
                } else {
                    secondaryIconView.setColorFilter(Color.WHITE)
                    secondaryIconView.setImageResource(android.R.drawable.ic_media_play)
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

        val badge = if (act.chronometerBase > 0L) {
            ActivityParser.formatChronometer(act.chronometerBase, act.isCountDown)
        } else {
            act.badgeText
        }
        activityBadgeView.text = badge
        activityBadgeView.setTextColor(act.accentColor)
        activityExpandedBadgeView.text = badge
        activityExpandedBadgeView.setTextColor(act.accentColor)

        activityExpandedTitleView.text = act.title
        if (act.subtitle.isBlank() || act.subtitle == act.title) {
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
            miniArtView.setImageResource(android.R.drawable.ic_media_play)
            mediaArtView.setImageResource(android.R.drawable.ic_media_play)
        }
        miniStatusText.text = if (state.isPlaying) "♫" else "❚❚"
        mediaTitleView.text = state.title.ifEmpty { "未知曲目" }
        mediaArtistView.text = state.artist.ifEmpty { state.packageName }
        switchSessionBtn.visibility = if (state.sessionCount > 1) VISIBLE else GONE
        playPauseBtn.setImageResource(
            if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )

        val maxDur = state.durationMs.coerceAtLeast(1L).toInt()
        if (!isSeeking) {
            mediaSeekBar.max = maxDur
            mediaSeekBar.progress = state.positionMs.coerceIn(0L, maxDur.toLong()).toInt()
            mediaElapsedView.text = formatMs(state.positionMs)
            mediaDurationView.text = formatMs(state.durationMs)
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
        val intent = Intent("com.android.systemui.action.OPEN_MEDIA_OUTPUT").apply {
            setPackage("com.android.systemui")
            if (pkg.isNotBlank()) putExtra("extra_cp_package", pkg)
            putExtra("extra_isOccluded", false)
            putExtra("extra_from", 60)
        }
        val sent = runCatching {
            context.sendBroadcast(intent)
            true
        }.getOrDefault(false)
        if (sent) return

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
            exitReplyMode(retransition = false)
            CoronaEventBus.dismissNotification(payload.key)
        }
    }

    private fun hideAllInnerLayouts() {
        collapsedMediaRow.visibility = GONE
        collapsedActivityRow.visibility = GONE
        mediaExpandedLayout.visibility = GONE
        activityExpandedLayout.visibility = GONE
        systemToastLayout.visibility = GONE
        notifLayout.visibility = GONE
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
            DisplayMode.MEDIA_EXPANDED -> mediaExpandedLayout.visibility = VISIBLE
            DisplayMode.ACTIVITY_COLLAPSED -> collapsedActivityRow.visibility = VISIBLE
            DisplayMode.ACTIVITY_EXPANDED -> activityExpandedLayout.visibility = VISIBLE
            DisplayMode.SYSTEM_TOAST -> systemToastLayout.visibility = VISIBLE
            DisplayMode.NOTIFICATION -> notifLayout.visibility = VISIBLE
        }

        updateSecondaryPillVisibility(nextMode)

        mainHandler.removeCallbacks(chronometerRunnable)
        val act = (primaryItem as? QueueItem.Activity)?.activity
        if (act != null && act.chronometerBase > 0L &&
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
            DisplayMode.MEDIA_COLLAPSED ->
                computeCollapsedMediaWidthPx() to dpToPx(currentConfig.heightDp)
            DisplayMode.ACTIVITY_COLLAPSED ->
                computeCollapsedMediaWidthPx() to dpToPx(currentConfig.heightDp)
            DisplayMode.SYSTEM_TOAST ->
                dpToPx(maxOf(currentConfig.widthDp + 84f, 224f)) to dpToPx(maxOf(currentConfig.heightDp, 36f))
            DisplayMode.MEDIA_EXPANDED -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(mediaExpandedLayout, w, minHeightDp = 124f, maxHeightDp = 210f)
            }
            DisplayMode.ACTIVITY_EXPANDED -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(activityExpandedLayout, w, minHeightDp = 72f, maxHeightDp = 160f)
            }
            DisplayMode.NOTIFICATION -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(notifLayout, w, minHeightDp = 64f, maxHeightDp = 240f)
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

    private fun computeCollapsedMediaWidthPx(): Int {
        val baseWidthDp = currentConfig.widthDp
        val dm = resources.displayMetrics
        val screenWidthDp = dm.widthPixels / dm.density
        val maxWidthDp = maxOf(baseWidthDp, screenWidthDp * MEDIA_COLLAPSED_MAX_SCREEN_RATIO)
        val scaledWidthDp = maxOf(
            baseWidthDp * MEDIA_COLLAPSED_WIDTH_RATIO,
            baseWidthDp + MEDIA_COLLAPSED_MIN_EXTRA_DP
        )
        val clampedWidthDp = scaledWidthDp.coerceIn(
            minOf(MEDIA_COLLAPSED_MIN_TOTAL_DP, maxWidthDp),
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
        onSizeChanged(currentTotalWidthPxValue(), currentHeightPx, currentXDeltaPxValue())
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

    private fun makeIconButton(resId: Int, onClick: () -> Unit): ImageButton =
        ImageButton(context).apply {
            setImageResource(resId)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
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
