package com.xr232cg.corona.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "corona_settings")

data class IslandConfig(
    val offsetX: Float = 0f,
    val offsetY: Float = 10f,
    val widthDp: Float = 116f,
    val heightDp: Float = 32f,
    val cornerRadiusDp: Float = 24f,
    val suppressSystemHeadsUp: Boolean = false,
    val notificationDurationSec: Int = 5,
    val islandEnabled: Boolean = true,
    val mediaModuleEnabled: Boolean = true,
    val mediaOutputButtonEnabled: Boolean = true,
    val notificationModuleEnabled: Boolean = true,
    val notificationQuickReplyEnabled: Boolean = true,
    val ongoingActivitiesEnabled: Boolean = true,
    val splitIslandEnabled: Boolean = true,
    val hardwareFeedbackEnabled: Boolean = true,
    val hideInFullscreenEnabled: Boolean = true,
    val hideInLandscapeEnabled: Boolean = true
)

class IslandConfigStore(private val context: Context) {
    private object Keys {
        val OFFSET_X = floatPreferencesKey("island_offset_x")
        val OFFSET_Y = floatPreferencesKey("island_offset_y")
        val WIDTH_DP = floatPreferencesKey("island_width_dp")
        val HEIGHT_DP = floatPreferencesKey("island_height_dp")
        val CORNER_DP = floatPreferencesKey("island_corner_dp")
        val SUPPRESS_HEADS_UP = booleanPreferencesKey("suppress_system_heads_up")
        val NOTIFICATION_DURATION_SEC = intPreferencesKey("island_notification_duration_sec")
        val ISLAND_ENABLED = booleanPreferencesKey("island_enabled")
        val MEDIA_MODULE_ENABLED = booleanPreferencesKey("media_module_enabled")
        val MEDIA_OUTPUT_BUTTON_ENABLED = booleanPreferencesKey("media_output_button_enabled")
        val NOTIFICATION_MODULE_ENABLED = booleanPreferencesKey("notification_module_enabled")
        val NOTIFICATION_QUICK_REPLY_ENABLED = booleanPreferencesKey("notification_quick_reply_enabled")
        val ONGOING_ACTIVITIES_ENABLED = booleanPreferencesKey("ongoing_activities_enabled")
        val SPLIT_ISLAND_ENABLED = booleanPreferencesKey("split_island_enabled")
        val HARDWARE_FEEDBACK_ENABLED = booleanPreferencesKey("hardware_feedback_enabled")
        val HIDE_IN_FULLSCREEN_ENABLED = booleanPreferencesKey("hide_in_fullscreen_enabled")
        val HIDE_IN_LANDSCAPE_ENABLED = booleanPreferencesKey("hide_in_landscape_enabled")
    }

    val configFlow: Flow<IslandConfig> = context.dataStore.data.map { prefs ->
        IslandConfig(
            offsetX = prefs[Keys.OFFSET_X] ?: 0f,
            offsetY = prefs[Keys.OFFSET_Y] ?: 10f,
            widthDp = prefs[Keys.WIDTH_DP] ?: 116f,
            heightDp = prefs[Keys.HEIGHT_DP] ?: 32f,
            cornerRadiusDp = prefs[Keys.CORNER_DP] ?: 24f,
            suppressSystemHeadsUp = prefs[Keys.SUPPRESS_HEADS_UP] ?: false,
            notificationDurationSec = (prefs[Keys.NOTIFICATION_DURATION_SEC] ?: 5).coerceIn(2, 15),
            islandEnabled = prefs[Keys.ISLAND_ENABLED] ?: true,
            mediaModuleEnabled = prefs[Keys.MEDIA_MODULE_ENABLED] ?: true,
            mediaOutputButtonEnabled = prefs[Keys.MEDIA_OUTPUT_BUTTON_ENABLED] ?: true,
            notificationModuleEnabled = prefs[Keys.NOTIFICATION_MODULE_ENABLED] ?: true,
            notificationQuickReplyEnabled = prefs[Keys.NOTIFICATION_QUICK_REPLY_ENABLED] ?: true,
            ongoingActivitiesEnabled = prefs[Keys.ONGOING_ACTIVITIES_ENABLED] ?: true,
            splitIslandEnabled = prefs[Keys.SPLIT_ISLAND_ENABLED] ?: true,
            hardwareFeedbackEnabled = prefs[Keys.HARDWARE_FEEDBACK_ENABLED] ?: true,
            hideInFullscreenEnabled = prefs[Keys.HIDE_IN_FULLSCREEN_ENABLED] ?: true,
            hideInLandscapeEnabled = prefs[Keys.HIDE_IN_LANDSCAPE_ENABLED] ?: true
        )
    }

    suspend fun update(config: IslandConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFSET_X] = config.offsetX
            prefs[Keys.OFFSET_Y] = config.offsetY
            prefs[Keys.WIDTH_DP] = config.widthDp
            prefs[Keys.HEIGHT_DP] = config.heightDp
            prefs[Keys.CORNER_DP] = config.cornerRadiusDp
            prefs[Keys.SUPPRESS_HEADS_UP] = config.suppressSystemHeadsUp
            prefs[Keys.NOTIFICATION_DURATION_SEC] = config.notificationDurationSec.coerceIn(2, 15)
            prefs[Keys.ISLAND_ENABLED] = config.islandEnabled
            prefs[Keys.MEDIA_MODULE_ENABLED] = config.mediaModuleEnabled
            prefs[Keys.MEDIA_OUTPUT_BUTTON_ENABLED] = config.mediaOutputButtonEnabled
            prefs[Keys.NOTIFICATION_MODULE_ENABLED] = config.notificationModuleEnabled
            prefs[Keys.NOTIFICATION_QUICK_REPLY_ENABLED] = config.notificationQuickReplyEnabled
            prefs[Keys.ONGOING_ACTIVITIES_ENABLED] = config.ongoingActivitiesEnabled
            prefs[Keys.SPLIT_ISLAND_ENABLED] = config.splitIslandEnabled
            prefs[Keys.HARDWARE_FEEDBACK_ENABLED] = config.hardwareFeedbackEnabled
            prefs[Keys.HIDE_IN_FULLSCREEN_ENABLED] = config.hideInFullscreenEnabled
            prefs[Keys.HIDE_IN_LANDSCAPE_ENABLED] = config.hideInLandscapeEnabled
        }
    }
}
