package com.xr232cg.corona.island

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextClock
import android.widget.TextView
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

object ActivityParser {

    private const val TAG_TIMER = "CoronaTimer"
    private const val TAG_CALL = "CoronaCall"
    private const val TAG_QUICK_SHARE = "CoronaQuickShare"

    private val CLOCK_PACKAGES = setOf(
        "com.sec.android.app.clockpackage",
        "com.google.android.deskclock",
        "com.android.deskclock"
    )

    val VOIP_PACKAGES = setOf(
        "com.discord",
        "jp.naver.line.android",
        "com.instagram.android"
    )

    private val DELIVERY_PACKAGES = setOf(
        "com.ubercab.eats",
        "com.global.foodpanda.android",
        "com.foodpanda.android"
    )

    private val RECORDING_PACKAGES = setOf(
        "com.sec.android.app.voicenote",
        "com.google.android.apps.recorder"
    )

    private val RECORDING_KEYWORDS = listOf(
        "錄音", "recording", "voice recorder", "錄製中", "voice note", "sound recorder"
    )

    private val QUICK_SHARE_PACKAGES = setOf(
        "com.samsung.android.app.sharelive",
        "com.samsung.android.aware.service",
        "com.samsung.android.allshare.service.fileshare"
    )

    private val QUICK_SHARE_STRONG_KEYWORDS = listOf(
        "quick_share", "quick share", "快速分享", "nearby share", "鄰近分享", "file_share", "sharelive"
    )

    private val QUICK_SHARE_STATE_KEYWORDS = listOf(
        "waiting", "sending", "receiving", "等待", "傳送", "接收", "傳輸中", "傳送中", "接收中"
    )

    private val QUICK_SHARE_DONE_KEYWORDS = listOf(
        "sent", "received", "couldn't", "failed", "已傳送", "已接收", "無法", "失敗"
    )

    private val FILE_COUNT_CONTEXT_KEYWORDS = listOf(
        "file", "item", "photo", "video", "檔案", "項", "張", "個", "筆", "件", "of"
    )

    private val RESUME_ACTION_KEYWORDS = listOf("resume", "continue", "繼續", "start", "開始")
    private val PAUSE_ACTION_KEYWORDS = listOf("pause", "暫停")

    private val SKIPPED_TIME_RES_NAMES = setOf("time", "header_time", "when")

    private val stopwatchAnchors = HashMap<String, Long>()

    private val CALL_KEYWORDS = listOf(
        "通話中", "來電", "ongoing call", "calling", "in call",
        "語音", "視訊", "通話", "voice", "video call", "audio call",
        "connected", "ringing", "響鈴", "正在通話"
    )
    private val CALL_ACTION_KEYWORDS = listOf(
        "掛斷", "結束", "靜音", "接聽", "拒接",
        "hang up", "decline", "answer", "leave", "disconnect", "mute"
    )
    private val DELIVERY_KEYWORDS = listOf("外送", "送達", "取餐", "外送員", "delivering", "arriving")
    private val TIMER_KEYWORDS = listOf("計時器", "timer", "碼表", "stopwatch", "倒數", "鬧鐘", "alarm")
    private val PAUSED_KEYWORDS = listOf("暫停", "paused", "pause")
    private val CLOCK_TIME_GUARD_KEYWORDS = listOf(
        "鬧鐘", "alarm", "響起", "結束", "ends", "until", "am", "pm", "上午", "下午"
    )
    private val TIME_REGEX = Regex("""\b(\d{1,2}):(\d{2})(?::(\d{2}))?\b""")
    private val HMS_REGEX = Regex("""\b(\d{1,2}):(\d{2}):(\d{2})\b""")
    private val PERCENT_REGEX = Regex("""\b(\d{1,3})\s*%""")
    private val FILE_COUNT_REGEX = Regex("""\b(\d{1,4})\s*/\s*(\d{1,4})\b""")
    private val SIZE_RATIO_REGEX = Regex(
        """(\d+(?:\.\d+)?)\s*(b|kb|mb|gb)\s*/\s*(\d+(?:\.\d+)?)\s*(b|kb|mb|gb)""",
        RegexOption.IGNORE_CASE
    )

    private data class ProgressTriple(
        val progress: Int,
        val max: Int,
        val indeterminate: Boolean,
        val source: String
    )

    private data class TimerParseResult(
        val targetEpochMs: Long = 0L,
        val isCountDown: Boolean = false,
        val isPaused: Boolean = false,
        val displayTimeText: String = "",
        val source: String = "REJECTED",
        val rawChronoBase: Long = 0L,
        val skippedTextClocks: Int = 0
    )

    data class ParseWithActionsResult(
        val activity: IslandActivity?,
        val actions: List<IslandAction>
    )

    private data class RemoteViewsCandidate(
        val label: String,
        val rv: android.widget.RemoteViews
    )

    fun isQuickShareCandidate(
        pkg: String,
        channelId: String,
        title: String,
        text: String,
        subText: String
    ): Boolean {
        if (pkg in QUICK_SHARE_PACKAGES) return true
        val combinedLower = "$channelId $title $text $subText".lowercase(Locale.ROOT)
        if (pkg == "com.google.android.gms") {
            return QUICK_SHARE_STRONG_KEYWORDS.any { combinedLower.contains(it) } ||
                (combinedLower.contains("nearby") && combinedLower.contains("share"))
        }
        return QUICK_SHARE_STRONG_KEYWORDS.any { combinedLower.contains(it) }
    }

