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
import android.widget.TextClock
import android.widget.TextView
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

object ActivityParser {

    private const val TAG_TIMER = "CoronaTimer"
    private const val TAG_CALL = "CoronaCall"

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
        "com.samsung.android.app.sharelive"
    )

    private val QUICK_SHARE_KEYWORDS = listOf(
        "quick share", "快速分享", "nearby share", "傳輸中", "傳送中", "接收中"
    )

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
    private val PERCENT_REGEX = Regex("""\b(\d{1,3})\s*%""")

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
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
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

        var progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        var progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)

        if (progressMax <= 0 && !indeterminate) {
            val pctMatch = PERCENT_REGEX.find("$title $text $subText")?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (pctMatch != null && pctMatch in 0..100) {
                val combinedLower = "$channelId $title $text $subText".lowercase(Locale.ROOT)
                val looksLikeTransfer = pkg in QUICK_SHARE_PACKAGES ||
                    QUICK_SHARE_KEYWORDS.any { combinedLower.contains(it) } ||
                    combinedLower.contains("download") || combinedLower.contains("下載")
                if (looksLikeTransfer) {
                    progress = pctMatch
                    progressMax = 100
                }
            }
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

        val titleResId = if (title.isEmpty()) ActivityType.defaultTitleRes(type) else 0

        val activity = IslandActivity(
            key = sbn.key,
            packageName = pkg,
            type = type,
            title = title,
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
            accentColor = ActivityType.defaultAccentColor(type),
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
        val isQuickShare = pkg in QUICK_SHARE_PACKAGES ||
            QUICK_SHARE_KEYWORDS.any { combinedLower.contains(it) }
        if (hasProgress || (isOngoingOrFgs && isQuickShare)) {
            return ActivityType.DOWNLOAD
        }

        return null
    }

    private fun resolveTimerOrCallTiming(
        context: Context,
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
        val now = System.currentTimeMillis()
        val isClockPkg = pkg in CLOCK_PACKAGES
        val isAlarmCategory = notification.category == Notification.CATEGORY_ALARM
        val inferredCountDown = type == ActivityType.TIMER && !isAlarmCategory && (
            isCountDownExtra ||
                combined.contains("計時器") ||
                combined.contains("timer") ||
                combined.contains("倒數")
            )

        val whenMatchesPostTime = notification.`when` > 0L && postTime > 0L &&
            abs(notification.`when` - postTime) < 5000L
        val whenIsFuture = notification.`when` > now + 1000L

        var targetEpochMs = 0L
        var source = "REJECTED"
        var rawChronoBase = 0L
        var skippedTextClocks = 0

        if (usesChronometer && notification.`when` > 0L && !whenMatchesPostTime) {
            if (!isCountDownExtra || whenIsFuture) {
                targetEpochMs = notification.`when`
                source = "EXTRAS_CHRONO"
            }
        } else if (isClockPkg && inferredCountDown && !isAlarmCategory && usesChronometer &&
            whenIsFuture && !whenMatchesPostTime
        ) {
            targetEpochMs = notification.`when`
            source = "WHEN_FALLBACK"
        }

        var isCountDown = inferredCountDown
        var isPaused = isPausedText
        var displayTimeText = ""

        val needsRemoteFallback = isClockPkg && (
            targetEpochMs == 0L ||
                (isCountDown && targetEpochMs <= now) ||
                whenMatchesPostTime ||
                isPaused
            )

        if (needsRemoteFallback || ((type == ActivityType.CALL || type == ActivityType.RECORDING) && targetEpochMs == 0L)) {
            val rvResult = parseFromRemoteViews(
                context = context,
                notification = notification,
                pkg = pkg,
                defaultCountDown = isCountDown,
                logActions = isClockPkg && actions.isEmpty()
            )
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
                isPaused = rvResult.isPaused || isPaused
            }
        }

        // 通話 / 錄音類型僅在明確具備 Chronometer 或非建立時間戳的合理時間才用 when 作正計時
        if ((type == ActivityType.CALL || type == ActivityType.RECORDING) &&
            targetEpochMs == 0L && usesChronometer && notification.`when` > 0L && !whenMatchesPostTime
        ) {
            targetEpochMs = notification.`when`
            isCountDown = false
            source = "WHEN_FALLBACK"
        }

        val isClockTimeGuarded = isAlarmCategory ||
            CLOCK_TIME_GUARD_KEYWORDS.any { combined.contains(it) }

        if (displayTimeText.isBlank() && !isClockTimeGuarded && (targetEpochMs == 0L || whenMatchesPostTime || isPaused)) {
            val match = TIME_REGEX.find("$title $text $subText")
            if (match != null && match.value != "00:00") {
                val parsedMs = parseMatchedDurationMs(match)
                displayTimeText = match.value
                source = "RV_TEXT"
                if (!isPaused && parsedMs > 0L && isCountDown) {
                    targetEpochMs = now + parsedMs
                }
            }
        }

        // 倒數超時防呆：clamp 至 0L 並顯示 00:00
        if (isCountDown && targetEpochMs > 0L && targetEpochMs <= now) {
            targetEpochMs = now
            displayTimeText = "00:00"
        }

        if (isClockPkg) {
            val elapsedNow = SystemClock.elapsedRealtime()
            val remainingMs = if (targetEpochMs > 0L && isCountDown) (targetEpochMs - now).coerceAtLeast(0L) else 0L
            Log.d(
                TAG_TIMER,
                "pkg=$pkg source=$source nowEpoch=$now elapsedNow=$elapsedNow postTime=$postTime " +
                    "notifWhen=${notification.`when`} showChrono=$usesChronometer countDown=$isCountDown " +
                    "rawChronoBase=$rawChronoBase computedTargetEpoch=$targetEpochMs computedRemainingMs=$remainingMs " +
                    "skippedTextClocks=$skippedTextClocks paused=$isPaused disp='$displayTimeText' title='$title' text='$text'"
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
    private fun formatNonBitmapExtras(notification: Notification): String {
        val extras = notification.extras ?: return ""
        return extras.keySet().mapNotNull { key ->
            val value = extras.get(key)
            if (value is Bitmap) null else "$key=$value"
        }.joinToString(", ")
    }

    @Suppress("DEPRECATION")
    private fun parseFromRemoteViews(
        context: Context,
        notification: Notification,
        pkg: String,
        defaultCountDown: Boolean,
        logActions: Boolean
    ): TimerParseResult? {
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

        if (candidates.isEmpty()) return null

        val isClockTimeGuarded = notification.category == Notification.CATEGORY_ALARM
        var bestTextCandidate: TimerParseResult? = null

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
                collectViews(inflated, chronos, visibleTexts, hiddenTexts, rvButtonLabels, skippedCount)
                val skippedTextClocks = skippedCount[0]

                Log.d(
                    TAG_TIMER,
                    "RV[${candidate.label}] inflated: chronos=${chronos.size} visibleTexts=$visibleTexts hiddenTexts=$hiddenTexts skippedTextClocks=$skippedTextClocks"
                )
                if (logActions && rvButtonLabels.isNotEmpty()) {
                    Log.d(TAG_TIMER, "RV[${candidate.label}] buttons=$rvButtonLabels")
                }

                val now = System.currentTimeMillis()
                val elapsedNow = SystemClock.elapsedRealtime()
                val hasPositiveTimeText = visibleTexts.any { t ->
                    val m = TIME_REGEX.find(t)
                    m != null && m.value != "00:00"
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
                    Log.d(
                        TAG_TIMER,
                        "RV[${candidate.label}] Chrono: visible=$isVisible base=$baseElapsed elapsedNow=$elapsedNow " +
                            "countDown=$countDown diffMs=$diffMs text='$textStr'"
                    )
                    if (!isVisible) continue
                    if (textStr == "00:00" && hasPositiveTimeText) continue
                    if (baseElapsed > 0L && (!countDown || epochMs > now)) {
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
                }
                if (bestChrono != null) return@runCatching bestChrono

                // 次之掃描可見 TextView 中的時間格式（已跳過 TextClock）
                val joinedLower = visibleTexts.joinToString(" ").lowercase(Locale.ROOT)
                val paused = PAUSED_KEYWORDS.any { joinedLower.contains(it) }
                val guarded = isClockTimeGuarded || CLOCK_TIME_GUARD_KEYWORDS.any { joinedLower.contains(it) }
                for (t in visibleTexts) {
                    val match = TIME_REGEX.find(t)
                    if (match != null && match.value != "00:00") {
                        val parsedMs = parseMatchedDurationMs(match)
                        val target = if (!guarded && !paused && defaultCountDown && parsedMs > 0L) {
                            now + parsedMs
                        } else {
                            0L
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

            if (result != null) return result
        }
        return bestTextCandidate
    }

    private fun collectViews(
        view: View,
        chronos: MutableList<Chronometer>,
        visibleTexts: MutableList<String>,
        hiddenTexts: MutableList<String>,
        buttonLabels: MutableList<String>,
        skippedTextClocks: IntArray
    ) {
        when (view) {
            is Chronometer -> chronos.add(view)
            is TextClock -> {
                skippedTextClocks[0] += 1
            }
            is Button -> {
                val str = view.text?.toString()?.trim().orEmpty()
                if (str.isNotEmpty() && view.visibility == View.VISIBLE) {
                    buttonLabels.add(str)
                    visibleTexts.add(str)
                }
            }
            is TextView -> {
                val str = view.text?.toString()?.trim().orEmpty()
                if (str.isNotEmpty()) {
                    if (view.visibility == View.VISIBLE) {
                        visibleTexts.add(str)
                    } else {
                        hiddenTexts.add(str)
                    }
                }
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    collectViews(view.getChildAt(i), chronos, visibleTexts, hiddenTexts, buttonLabels, skippedTextClocks)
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
