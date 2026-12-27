package com.xr232cg.corona.core.model

import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.Color

enum class ActivityType(val priority: Int) {
    CALL(100),
    TIMER(80),
    NAVIGATION(70),
    DELIVERY(60),
    DOWNLOAD(50),
    MEDIA(40);

    companion object {
        fun defaultAccentColor(type: ActivityType): Int = when (type) {
            CALL -> Color.parseColor("#34C759")
            TIMER -> Color.parseColor("#FF9500")
            NAVIGATION -> Color.parseColor("#0A84FF")
            DELIVERY -> Color.parseColor("#FF375F")
            DOWNLOAD -> Color.parseColor("#30D158")
            MEDIA -> Color.WHITE
        }
    }
}

data class IslandActivity(
    val key: String,
    val packageName: String,
    val type: ActivityType,
    val title: String,
    val subtitle: String = "",
    val badgeText: String = "",
    val icon: Bitmap? = null,
    val progress: Int = -1,
    val progressMax: Int = 0,
    val indeterminate: Boolean = false,
    val chronometerBase: Long = 0L,
    val isCountDown: Boolean = false,
    val accentColor: Int = ActivityType.defaultAccentColor(type),
    val contentIntent: PendingIntent? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

data class SystemEventToast(
    val id: Long,
    val title: String,
    val subtitle: String = "",
    val accentColor: Int,
    val iconRes: Int,
    val durationMs: Long = 2400L
)
