package com.xr232cg.corona.core.model

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.StringRes
import com.xr232cg.corona.R

enum class ActivityType(val priority: Int) {
    CALL(100),
    RECORDING(90),
    TIMER(80),
    NAVIGATION(70),
    DELIVERY(60),
    DOWNLOAD(50),
    MEDIA(40);

    companion object {
        fun defaultAccentColor(type: ActivityType): Int = when (type) {
            CALL -> Color.parseColor("#34C759")
            RECORDING -> Color.parseColor("#FF453A")
            TIMER -> Color.parseColor("#FF9500")
            NAVIGATION -> Color.parseColor("#0A84FF")
            DELIVERY -> Color.parseColor("#FF375F")
            DOWNLOAD -> Color.parseColor("#30D158")
            MEDIA -> Color.WHITE
        }

        @StringRes
        fun defaultTitleRes(type: ActivityType): Int = when (type) {
            CALL -> R.string.activity_call
            RECORDING -> R.string.activity_recording
            TIMER -> R.string.activity_timer
            NAVIGATION -> R.string.activity_navigation
            DELIVERY -> R.string.activity_delivery
            DOWNLOAD -> R.string.activity_download
            MEDIA -> R.string.activity_media
        }
    }
}

data class IslandAction(
    val title: String,
    val icon: Bitmap? = null,
    val actionIntent: PendingIntent,
    val remoteInput: RemoteInput? = null,
    val semanticAction: Int = 0,
    val isContextual: Boolean = false,
    val isAuthenticationRequired: Boolean = false
)

data class IslandActivity(
    val key: String,
    val packageName: String,
    val type: ActivityType,
    val title: String,
    @StringRes val titleResId: Int = 0,
    val subtitle: String = "",
    val badgeText: String = "",
    @StringRes val badgeResId: Int = 0,
    val icon: Bitmap? = null,
    val progress: Int = -1,
    val progressMax: Int = 0,
    val indeterminate: Boolean = false,
    val chronometerTargetEpochMs: Long = 0L,
    val isCountDown: Boolean = false,
    val isPaused: Boolean = false,
    val displayTimeText: String = "",
    val accentColor: Int = ActivityType.defaultAccentColor(type),
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class SystemEventToast(
    val id: Long,
    @StringRes val titleRes: Int = 0,
    val titleText: String = "",
    @StringRes val subtitleRes: Int = 0,
    val subtitleText: String = "",
    val accentColor: Int,
    val iconRes: Int,
    val durationMs: Long = 2400L
)