    fun isQuickShareDoneOrFailed(notification: Notification, title: String, text: String): Boolean {
        val flags = notification.flags
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isAutoCancel = (flags and Notification.FLAG_AUTO_CANCEL) != 0
        val combinedLower = "$title $text".lowercase(Locale.ROOT)
        if (!isOngoing && isAutoCancel) return true
        if (!isOngoing && QUICK_SHARE_DONE_KEYWORDS.any { combinedLower.contains(it) }) return true
        return false
    }

    fun removeStopwatchAnchor(key: String) {
        stopwatchAnchors.remove(key)
    }

    fun isScreenshotCandidate(sbn: StatusBarNotification, title: String, text: String): Boolean {
        val flags = sbn.notification?.flags ?: 0
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        val pkg = sbn.packageName.orEmpty()
        if (pkg == "com.samsung.android.app.smartcapture") return true
        if (pkg == "com.android.systemui") {
            val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sbn.notification?.channelId.orEmpty()
            } else ""
            val tag = sbn.tag.orEmpty()
            val combined = "$channelId $tag $title $text".lowercase(Locale.ROOT)
            return combined.contains("screenshot") ||
                combined.contains("截圖") ||
                combined.contains("螢幕擷取")
        }
        return false
    }

    fun extractActions(context: Context, notification: Notification, pkg: String): List<IslandAction> {
        val rawActions = notification.actions ?: return emptyList()
        val pkgContext = runCatching {
            context.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.getOrDefault(context)

        return rawActions.mapNotNull { action ->
            val pendingIntent = action.actionIntent ?: return@mapNotNull null
            val iconBitmap = runCatching {
                val drawable = action.getIcon()?.loadDrawable(pkgContext)
                    ?: action.getIcon()?.loadDrawable(context)
                drawable?.let { d ->
                    val size = 48
                    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    d.setBounds(0, 0, size, size)
                    d.draw(canvas)
                    bmp
                }
            }.getOrNull()

            val semantic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                action.semanticAction
            } else 0
            val contextual = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                action.isContextual
            } else false
            val authReq = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                action.isAuthenticationRequired
            } else false

            IslandAction(
                title = action.title?.toString()?.trim().orEmpty(),
                icon = iconBitmap,
                actionIntent = pendingIntent,
                remoteInput = action.remoteInputs?.firstOrNull(),
                semanticAction = semantic,
                isContextual = contextual,
                isAuthenticationRequired = authReq
            )
        }
    }

    fun parse(context: Context, sbn: StatusBarNotification): IslandActivity? =
        parseWithActions(context, sbn).activity

    fun parseWithActions(context: Context, sbn: StatusBarNotification): ParseWithActionsResult {
        val notification = sbn.notification ?: return ParseWithActionsResult(null, emptyList())
        val flags = notification.flags
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return ParseWithActionsResult(null, emptyList())

        val extras = notification.extras ?: return ParseWithActionsResult(null, emptyList())
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return ParseWithActionsResult(null, emptyList())

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val text = bigText.ifEmpty { normalText }
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.trim().orEmpty()
        val pkg = sbn.packageName.orEmpty()

        val actions = extractActions(context, notification, pkg)
        if (isScreenshotCandidate(sbn, title, text)) return ParseWithActionsResult(null, actions)

        val usesChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val isCountDownExtra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        } else {
            false
        }
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else ""
        val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()

        val isQuickSharePkgOrText = isQuickShareCandidate(pkg, channelId, title, text, subText)
        val isQuickShareDone = isQuickSharePkgOrText && isQuickShareDoneOrFailed(notification, title, text)
        val isOngoingEvent = (flags and Notification.FLAG_ONGOING_EVENT) != 0
        var progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        var progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        var indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        var progressSource = if (progressMax > 0 || indeterminate) "EXTRAS" else "NONE"

        if (progressMax <= 0 && !indeterminate && !isQuickShareDone) {
            val textProgress = parseProgressFromText("$title $text $subText $infoText")
            if (textProgress != null) {
                progress = textProgress.progress
                progressMax = textProgress.max
                indeterminate = textProgress.indeterminate
                progressSource = textProgress.source
            }
        }
        var qsRvLog = ""
        if (progressMax <= 0 && !indeterminate && isQuickSharePkgOrText && !isQuickShareDone) {
            val (rvProgress, rvDetail) = parseProgressFromRemoteViews(context, notification, pkg)
            qsRvLog = rvDetail
            if (rvProgress != null) {
                progress = rvProgress.progress
                progressMax = rvProgress.max
                indeterminate = rvProgress.indeterminate
                progressSource = rvProgress.source
            }
        }

        // For active Quick Share ongoing notifications without explicit progress, show indeterminate bar
        val qsCombinedLower = "$title $text $subText".lowercase(Locale.ROOT)
        if (isQuickSharePkgOrText && isOngoingEvent && !isQuickShareDone && progressMax <= 0 && !indeterminate &&
            (pkg in QUICK_SHARE_PACKAGES || QUICK_SHARE_STATE_KEYWORDS.any { qsCombinedLower.contains(it) })
        ) {
            indeterminate = true
            progressSource = "QS_ONGOING_INDET"
        }

        if (isQuickSharePkgOrText) {
            @Suppress("DEPRECATION")
            val hasCV = notification.contentView != null
            @Suppress("DEPRECATION")
            val hasBigCV = notification.bigContentView != null
            @Suppress("DEPRECATION")
            val hasHeadsUpCV = notification.headsUpContentView != null
            Log.d(
                TAG_QUICK_SHARE,
                "key=${sbn.key} pkg=$pkg ch=$channelId flags=$flags done=$isQuickShareDone " +
                    "prog=$progress/$progressMax indet=$indeterminate src=$progressSource " +
                    "hasCV=$hasCV hasBigCV=$hasBigCV hasHeadsUpCV=$hasHeadsUpCV " +
                    "title='$title' text='$text' sub='$subText' $qsRvLog"
            )
        }

        val isOngoingOrFgs = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0

        if (pkg in VOIP_PACKAGES && isOngoingOrFgs) {
            val actionTitles = actions.map { it.title }
            Log.d(
                TAG_CALL,
                "pkg=$pkg ch=$channelId cat=${notification.category} template='$template' " +
                    "flags=$flags showChrono=$usesChronometer when=${notification.`when`} " +
                    "title='$title' text='$text' actions=$actionTitles"
            )
        }

        val type = classifyType(
            notification = notification,
            pkg = pkg,
            channelId = channelId,
            title = title,
            text = text,
            subText = subText,
            usesChronometer = usesChronometer,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            template = template,
            actions = actions
        ) ?: return ParseWithActionsResult(null, actions)

        val timerResult = if (type == ActivityType.TIMER || type == ActivityType.CALL || type == ActivityType.RECORDING) {
            resolveTimerOrCallTiming(
                context = context,
                sbnKey = sbn.key,
                notification = notification,
                type = type,
                pkg = pkg,
                channelId = channelId,
                postTime = sbn.postTime,
                usesChronometer = usesChronometer,
                isCountDownExtra = isCountDownExtra,
                title = title,
                text = text,
                subText = subText,
                actions = actions
            )
        } else {
            TimerParseResult()
        }

        val icon = loadSmallIconBitmap(context, notification, pkg)
        val (badgeText, badgeResId) = buildBadge(
            type = type,
            title = title,
            text = text,
            subText = subText,
            timer = timerResult,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate
        )

        val resolvedTitle = when {
            title.isNotBlank() -> title
            isQuickSharePkgOrText -> subText.ifBlank { bigText.ifBlank { "Quick Share" } }
            else -> title
        }
        val titleResId = if (resolvedTitle.isEmpty()) ActivityType.defaultTitleRes(type) else 0
        val accentColor = if (isQuickSharePkgOrText && type == ActivityType.DOWNLOAD) {
            android.graphics.Color.parseColor("#0A84FF")
        } else {
            ActivityType.defaultAccentColor(type)
        }

        val activity = IslandActivity(
            key = sbn.key,
            packageName = pkg,
            type = type,
            title = resolvedTitle,
            titleResId = titleResId,
            subtitle = text.ifEmpty { subText },
            badgeText = badgeText,
            badgeResId = badgeResId,
            icon = icon,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            chronometerTargetEpochMs = timerResult.targetEpochMs,
            isCountDown = timerResult.isCountDown,
            isPaused = timerResult.isPaused,
            displayTimeText = timerResult.displayTimeText,
            accentColor = accentColor,
            contentIntent = notification.contentIntent,
            actions = actions,
            updatedAt = System.currentTimeMillis()
        )
        return ParseWithActionsResult(activity, actions)
    }

    private fun classifyType(
        notification: Notification,
        pkg: String,
        channelId: String,
        title: String,
        text: String,
        subText: String,
        usesChronometer: Boolean,
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean,
        template: String,
        actions: List<IslandAction>
    ): ActivityType? {
        val category = notification.category
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isFgs = (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        val isOngoingOrFgs = isOngoing || isFgs
        val combinedLower = "$channelId $title $text $subText".lowercase(Locale.ROOT)
        val hasCallSemanticAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            actions.any { it.semanticAction == Notification.Action.SEMANTIC_ACTION_CALL }
        } else false
        val hasCallActionKeyword = actions.any { act ->
            val t = act.title.lowercase(Locale.ROOT)
            CALL_ACTION_KEYWORDS.any { t.contains(it) }
        }

        // 1. 通話（含 Discord / LINE / Instagram VoIP 通話）
        if (category == Notification.CATEGORY_CALL ||
            template.contains("CallStyle", ignoreCase = true) ||
            hasCallSemanticAction ||
            (pkg in VOIP_PACKAGES && isOngoingOrFgs &&
                (CALL_KEYWORDS.any { combinedLower.contains(it) } || hasCallActionKeyword)) ||
            (usesChronometer && CALL_KEYWORDS.any { combinedLower.contains(it) })
        ) {
            return ActivityType.CALL
        }

        // 1.5 錄音狀態（三星語音錄製 / Google Recorder / 其他錄音 App）
        if (isOngoingOrFgs && (
                pkg in RECORDING_PACKAGES ||
                    RECORDING_KEYWORDS.any { combinedLower.contains(it) }
                ) &&
            !combinedLower.contains("已儲存") && !combinedLower.contains("saved")
        ) {
            return ActivityType.RECORDING
        }

        // 2. 計時器 / 碼表 / 鬧鐘
        if (category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_STOPWATCH ||
            (pkg in CLOCK_PACKAGES && (isOngoingOrFgs || usesChronometer || TIMER_KEYWORDS.any { combinedLower.contains(it) })) ||
            (usesChronometer && isOngoing)
        ) {
            return ActivityType.TIMER
        }

        // 3. 導航
        if (category == Notification.CATEGORY_NAVIGATION ||
            (pkg == "com.google.android.apps.maps" && isOngoing)
        ) {
            return ActivityType.NAVIGATION
        }

        // 4. 外送進度
        val hasProgress = (progressMax > 0 && progress in 0 until progressMax) || indeterminate
        if ((pkg in DELIVERY_PACKAGES && (isOngoing || hasProgress)) ||
            ((isOngoing || hasProgress) && DELIVERY_KEYWORDS.any { combinedLower.contains(it) })
        ) {
            return ActivityType.DELIVERY
        }

        // 5. Quick Share / 下載 / 傳輸進度
        val isQuickShare = isQuickShareCandidate(pkg, channelId, title, text, subText)
        if (hasProgress || (isOngoingOrFgs && isQuickShare) || (isQuickShare && progressMax > 0)) {
            return ActivityType.DOWNLOAD
        }

        return null
    }

    private fun resolveTimerOrCallTiming(
        context: Context,
        sbnKey: String,
        notification: Notification,
        type: ActivityType,
        pkg: String,
        channelId: String,
        postTime: Long,
        usesChronometer: Boolean,
        isCountDownExtra: Boolean,
        title: String,
        text: String,
        subText: String,
        actions: List<IslandAction>
    ): TimerParseResult {
        val combined = "$channelId $title $text $subText".lowercase(Locale.ROOT)
        val isPausedText = PAUSED_KEYWORDS.any { combined.contains(it) }
        val actionTitles = actions.map { it.title }
        val actionTitlesLower = actionTitles.map { it.lowercase(Locale.ROOT) }
        val actionHasResume = actionTitlesLower.any { t -> RESUME_ACTION_KEYWORDS.any { t.contains(it) } }
        val actionHasPause = actionTitlesLower.any { t -> PAUSE_ACTION_KEYWORDS.any { t.contains(it) } }
        val initialPaused = when {
            actionHasPause -> false
            actionHasResume -> true
            else -> isPausedText
        }

        val now = System.currentTimeMillis()
        val isClockPkg = pkg in CLOCK_PACKAGES
        val isAlarmCategory = notification.category == Notification.CATEGORY_ALARM
        val isStopwatch = notification.category == Notification.CATEGORY_STOPWATCH ||
            combined.contains("stopwatch") || combined.contains("碼表")
        val inferredCountDown = type == ActivityType.TIMER && !isAlarmCategory && !isStopwatch && (
            isCountDownExtra ||
                combined.contains("計時器") ||
                combined.contains("timer") ||
                combined.contains("倒數")
            )

        val whenMatchesPostTime = notification.`when` > 0L && postTime > 0L &&
            abs(notification.`when` - postTime) <= 1500L

        var targetEpochMs = 0L
        var source = "REJECTED"
        var rawChronoBase = 0L
        var skippedTextClocks = 0
        var rvTextsLog: List<String> = emptyList()

        // Standard Extras only when EXTRA_SHOW_CHRONOMETER == true
        if (usesChronometer && notification.`when` > 0L) {
            if (isCountDownExtra) {
                if (notification.`when` > now - 60_000L && !whenMatchesPostTime) {
                    targetEpochMs = notification.`when`
                    source = "EXTRAS_CHRONO"
                }
            } else {
                targetEpochMs = notification.`when`
                source = "EXTRAS_CHRONO"
            }
        }

        var isCountDown = inferredCountDown
        var isPaused = initialPaused
        var displayTimeText = ""

        val needsRemoteFallback = isClockPkg && (
            targetEpochMs == 0L ||
                (isCountDown && targetEpochMs <= now) ||
                whenMatchesPostTime ||
                isPaused
            )

        if (needsRemoteFallback || ((type == ActivityType.CALL || type == ActivityType.RECORDING) && targetEpochMs == 0L)) {
            val (rvResult, rvTexts) = parseFromRemoteViews(
                context = context,
                notification = notification,
                pkg = pkg,
                defaultCountDown = isCountDown,
                isStopwatch = isStopwatch,
                actionPausedOverride = when {
                    actionHasPause -> false
                    actionHasResume -> true
                    else -> null
                },
                logActions = isClockPkg && actions.isEmpty()
            )
            rvTextsLog = rvTexts
            if (rvResult != null) {
                skippedTextClocks += rvResult.skippedTextClocks
                if (rvResult.rawChronoBase > 0L) rawChronoBase = rvResult.rawChronoBase
                if (rvResult.targetEpochMs > 0L) {
                    targetEpochMs = rvResult.targetEpochMs
                    source = rvResult.source
                } else if (rvResult.displayTimeText.isNotBlank() && source == "REJECTED") {
                    source = rvResult.source
                }
                if (rvResult.displayTimeText.isNotBlank()) displayTimeText = rvResult.displayTimeText
                isCountDown = rvResult.isCountDown || isCountDown
                isPaused = when {
                    actionHasPause -> false
                    actionHasResume -> true
                    else -> rvResult.isPaused || isPaused
                }
            }
        }

        val isClockTimeGuarded = isAlarmCategory ||
            CLOCK_TIME_GUARD_KEYWORDS.any { combined.contains(it) }

        if (displayTimeText.isBlank() && !isClockTimeGuarded && (targetEpochMs == 0L || isPaused)) {
            val match = findSafeTimerTextMatch("$title $text $subText", isPaused = isPaused, allowZero = isStopwatch)
            if (match != null) {
                val parsedMs = parseMatchedDurationMs(match)
                displayTimeText = match.value
                source = "RV_TEXT"
                if (!isPaused && isCountDown && parsedMs > 0L) {
                    targetEpochMs = now + parsedMs
                }
            }
        }

        // Synthesize elapsed-time anchor for running stopwatch (count-up) from RV_TEXT
        if (!isCountDown && source == "RV_TEXT") {
            if (isPaused) {
                targetEpochMs = 0L
                stopwatchAnchors.remove(sbnKey)
            } else if (targetEpochMs == 0L && displayTimeText.isNotBlank()) {
                val parsedMs = parseTimeStringToMs(displayTimeText)
                if (parsedMs >= 0L) {
                    val candidateTarget = now - parsedMs
                    val prevAnchor = stopwatchAnchors[sbnKey]
                    targetEpochMs = if (prevAnchor != null && abs(candidateTarget - prevAnchor) < 1500L) {
                        prevAnchor
                    } else {
                        stopwatchAnchors[sbnKey] = candidateTarget
                        candidateTarget
                    }
                }
            }
        } else if (isPaused) {
            stopwatchAnchors.remove(sbnKey)
            targetEpochMs = 0L
        }

        // 倒數超時防呆：clamp 至 now 並顯示 00:00
        if (isCountDown && targetEpochMs > 0L && targetEpochMs <= now) {
            targetEpochMs = now
            displayTimeText = "00:00"
        }

        if (isClockPkg) {
            val elapsedNow = SystemClock.elapsedRealtime()
            val elapsedSec = if (targetEpochMs > 0L && !isCountDown) {
                ((now - targetEpochMs).coerceAtLeast(0L) / 1000L)
            } else {
                0L
            }
            val remainingSec = if (targetEpochMs > 0L && isCountDown) {
                ((targetEpochMs - now).coerceAtLeast(0L) / 1000L)
            } else {
                0L
            }
            Log.d(
                TAG_TIMER,
                "pkg=$pkg ch=$channelId source=$source showChrono=$usesChronometer isCountDown=$isCountDown " +
                    "postTime=$postTime notifWhen=${notification.`when`} nowEpoch=$now elapsedNow=$elapsedNow " +
                    "rawChronoBase=$rawChronoBase targetEpoch=$targetEpochMs elapsedSec=$elapsedSec remainingSec=$remainingSec " +
                    "skippedClockNodes=$skippedTextClocks isPaused=$isPaused disp='$displayTimeText' " +
                    "actions=$actionTitles rvTexts=$rvTextsLog"
            )
        }

        return TimerParseResult(
            targetEpochMs = targetEpochMs,
            isCountDown = isCountDown,
            isPaused = isPaused,
            displayTimeText = displayTimeText,
            source = source,
            rawChronoBase = rawChronoBase,
            skippedTextClocks = skippedTextClocks
        )
    }

    @Suppress("DEPRECATION")
    private fun parseFromRemoteViews(
        context: Context,
        notification: Notification,
        pkg: String,
        defaultCountDown: Boolean,
        isStopwatch: Boolean,
        actionPausedOverride: Boolean?,
        logActions: Boolean
    ): Pair<TimerParseResult?, List<String>> {
        val pkgContext = runCatching {
            context.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.onFailure {
            Log.w(TAG_TIMER, "createPackageContext failed for pkg=$pkg", it)
        }.getOrDefault(context)

        val candidates = mutableListOf<RemoteViewsCandidate>()
        notification.bigContentView?.let { candidates.add(RemoteViewsCandidate("bigContentView", it)) }
        notification.contentView?.let { candidates.add(RemoteViewsCandidate("contentView", it)) }
        notification.headsUpContentView?.let { candidates.add(RemoteViewsCandidate("headsUpContentView", it)) }

        if (candidates.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                val builder = Notification.Builder.recoverBuilder(pkgContext, notification)
                builder.createBigContentView()?.let { candidates.add(RemoteViewsCandidate("recoveredBig", it)) }
                builder.createContentView()?.let { candidates.add(RemoteViewsCandidate("recoveredContent", it)) }
                builder.createHeadsUpContentView()?.let { candidates.add(RemoteViewsCandidate("recoveredHeadsUp", it)) }
            }.onFailure {
                Log.w(TAG_TIMER, "recoverBuilder failed for pkg=$pkg", it)
            }
        }

        if (candidates.isEmpty()) return null to emptyList()

        val isClockTimeGuarded = notification.category == Notification.CATEGORY_ALARM
        var bestTextCandidate: TimerParseResult? = null
        val collectedVisibleTexts = mutableListOf<String>()

        for (candidate in candidates) {
            val result = runCatching {
                val host = FrameLayout(pkgContext)
                val inflated = try {
                    candidate.rv.apply(pkgContext, host)
                } catch (e: Throwable) {
                    Log.w(TAG_TIMER, "rv.apply with pkgContext failed (${candidate.label}), fallback to base context", e)
                    candidate.rv.apply(context, FrameLayout(context))
                }

                val chronos = mutableListOf<Chronometer>()
                val visibleTexts = mutableListOf<String>()
                val hiddenTexts = mutableListOf<String>()
                val rvButtonLabels = mutableListOf<String>()
                val skippedCount = intArrayOf(0)
                val nodeLogs = mutableListOf<String>()
                collectViews(inflated, chronos, visibleTexts, hiddenTexts, rvButtonLabels, skippedCount, nodeLogs)
                val skippedTextClocks = skippedCount[0]
                if (collectedVisibleTexts.isEmpty() && visibleTexts.isNotEmpty()) {
                    collectedVisibleTexts.addAll(visibleTexts)
                }

                Log.d(
                    TAG_TIMER,
                    "RV[${candidate.label}] nodes=$nodeLogs skippedClockNodes=$skippedTextClocks"
                )
                if (logActions && rvButtonLabels.isNotEmpty()) {
                    Log.d(TAG_TIMER, "RV[${candidate.label}] buttons=$rvButtonLabels")
                }

                val now = System.currentTimeMillis()
                val elapsedNow = SystemClock.elapsedRealtime()
                val hasPositiveTimeText = visibleTexts.any { t ->
                    findSafeTimerTextMatch(t, isPaused = false, allowZero = false) != null
                }

                // 優先掃描所有 Chronometer，不提早中斷，偏好 VISIBLE 且有效的正數時間
                var bestChrono: TimerParseResult? = null
                for (c in chronos) {
                    val isVisible = c.visibility == View.VISIBLE
                    val baseElapsed = c.base
                    val countDown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        c.isCountDown
                    } else {
                        defaultCountDown
                    }
                    val diffMs = baseElapsed - elapsedNow
                    val epochMs = now + diffMs
                    val textStr = c.text?.toString().orEmpty()
                    if (!isVisible) continue
                    if (baseElapsed <= 0L) continue
                    if (countDown && diffMs <= -60_000L) continue
                    if (textStr == "00:00" && hasPositiveTimeText) continue
                    val candidateRes = TimerParseResult(
                        targetEpochMs = epochMs,
                        isCountDown = countDown,
                        isPaused = false,
                        displayTimeText = if (textStr == "00:00") "" else textStr,
                        source = "RV_CHRONO",
                        rawChronoBase = baseElapsed,
                        skippedTextClocks = skippedTextClocks
                    )
                    if (textStr != "00:00") {
                        return@runCatching candidateRes
                    }
                    if (bestChrono == null) {
                        bestChrono = candidateRes
                    }
                }
                if (bestChrono != null) return@runCatching bestChrono

                // 次之掃描可見 TextView 中的時間格式（已跳過 TextClock / DateTimeView / time resId）
                val joinedLower = visibleTexts.joinToString(" ").lowercase(Locale.ROOT)
                val paused = actionPausedOverride ?: PAUSED_KEYWORDS.any { joinedLower.contains(it) }
                val guarded = isClockTimeGuarded || CLOCK_TIME_GUARD_KEYWORDS.any { joinedLower.contains(it) }
                for (t in visibleTexts) {
                    val match = findSafeTimerTextMatch(t, isPaused = paused, allowZero = isStopwatch)
                    if (match != null) {
                        val parsedMs = parseMatchedDurationMs(match)
                        val target = when {
                            guarded || paused -> 0L
                            defaultCountDown && parsedMs > 0L -> now + parsedMs
                            !defaultCountDown && isStopwatch && parsedMs >= 0L -> now - parsedMs
                            else -> 0L
                        }
                        val textRes = TimerParseResult(
                            targetEpochMs = target,
                            isCountDown = defaultCountDown,
                            isPaused = paused,
                            displayTimeText = match.value,
                            source = "RV_TEXT",
                            skippedTextClocks = skippedTextClocks
                        )
                        if (target > 0L) {
                            return@runCatching textRes
                        }
                        if (bestTextCandidate == null) {
                            bestTextCandidate = textRes
                        }
                    }
                }
                if (skippedTextClocks > 0 && bestTextCandidate == null) {
                    TimerParseResult(source = "REJECTED", skippedTextClocks = skippedTextClocks)
                } else {
                    null
                }
            }.onFailure {
                Log.w(TAG_TIMER, "RV[${candidate.label}] RemoteViews parse failed", it)
            }.getOrNull()

            if (result != null) return result to collectedVisibleTexts
        }
        return bestTextCandidate to collectedVisibleTexts
    }

    private fun isAllZeroTime(timeStr: String): Boolean {
        return timeStr.isNotBlank() && timeStr.all { it == '0' || it == ':' }
    }

    private fun parseTimeStringToMs(timeStr: String): Long {
        val parts = timeStr.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> ((parts[0] * 3600L) + (parts[1] * 60L) + parts[2]) * 1000L
            2 -> ((parts[0] * 60L) + parts[1]) * 1000L
            else -> -1L
        }
    }

    private fun findSafeTimerTextMatch(
        input: String,
        isPaused: Boolean,
        allowZero: Boolean = false
    ): MatchResult? {
        if (input.isBlank()) return null
        val lower = input.lowercase(Locale.ROOT)
        // Prefer HH:MM:SS — do NOT fall through to MM:SS when HMS is matched!
        HMS_REGEX.find(input)?.let { hms ->
            return if (!allowZero && isAllZeroTime(hms.value)) null else hms
        }
        // Fallback to MM:SS with wall-clock guards
        val mmss = TIME_REGEX.find(input) ?: return null
        if (!allowZero && isAllZeroTime(mmss.value)) return null
        if (CLOCK_TIME_GUARD_KEYWORDS.any { lower.contains(it) }) return null
        if (!isPaused) {
            val nowHHmm = SimpleDateFormat("HH:mm", Locale.US).format(Date())
            val nowHmm = SimpleDateFormat("H:mm", Locale.US).format(Date())
            if (mmss.value == nowHHmm || mmss.value == nowHmm) {
                return null
            }
        }
        return mmss
    }

    private fun parseProgressFromText(combined: String): ProgressTriple? {
        if (combined.isBlank()) return null
        PERCENT_REGEX.find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { pct ->
            if (pct in 0..100) return ProgressTriple(pct, 100, false, "TEXT_PCT")
        }
        SIZE_RATIO_REGEX.find(combined)?.let { m ->
            val cur = toBytes(m.groupValues[1].toDoubleOrNull() ?: 0.0, m.groupValues[2])
            val tot = toBytes(m.groupValues[3].toDoubleOrNull() ?: 0.0, m.groupValues[4])
            if (tot > 0.0) {
                val pct = ((cur / tot) * 100.0).toInt().coerceIn(0, 100)
                return ProgressTriple(pct, 100, false, "TEXT_SIZE")
            }
        }
        val lower = combined.lowercase(Locale.ROOT)
        if (FILE_COUNT_CONTEXT_KEYWORDS.any { lower.contains(it) }) {
            FILE_COUNT_REGEX.find(combined)?.let { m ->
                val cur = m.groupValues[1].toIntOrNull() ?: 0
                val tot = m.groupValues[2].toIntOrNull() ?: 0
                if (tot in 1..1000 && cur in 0..tot) {
                    return ProgressTriple(cur, tot, false, "TEXT_COUNT")
                }
            }
        }
        return null
    }

    private fun toBytes(value: Double, unit: String): Double = when (unit.lowercase(Locale.ROOT)) {
        "kb" -> value * 1024.0
        "mb" -> value * 1024.0 * 1024.0
        "gb" -> value * 1024.0 * 1024.0 * 1024.0
        else -> value
    }

    @Suppress("DEPRECATION")
    private fun parseProgressFromRemoteViews(
        context: Context,
        notification: Notification,
        pkg: String
    ): Pair<ProgressTriple?, String> {
        val pkgContext = runCatching {
            context.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.getOrDefault(context)
        val rvList = mutableListOf<android.widget.RemoteViews>()
        notification.bigContentView?.let { rvList.add(it) }
        notification.contentView?.let { rvList.add(it) }
        notification.headsUpContentView?.let { rvList.add(it) }
        if (rvList.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                val b = Notification.Builder.recoverBuilder(pkgContext, notification)
                b.createBigContentView()?.let { rvList.add(it) }
                b.createContentView()?.let { rvList.add(it) }
                b.createHeadsUpContentView()?.let { rvList.add(it) }
            }
        }
        val texts = mutableListOf<String>()
        for (rv in rvList) {
            val found = runCatching {
                val inflated = try {
                    rv.apply(pkgContext, FrameLayout(pkgContext))
                } catch (_: Throwable) {
                    rv.apply(context, FrameLayout(context))
                }
                collectVisibleTextsQuick(inflated, texts)
                findProgressBar(inflated)
            }.getOrNull()
            if (found != null) {
                return found to "rvPB=${found.progress}/${found.max}(indet=${found.indeterminate}) rvTexts=$texts"
            }
        }
        return null to "rvTexts=$texts"
    }

    private fun collectVisibleTextsQuick(view: View, out: MutableList<String>) {
        if (out.size >= 10) return
        if (view is TextView && view !is TextClock && view.visibility == View.VISIBLE) {
            val t = view.text?.toString()?.trim().orEmpty()
            if (t.isNotEmpty()) out.add(t)
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectVisibleTextsQuick(view.getChildAt(i), out)
            }
        }
    }

    private fun findProgressBar(view: View): ProgressTriple? {
        if (view is ProgressBar && view.visibility == View.VISIBLE) {
            return if (view.isIndeterminate) {
                ProgressTriple(-1, 0, true, "RV_PROGRESSBAR_INDET")
            } else if (view.max > 0) {
                ProgressTriple(view.progress.coerceIn(0, view.max), view.max, false, "RV_PROGRESSBAR")
            } else null
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findProgressBar(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun safeResEntryName(view: View): String {
        val id = view.id
        if (id == View.NO_ID) return ""
        return runCatching { view.resources.getResourceEntryName(id) }.getOrDefault("")
    }

    private fun collectViews(
        view: View,
        chronos: MutableList<Chronometer>,
        visibleTexts: MutableList<String>,
        hiddenTexts: MutableList<String>,
        buttonLabels: MutableList<String>,
        skippedTextClocks: IntArray,
        nodeLogs: MutableList<String>
    ) {
        val className = view.javaClass.name
        val resName = safeResEntryName(view)
        if (view is TextClock || className.contains("DateTimeView")) {
            skippedTextClocks[0] += 1
            if (nodeLogs.size < 16) nodeLogs.add("SKIP($className,$resName,vis=${view.visibility})")
            return
        }
        when (view) {
            is Chronometer -> {
                chronos.add(view)
                if (nodeLogs.size < 16) {
                    nodeLogs.add("Chrono($resName,vis=${view.visibility},base=${view.base},txt='${view.text}')")
                }
            }
            is Button -> {
                val str = view.text?.toString()?.trim().orEmpty()
                if (str.isNotEmpty() && view.visibility == View.VISIBLE) {
                    buttonLabels.add(str)
                    visibleTexts.add(str)
                }
            }
            is TextView -> {
                if (resName in SKIPPED_TIME_RES_NAMES) {
                    skippedTextClocks[0] += 1
                    if (nodeLogs.size < 16) nodeLogs.add("SKIP_TIME_ID($resName,txt='${view.text}')")
                    return
                }
                val str = view.text?.toString()?.trim().orEmpty()
                if (str.isNotEmpty()) {
                    if (view.visibility == View.VISIBLE) {
                        visibleTexts.add(str)
                        if (nodeLogs.size < 16) nodeLogs.add("TV($resName,txt='$str')")
                    } else {
                        hiddenTexts.add(str)
                    }
                }
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    collectViews(view.getChildAt(i), chronos, visibleTexts, hiddenTexts, buttonLabels, skippedTextClocks, nodeLogs)
                }
            }
        }
    }

    private fun parseMatchedDurationMs(match: MatchResult): Long {
        val g1 = match.groupValues[1].toLongOrNull() ?: 0L
        val g2 = match.groupValues[2].toLongOrNull() ?: 0L
        val g3 = match.groupValues[3].toLongOrNull()
        return if (g3 != null) {
            ((g1 * 3600L) + (g2 * 60L) + g3) * 1000L
        } else {
            ((g1 * 60L) + g2) * 1000L
        }
    }

    private fun buildBadge(
        type: ActivityType,
        title: String,
        text: String,
        subText: String,
        timer: TimerParseResult,
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean
    ): Pair<String, Int> {
        return when (type) {
            ActivityType.CALL, ActivityType.RECORDING, ActivityType.TIMER -> {
                when {
                    timer.isPaused && timer.displayTimeText.isNotBlank() -> timer.displayTimeText to 0
                    timer.targetEpochMs > 0L ->
                        formatChronometer(timer.targetEpochMs, timer.isCountDown) to 0
                    timer.displayTimeText.isNotBlank() -> timer.displayTimeText to 0
                    timer.isPaused -> "" to R.string.activity_paused
                    else -> subText.ifEmpty { title }.take(8) to 0
                }
            }
            ActivityType.NAVIGATION -> {
                val candidate = "$title $text $subText"
                val found = Regex("""\d+\s*(?:m|km|公尺|公里|分鐘|min)""", RegexOption.IGNORE_CASE)
                    .find(candidate)?.value?.replace(" ", "")
                when {
                    !found.isNullOrBlank() -> found to 0
                    subText.isNotBlank() -> subText.take(8) to 0
                    else -> "" to R.string.activity_nav_short
                }
            }
            ActivityType.DELIVERY -> {
                when {
                    progressMax > 0 && progress in 0..progressMax -> "${(progress * 100 / progressMax)}%" to 0
                    subText.isNotBlank() -> subText.take(8) to 0
                    else -> "" to R.string.activity_delivery_short
                }
            }
            ActivityType.DOWNLOAD -> {
                when {
                    progressMax > 0 && progress in 0..progressMax -> "${(progress * 100 / progressMax)}%" to 0
                    indeterminate -> "" to R.string.activity_download_short
                    else -> "" to 0
                }
            }
            ActivityType.MEDIA -> "" to 0
        }
    }

    fun formatChronometer(targetEpochMs: Long, isCountDown: Boolean): String {
        val now = System.currentTimeMillis()
        val totalSec = if (isCountDown) {
            val remaining = (targetEpochMs - now).coerceAtLeast(0L)
            ceil(remaining / 1000.0).toLong().coerceAtLeast(0L)
        } else {
            val elapsed = (now - targetEpochMs).coerceAtLeast(0L)
            (elapsed / 1000L).coerceAtLeast(0L)
        }
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    private fun loadSmallIconBitmap(context: Context, notification: Notification, pkg: String): Bitmap? {
        return runCatching {
            val drawable = notification.smallIcon?.loadDrawable(context)
                ?: context.packageManager.getApplicationIcon(pkg)
            val size = 72
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }
}
