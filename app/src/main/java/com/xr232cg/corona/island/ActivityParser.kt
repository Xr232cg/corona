package com.xr232cg.corona.island

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.service.notification.StatusBarNotification
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandActivity
import java.util.Locale

object ActivityParser {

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

        val usesChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val isCountDown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        } else {
            false
        }
        val chronometerBase = if (usesChronometer && notification.`when` > 0L) notification.`when` else 0L

        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)

        val type = classifyType(
            notification = notification,
            pkg = pkg,
            title = title,
            text = text,
            usesChronometer = usesChronometer,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        ) ?: return null

        val icon = loadSmallIconBitmap(context, notification, pkg)
        val badgeText = buildBadgeText(
            type = type,
            title = title,
            text = text,
            subText = subText,
            chronometerBase = chronometerBase,
            isCountDown = isCountDown,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate
        )

        return IslandActivity(
            key = sbn.key,
            packageName = pkg,
            type = type,
            title = title.ifEmpty { defaultTitleFor(type) },
            subtitle = text.ifEmpty { subText },
            badgeText = badgeText,
            icon = icon,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            chronometerBase = chronometerBase,
            isCountDown = isCountDown,
            accentColor = ActivityType.defaultAccentColor(type),
            contentIntent = notification.contentIntent,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun classifyType(
        notification: Notification,
        pkg: String,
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
        val combinedLower = "$title $text".lowercase(Locale.ROOT)

        // 1. 通話
        if (category == Notification.CATEGORY_CALL ||
            template.contains("CallStyle", ignoreCase = true) ||
            (usesChronometer && CALL_KEYWORDS.any { combinedLower.contains(it) })
        ) {
            return ActivityType.CALL
        }

        // 2. 計時器 / 碼表 / 鬧鐘
        if (category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_STOPWATCH ||
            (pkg in CLOCK_PACKAGES && (isOngoing || usesChronometer)) ||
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

        // 5. 下載進度
        if (hasProgress && title.isNotBlank()) {
            return ActivityType.DOWNLOAD
        }

        return null
    }

    private fun buildBadgeText(
        type: ActivityType,
        title: String,
        text: String,
        subText: String,
        chronometerBase: Long,
        isCountDown: Boolean,
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean
    ): String {
        return when (type) {
            ActivityType.CALL, ActivityType.TIMER -> {
                if (chronometerBase > 0L) {
                    formatChronometer(chronometerBase, isCountDown)
                } else {
                    subText.ifEmpty { title }.take(8)
                }
            }
            ActivityType.NAVIGATION -> {
                val candidate = "$title $text $subText"
                Regex("""\d+\s*(?:m|km|公尺|公里|分鐘|min)""", RegexOption.IGNORE_CASE)
                    .find(candidate)?.value?.replace(" ", "")
                    ?: subText.ifEmpty { "導航" }.take(8)
            }
            ActivityType.DELIVERY -> {
                if (progressMax > 0 && progress in 0..progressMax) {
                    "${(progress * 100 / progressMax)}%"
                } else {
                    subText.ifEmpty { "外送中" }.take(8)
                }
            }
            ActivityType.DOWNLOAD -> {
                when {
                    progressMax > 0 && progress in 0..progressMax -> "${(progress * 100 / progressMax)}%"
                    indeterminate -> "下載中"
                    else -> ""
                }
            }
            ActivityType.MEDIA -> ""
        }
    }

    fun formatChronometer(baseWallMs: Long, isCountDown: Boolean): String {
        val diffMs = if (isCountDown) {
            (baseWallMs - System.currentTimeMillis()).coerceAtLeast(0L)
        } else {
            (System.currentTimeMillis() - baseWallMs).coerceAtLeast(0L)
        }
        val totalSec = diffMs / 1000L
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    private fun defaultTitleFor(type: ActivityType): String = when (type) {
        ActivityType.CALL -> "通話中"
        ActivityType.TIMER -> "計時器"
        ActivityType.NAVIGATION -> "導航中"
        ActivityType.DELIVERY -> "外送進度"
        ActivityType.DOWNLOAD -> "下載中"
        ActivityType.MEDIA -> "媒體播放"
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
