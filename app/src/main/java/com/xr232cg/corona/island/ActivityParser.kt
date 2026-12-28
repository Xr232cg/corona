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
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.TextView
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandActivity
import java.util.Locale
import kotlin.math.ceil

object ActivityParser {

    private const val TAG_TIMER = "CoronaTimer"

    private val CLOCK_PACKAGES = setOf(
        "com.sec.android.app.clockpackage",
        "com.google.android.deskclock",
        "com.android.deskclock"
    )

    private val DELIVERY_PACKAGES = setOf(
        "com.ubercab.eats",
        "com.global.foodpanda.android",
        "com.foodpanda.android"
    )

    private val CALL_KEYWORDS = listOf("通話中", "來電", "ongoing call", "calling", "in call")
    private val DELIVERY_KEYWORDS = listOf("外送", "送達", "取餐", "外送員", "delivering", "arriving")
    private val TIMER_KEYWORDS = listOf("計時器", "timer", "碼表", "stopwatch", "倒數", "鬧鐘", "alarm")
    private val PAUSED_KEYWORDS = listOf("暫停", "paused", "pause")
    private val CLOCK_TIME_GUARD_KEYWORDS = listOf(
        "鬧鐘", "alarm", "響起", "結束", "ends", "until", "am", "pm", "上午", "下午"
    )
    private val TIME_REGEX = Regex("""\b(\d{1,2}):(\d{2})(?::(\d{2}))?\b""")

    private data class TimerParseResult(
        val targetEpochMs: Long = 0L,
        val isCountDown: Boolean = false,
        val isPaused: Boolean = false,
        val displayTimeText: String = ""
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

    fun parse(context: Context, sbn: StatusBarNotification): IslandActivity? {
        val notification = sbn.notification ?: return null
        val flags = notification.flags
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null

        val extras = notification.extras ?: return null
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return null

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val pkg = sbn.packageName.orEmpty()

        if (isScreenshotCandidate(sbn, title, text)) return null

        val usesChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val isCountDownExtra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        } else {
            false
        }
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else ""

        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)

        val type = classifyType(
            notification = notification,
            pkg = pkg,
            channelId = channelId,
            title = title,
            text = text,
            usesChronometer = usesChronometer,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        ) ?: return null

