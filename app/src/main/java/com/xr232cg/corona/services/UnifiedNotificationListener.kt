package com.xr232cg.corona.services

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.os.BundleCompat
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.NotificationActionDelegate
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.bus.NotificationReplyAction
import com.xr232cg.corona.core.bus.SystemModeState
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.island.ActivityParser

class UnifiedNotificationListener : NotificationListenerService(), NotificationActionDelegate {

    companion object {
        private const val TAG_NOTIF = "CoronaNotif"
        private const val TAG_SKIP = "CoronaNotifSkip"
        private const val TAG_MODES = "CoronaModes"
        private const val SAMSUNG_ROUTINES_PKG = "com.samsung.android.app.routines"
    }

    private data class AlertFingerprint(
        val title: String,
        val text: String,
        val postTime: Long
    )

    private var mediaMonitor: UnifiedMediaMonitor? = null
    private val alertedNotifications = HashMap<String, AlertFingerprint>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val quickShareAutoClearRunnables = HashMap<String, Runnable>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        CoronaEventBus.notificationActionDelegate = this
        mediaMonitor = UnifiedMediaMonitor(this).also { it.start() }
        runCatching {
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName != packageName) {
                    ActivityParser.parse(this, sbn)?.let { CoronaEventBus.upsertActivity(it) }
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        cleanup()
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanup()
    }

    private fun cleanup() {
        mediaMonitor?.stop()
        mediaMonitor = null
        quickShareAutoClearRunnables.values.forEach { mainHandler.removeCallbacks(it) }
        quickShareAutoClearRunnables.clear()
        alertedNotifications.clear()
        CoronaEventBus.clearActivities()
        if (CoronaEventBus.notificationActionDelegate === this) {
            CoronaEventBus.notificationActionDelegate = null
        }
    }

    private fun cancelQuickShareAutoClear(key: String) {
        quickShareAutoClearRunnables.remove(key)?.let { mainHandler.removeCallbacks(it) }
    }

