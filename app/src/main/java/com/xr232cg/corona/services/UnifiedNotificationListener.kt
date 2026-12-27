package com.xr232cg.corona.services

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.NotificationActionDelegate
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.bus.NotificationReplyAction
import com.xr232cg.corona.island.ActivityParser

class UnifiedNotificationListener : NotificationListenerService(), NotificationActionDelegate {

    private data class AlertFingerprint(
        val title: String,
        val text: String,
        val postTime: Long
    )

    private var mediaMonitor: UnifiedMediaMonitor? = null
    private val alertedNotifications = HashMap<String, AlertFingerprint>()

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
        alertedNotifications.clear()
        CoronaEventBus.clearActivities()
        if (CoronaEventBus.notificationActionDelegate === this) {
            CoronaEventBus.notificationActionDelegate = null
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        // Phase 3A: 優先嘗試解析進行中活動（通話、計時器、導航、外送、下載）
        val parsedActivity = ActivityParser.parse(this, sbn)
        if (parsedActivity != null) {
            CoronaEventBus.upsertActivity(parsedActivity)
            return
        } else {
            CoronaEventBus.removeActivity(sbn.key)
        }

        val notification = sbn.notification ?: return
        val flags = notification.flags
        // 媒體、前景服務與持續性進行中活動由專用模組處理，不當作一般彈窗通知
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return

        val extras = notification.extras ?: return
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return
        if (extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)) return
        if (extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0) return

        // 檢查系統重要度，靜默與環境通知不展開動態島
        val ranking = Ranking()
        if (currentRanking?.getRanking(sbn.key, ranking) == true) {
            if (ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return
            if (ranking.isAmbient) return
        }

        // 過濾過期或服務重連重播的舊通知
        if (sbn.postTime > 0L && (System.currentTimeMillis() - sbn.postTime) > 10_000L) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        if (title.isEmpty() && text.isEmpty()) return

        // 去重與 FLAG_ONLY_ALERT_ONCE 防重複彈出
        val prev = alertedNotifications[sbn.key]
        if (prev != null) {
            if ((flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0) return
            if (prev.title == title && prev.text == text) return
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

        notification.actions?.forEach { action ->
            val remoteInputs = action.remoteInputs
            if (replyAction == null && !remoteInputs.isNullOrEmpty() && action.actionIntent != null) {
                replyAction = NotificationReplyAction(
                    label = action.title?.toString() ?: "回覆",
                    remoteInput = remoteInputs[0],
                    actionIntent = action.actionIntent
                )
            }
            val actionTitle = action.title?.toString().orEmpty()
            if (markReadIntent == null && action.actionIntent != null && isMarkReadTitle(actionTitle)) {
                markReadIntent = action.actionIntent
            }
        }

        alertedNotifications[sbn.key] = AlertFingerprint(title, text, sbn.postTime)
        CoronaEventBus.postNotification(
            NotificationPayload(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appName,
                title = title.ifEmpty { appName },
                text = text,
                postTime = sbn.postTime,
                appIcon = appIcon,
                replyAction = replyAction,
                markReadIntent = markReadIntent,
                contentIntent = notification.contentIntent
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) {
            alertedNotifications.remove(sbn.key)
            CoronaEventBus.removeActivity(sbn.key)
            CoronaEventBus.dismissNotification(sbn.key)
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