        val timerResult = if (type == ActivityType.TIMER || type == ActivityType.CALL) {
            resolveTimerOrCallTiming(
                context = context,
                notification = notification,
                pkg = pkg,
                channelId = channelId,
                postTime = sbn.postTime,
                usesChronometer = usesChronometer,
                isCountDownExtra = isCountDownExtra,
                title = title,
                text = text,
                subText = subText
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

        return IslandActivity(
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
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun classifyType(
        notification: Notification,
        pkg: String,
        channelId: String,
        title: String,
        text: String,
        usesChronometer: Boolean,
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean,
        template: String
    ): ActivityType? {
        val category = notification.category
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val combinedLower = "$channelId $title $text".lowercase(Locale.ROOT)

        if (category == Notification.CATEGORY_CALL ||
            template.contains("CallStyle", ignoreCase = true) ||
            (usesChronometer && CALL_KEYWORDS.any { combinedLower.contains(it) })
        ) {
            return ActivityType.CALL
        }

        if (category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_STOPWATCH ||
            (pkg in CLOCK_PACKAGES && (isOngoing || usesChronometer || TIMER_KEYWORDS.any { combinedLower.contains(it) })) ||
            (usesChronometer && isOngoing)
        ) {
            return ActivityType.TIMER
        }

        if (category == Notification.CATEGORY_NAVIGATION ||
            (pkg == "com.google.android.apps.maps" && isOngoing)
        ) {
            return ActivityType.NAVIGATION
        }

        val hasProgress = (progressMax > 0 && progress in 0 until progressMax) || indeterminate
        if ((pkg in DELIVERY_PACKAGES && (isOngoing || hasProgress)) ||
            ((isOngoing || hasProgress) && DELIVERY_KEYWORDS.any { combinedLower.contains(it) })
        ) {
            return ActivityType.DELIVERY
        }

        if (hasProgress && title.isNotBlank()) {
            return ActivityType.DOWNLOAD
        }

        return null
    }

    private fun resolveTimerOrCallTiming(
        context: Context,
        notification: Notification,
        pkg: String,
        channelId: String,
        postTime: Long,
        usesChronometer: Boolean,
        isCountDownExtra: Boolean,
        title: String,
        text: String,
        subText: String
    ): TimerParseResult {
        val combined = "$title $text $subText".lowercase(Locale.ROOT)
        val isPausedText = PAUSED_KEYWORDS.any { combined.contains(it) }
        val now = System.currentTimeMillis()
        val isClockPkg = pkg in CLOCK_PACKAGES
        val inferredCountDown = isCountDownExtra ||
            combined.contains("計時器") ||
            combined.contains("timer") ||
            combined.contains("倒數")

        var targetEpochMs = if (usesChronometer && notification.`when` > 0L) notification.`when` else 0L
        var isCountDown = inferredCountDown
        var isPaused = isPausedText
        var displayTimeText = ""

        val whenMatchesPostTime = notification.`when` > 0L && postTime > 0L &&
            kotlin.math.abs(notification.`when` - postTime) < 2000L

        val needsRemoteFallback = isClockPkg && (
            targetEpochMs == 0L ||
                (isCountDown && targetEpochMs <= now) ||
                whenMatchesPostTime ||
                isPaused
            )

        if (needsRemoteFallback) {
            val rvResult = parseFromRemoteViews(context, notification, isCountDown)
            if (rvResult != null) {
                if (rvResult.targetEpochMs > 0L) targetEpochMs = rvResult.targetEpochMs
                if (rvResult.displayTimeText.isNotBlank()) displayTimeText = rvResult.displayTimeText
                isCountDown = rvResult.isCountDown || isCountDown
                isPaused = rvResult.isPaused || isPaused
            }
        }

        val isClockTimeGuarded = notification.category == Notification.CATEGORY_ALARM ||
            CLOCK_TIME_GUARD_KEYWORDS.any { combined.contains(it) }

        if (displayTimeText.isBlank() && (targetEpochMs == 0L || whenMatchesPostTime || isPaused)) {
            val match = TIME_REGEX.find("$title $text $subText")
            if (match != null) {
                val parsedMs = parseMatchedDurationMs(match)
                displayTimeText = match.value
                if (!isClockTimeGuarded && !isPaused && parsedMs > 0L && isCountDown) {
                    targetEpochMs = now + parsedMs
                }
            }
        }

        if (isClockPkg) {
            @Suppress("DEPRECATION")
            val hasContent = notification.contentView != null
            @Suppress("DEPRECATION")
            val hasBigContent = notification.bigContentView != null
            @Suppress("DEPRECATION")
            val hasHeadsUp = notification.headsUpContentView != null
            val remainingMs = if (targetEpochMs > 0L && isCountDown) targetEpochMs - now else 0L
            val extrasDump = formatNonBitmapExtras(notification)
            Log.d(
                TAG_TIMER,
                "pkg=$pkg ch=$channelId cat=${notification.category} flags=${notification.flags} " +
                    "when=${notification.`when`} postTime=$postTime now=$now elapsed=${SystemClock.elapsedRealtime()} " +
                    "showChrono=$usesChronometer countDown=$isCountDown title='$title' text='$text' " +
                    "hasCV=$hasContent hasBigCV=$hasBigContent hasHeadsUpCV=$hasHeadsUp " +
                    "remainingMs=$remainingMs paused=$isPaused disp='$displayTimeText' extras={$extrasDump}"
            )
        }

        return TimerParseResult(
            targetEpochMs = targetEpochMs,
            isCountDown = isCountDown,
            isPaused = isPaused,
            displayTimeText = displayTimeText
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
        defaultCountDown: Boolean
    ): TimerParseResult? {
        val candidates = listOfNotNull(
            notification.bigContentView,
            notification.contentView,
            notification.headsUpContentView
        )
        if (candidates.isEmpty()) return null

        val isClockTimeGuarded = notification.category == Notification.CATEGORY_ALARM

        for ((index, rv) in candidates.withIndex()) {
            val result = runCatching {
                val host = FrameLayout(context)
                val inflated = rv.apply(context, host)
                val chronos = mutableListOf<Chronometer>()
                val texts = mutableListOf<String>()
                collectViews(inflated, chronos, texts)
                Log.d(TAG_TIMER, "RV[$index] inflated: chronos=${chronos.size} texts=$texts")

                val now = System.currentTimeMillis()
                val elapsedNow = SystemClock.elapsedRealtime()

                for (c in chronos) {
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
                        "RV[$index] Chrono: base=$baseElapsed elapsedNow=$elapsedNow countDown=$countDown diffMs=$diffMs text='$textStr'"
                    )
                    if (baseElapsed > 0L && (!countDown || epochMs > now)) {
                        return@runCatching TimerParseResult(
                            targetEpochMs = epochMs,
                            isCountDown = countDown,
                            isPaused = false,
                            displayTimeText = if (textStr == "00:00") "" else textStr
                        )
                    }
                }

                val joinedLower = texts.joinToString(" ").lowercase(Locale.ROOT)
                val paused = PAUSED_KEYWORDS.any { joinedLower.contains(it) }
                val guarded = isClockTimeGuarded || CLOCK_TIME_GUARD_KEYWORDS.any { joinedLower.contains(it) }
                for (t in texts) {
                    val match = TIME_REGEX.find(t)
                    if (match != null && match.value != "00:00") {
                        val parsedMs = parseMatchedDurationMs(match)
                        val target = if (!guarded && !paused && defaultCountDown && parsedMs > 0L) {
                            now + parsedMs
                        } else {
                            0L
                        }
                        return@runCatching TimerParseResult(
                            targetEpochMs = target,
                            isCountDown = defaultCountDown,
                            isPaused = paused,
                            displayTimeText = match.value
                        )
                    }
                }
                null
            }.onFailure {
                Log.w(TAG_TIMER, "RV[$index] RemoteViews parse failed", it)
            }.getOrNull()

            if (result != null) return result
        }
        return null
    }

    private fun collectViews(view: View, chronos: MutableList<Chronometer>, texts: MutableList<String>) {
        when (view) {
            is Chronometer -> chronos.add(view)
            is TextView -> {
                val str = view.text?.toString()?.trim().orEmpty()
                if (str.isNotEmpty()) texts.add(str)
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    collectViews(view.getChildAt(i), chronos, texts)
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
            ActivityType.CALL, ActivityType.TIMER -> {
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
            ceil(remaining / 1000.0).toLong()
        } else {
            val elapsed = (now - targetEpochMs).coerceAtLeast(0L)
            elapsed / 1000L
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