    private fun scheduleQuickShareAutoClear(key: String, delayMs: Long = 3000L) {
        cancelQuickShareAutoClear(key)
        val r = Runnable {
            quickShareAutoClearRunnables.remove(key)
            CoronaEventBus.removeActivity(key)
            CoronaEventBus.dismissNotification(key)
        }
        quickShareAutoClearRunnables[key] = r
        mainHandler.postDelayed(r, delayMs)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        val flags = notification.flags
        val extras = notification.extras ?: return
        val ch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notification.channelId.orEmpty() else ""
        val cat = notification.category.orEmpty()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val displayText = text.ifEmpty { subText }
        val hasTitle = title.isNotEmpty()
        val hasText = displayText.isNotEmpty()
        val hasCI = notification.contentIntent != null

        fun logSkip(reason: String, actionsCount: Int = 0) {
            Log.d(
                TAG_SKIP,
                "pkg=${sbn.packageName} key=${sbn.key} flags=$flags cat=$cat ch=$ch " +
                    "hasTitle=$hasTitle hasText=$hasText hasCI=$hasCI actions=$actionsCount reason=$reason"
            )
        }

        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            logSkip("group_summary")
            return
        }

        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            logSkip("media_session_handled_by_monitor")
            return
        }

        val cfg = CoronaEventBus.latestConfig

        // Samsung Modes & Routines -> publish as SystemModeState, never drop as normal popup
        if (sbn.packageName == SAMSUNG_ROUTINES_PKG) {
            if (cfg.verboseDiagnosticLogs) {
                Log.d(
                    TAG_MODES,
                    "id=${sbn.id} ch=$ch flags=$flags cat=$cat title='$title' text='$displayText'"
                )
            }
            val modeIcon = runCatching {
                val drawable = notification.smallIcon?.loadDrawable(this)
                    ?: packageManager.getApplicationIcon(sbn.packageName)
                drawableToBitmap(drawable, 64)
            }.getOrNull()
            val modeTitle = title.ifBlank { displayText }.ifBlank { "Mode" }
            CoronaEventBus.updateSystemModeState(
                SystemModeState(
                    key = sbn.key,
                    title = modeTitle,
                    icon = modeIcon,
                    isActive = true
                )
            )
            return
        }

        val isScreenshot = ActivityParser.isScreenshotCandidate(sbn, title, displayText)

        fun isFilteredOutByUser(isCriticalActivity: Boolean): Boolean {
            if (isCriticalActivity && cfg.notifFilterProtectCritical) return false
            val pkg = sbn.packageName
            return when (cfg.notifFilterMode) {
                "BLACKLIST" -> pkg in cfg.notifFilterPackages
                "WHITELIST" -> pkg !in cfg.notifFilterPackages
                else -> false
            }
        }

        val isQuickShare = ActivityParser.isQuickShareCandidate(sbn.packageName, ch, title, displayText, subText)
        val isQuickShareDone = isQuickShare && ActivityParser.isQuickShareDoneOrFailed(notification, title, displayText)
        val parsedResult = if (!isScreenshot) {
            ActivityParser.parseWithActions(this, sbn)
        } else {
            ActivityParser.ParseWithActionsResult(null, ActivityParser.extractActions(this, notification, sbn.packageName))
        }
        val parsedActivity = parsedResult.activity
        val actions = parsedResult.actions

        if (!isScreenshot) {
            if (parsedActivity != null) {
                // Respect user blacklist/whitelist; protect critical activities when enabled
                val isCritical = parsedActivity.type == ActivityType.CALL ||
                    parsedActivity.type == ActivityType.TIMER ||
                    parsedActivity.type == ActivityType.RECORDING
                if (isFilteredOutByUser(isCriticalActivity = isCritical)) {
                    logSkip("filtered_${cfg.notifFilterMode.lowercase()}", actions.size)
                    cancelQuickShareAutoClear(sbn.key)
                    CoronaEventBus.removeActivity(sbn.key)
                    return
                }
                if (isQuickShareDone) {
                    scheduleQuickShareAutoClear(sbn.key, 3000L)
                } else if (isQuickShare) {
                    cancelQuickShareAutoClear(sbn.key)
                }
                CoronaEventBus.upsertActivity(parsedActivity)
                return
            } else {
                if (isQuickShareDone) {
                    scheduleQuickShareAutoClear(sbn.key, 3000L)
                } else {
                    cancelQuickShareAutoClear(sbn.key)
                }
                CoronaEventBus.removeActivity(sbn.key)
            }

            if (isFilteredOutByUser(isCriticalActivity = false)) {
                logSkip("filtered_${cfg.notifFilterMode.lowercase()}", actions.size)
                return
            }

            val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
            val isFgs = (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
            val hasMeaningfulContent = hasTitle || hasText || hasCI || actions.isNotEmpty()
            val isSystemUsbOrActionable = sbn.packageName == "android" && hasMeaningfulContent

            if (extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ||
                extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0
            ) {
                logSkip("progress_handled_by_activity", actions.size)
                return
            }

            if ((isOngoing || isFgs) && !isSystemUsbOrActionable && !(hasMeaningfulContent && (hasCI || actions.isNotEmpty()))) {
                logSkip("ongoing_or_fgs_without_action", actions.size)
                return
            }
        } else if (isFilteredOutByUser(isCriticalActivity = false)) {
            logSkip("filtered_${cfg.notifFilterMode.lowercase()}", actions.size)
            return
        }

        val ranking = Ranking()
        val hasRanking = currentRanking?.getRanking(sbn.key, ranking) == true

        // DND sync: suppress notification drop-down when DND is active according to user mode
        val nm = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
        val curFilter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        if (!isScreenshot && curFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            curFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        ) {
            val isCriticalCallOrAlarm = cat == Notification.CATEGORY_CALL || cat == Notification.CATEGORY_ALARM
            val dndSuppress = when (cfg.suppressNotifOnDndMode) {
                "OFF" -> false
                "SUPPRESS_ALL" -> !(cfg.notifFilterProtectCritical && isCriticalCallOrAlarm)
                else -> { // FOLLOW_DND
                    if (hasRanking && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        !ranking.matchesInterruptionFilter()
                    } else {
                        !(cfg.notifFilterProtectCritical && isCriticalCallOrAlarm)
                    }
                }
            }
            if (dndSuppress) {
                logSkip("dnd_suppressed_${cfg.suppressNotifOnDndMode.lowercase()}", actions.size)
                return
            }
        }
        if (!isScreenshot && hasRanking) {
            val isSystemActionable = sbn.packageName == "android" && (hasCI || actions.isNotEmpty())
            if (!isSystemActionable && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) {
                logSkip("low_importance_${ranking.importance}", actions.size)
                return
            }
            if (!isSystemActionable && ranking.isAmbient) {
                logSkip("ambient", actions.size)
                return
            }
        }

        // 過濾過期或服務重連重播的舊通知（系統即時 USB/硬體選項通知放寬至 30s）
        val maxAgeMs = if (sbn.packageName == "android") 30_000L else 10_000L
        if (sbn.postTime > 0L && (System.currentTimeMillis() - sbn.postTime) > maxAgeMs) {
            logSkip("stale_post_time", actions.size)
            return
        }

        if (!hasTitle && !hasText && !isScreenshot) {
            logSkip("empty_title_and_text", actions.size)
            return
        }

        val bigPicture = if (isScreenshot || extras.containsKey(Notification.EXTRA_PICTURE) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extras.containsKey(Notification.EXTRA_PICTURE_ICON))
        ) {
            extractBigPicture(extras)
        } else {
            null
        }

        if (isScreenshot) {
            val imp = if (hasRanking) ranking.importance else -1
            Log.d(
                TAG_NOTIF,
                "Screenshot candidate pkg=${sbn.packageName} id=${sbn.id} ch=$ch " +
                    "flags=$flags imp=$imp hasBigPic=${bigPicture != null} title='$title'"
            )
        }

        // 去重與 FLAG_ONLY_ALERT_ONCE 防重複彈出（截圖通知允許連拍更新）
        val prev = alertedNotifications[sbn.key]
        if (prev != null) {
            if (isScreenshot) {
                val timeDiff = kotlin.math.abs(sbn.postTime - prev.postTime)
                if (timeDiff <= 1000L && bigPicture == null && prev.title == title && prev.text == displayText) {
                    logSkip("dedup_screenshot", actions.size)
                    return
                }
            } else {
                if ((flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0) {
                    logSkip("only_alert_once", actions.size)
                    return
                }
                if (prev.title == title && prev.text == displayText) {
                    logSkip("dedup_same_content", actions.size)
                    return
                }
            }
        }

        val appName = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName)

        val appIcon = runCatching {
            val drawable = notification.smallIcon?.loadDrawable(this)
                ?: packageManager.getApplicationIcon(sbn.packageName)
            drawableToBitmap(drawable, 72)
        }.getOrNull()

        var replyAction: NotificationReplyAction? = null
        var markReadIntent: PendingIntent? = null

        actions.forEach { action ->
            if (replyAction == null && action.remoteInput != null) {
                replyAction = NotificationReplyAction(
                    label = action.title.ifBlank { "Reply" },
                    remoteInput = action.remoteInput,
                    actionIntent = action.actionIntent
                )
            }
            if (markReadIntent == null && isMarkReadTitle(action.title)) {
                markReadIntent = action.actionIntent
            }
        }

        alertedNotifications[sbn.key] = AlertFingerprint(title, displayText, sbn.postTime)
        CoronaEventBus.postNotification(
            NotificationPayload(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appName,
                title = title.ifEmpty { appName },
                text = displayText,
                postTime = sbn.postTime,
                appIcon = appIcon,
                bigPicture = bigPicture,
                isScreenshot = isScreenshot,
                isClearable = sbn.isClearable,
                replyAction = replyAction,
                markReadIntent = markReadIntent,
                contentIntent = notification.contentIntent,
                actions = actions
            )
        )
    }

    private fun extractBigPicture(extras: Bundle): Bitmap? {
        val raw = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val icon = BundleCompat.getParcelable(extras, Notification.EXTRA_PICTURE_ICON, Icon::class.java)
                val drawable = icon?.loadDrawable(this)
                if (drawable != null) {
                    val w = drawable.intrinsicWidth.coerceIn(1, 640)
                    val h = drawable.intrinsicHeight.coerceIn(1, 640)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, w, h)
                    drawable.draw(canvas)
                    return@runCatching bmp
                }
            }
            @Suppress("DEPRECATION")
            BundleCompat.getParcelable(extras, Notification.EXTRA_PICTURE, Bitmap::class.java)
        }.getOrNull() ?: return null

        return scaleMaxSide(raw, 640)
    }

    private fun scaleMaxSide(src: Bitmap, maxSide: Int): Bitmap {
        if (src.width <= maxSide && src.height <= maxSide) return src
        val ratio = minOf(maxSide.toFloat() / src.width, maxSide.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) {
            cancelQuickShareAutoClear(sbn.key)
            ActivityParser.removeStopwatchAnchor(sbn.key)
            alertedNotifications.remove(sbn.key)
            CoronaEventBus.removeActivity(sbn.key)
            CoronaEventBus.dismissNotification(sbn.key)
            if (sbn.packageName == SAMSUNG_ROUTINES_PKG &&
                CoronaEventBus.systemModeState.value.key == sbn.key
            ) {
                CoronaEventBus.updateSystemModeState(SystemModeState())
            }
        }
    }

    override fun dismissSystemNotification(key: String) {
        try {
            cancelNotification(key)
        } catch (_: Exception) {
        }
    }

    private fun isMarkReadTitle(title: String): Boolean {
        val lower = title.lowercase()
        return lower.contains("已讀") || lower.contains("read")
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }
}
