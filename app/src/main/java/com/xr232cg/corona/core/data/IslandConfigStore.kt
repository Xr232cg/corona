package com.xr232cg.corona.core.data

import android.content.Context
import android.graphics.Color
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xr232cg.corona.core.i18n.CoronaLocale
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
    val mediaBlurBackgroundEnabled: Boolean = true,
    val mediaBlurRadius: Float = 48f,
    val mediaRightTapPlayPauseEnabled: Boolean = true,
    val notificationModuleEnabled: Boolean = true,
    val notificationQuickReplyEnabled: Boolean = true,
    val ongoingActivitiesEnabled: Boolean = true,
    val splitIslandEnabled: Boolean = true,
    val splitPillSide: String = "LEFT",
    val hardwareFeedbackEnabled: Boolean = true,
    val hideInFullscreenEnabled: Boolean = true,
    val hideInLandscapeEnabled: Boolean = true,
    val appLanguage: String = CoronaLocale.MODE_SYSTEM,
    val energyRingEnabled: Boolean = false,
    val energyRingThicknessDp: Float = 2.5f,
    val edgeLightingEnabled: Boolean = false,
    val edgeLightingDurationMs: Long = 2000L,
    val islandLongPressAction: String = "OPEN_APP",
    val accentColorMode: String = "DYNAMIC",
    val customAccentColor: Int = Color.parseColor("#0A84FF"),
    val capsuleBorderGlowEnabled: Boolean = false,
    val mediaProgressStyle: String = "WAVE",
    val idleTapBounceEnabled: Boolean = true,
    val unlockAnimEnabled: Boolean = true,
    val assistantWaveformEnabled: Boolean = true,
    val mediaOutputMode: String = "SAMSUNG_DIRECT",
    val notifFilterMode: String = "ALL",
    val notifFilterPackages: Set<String> = emptySet(),
    val notifFilterIncludeSystem: Boolean = false,
    val notifFilterProtectCritical: Boolean = true,
    val notifTapAnywhereToClose: Boolean = true,
    val notifTapCloseScope: String = "CARD_AND_OUTSIDE",
    val notifSwipeUpCollapse: Boolean = true,
    val notifSwipeHorizontalDismiss: Boolean = true,
    val notifSwipeDismissFromSystem: Boolean = false,
    val compactSystemEventsEnabled: Boolean = true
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
        val MEDIA_BLUR_BG_ENABLED = booleanPreferencesKey("media_blur_background_enabled")
        val MEDIA_BLUR_RADIUS = floatPreferencesKey("media_blur_radius")
        val MEDIA_RIGHT_TAP_PLAY_PAUSE_ENABLED = booleanPreferencesKey("media_right_tap_play_pause_enabled")
        val NOTIFICATION_MODULE_ENABLED = booleanPreferencesKey("notification_module_enabled")
        val NOTIFICATION_QUICK_REPLY_ENABLED = booleanPreferencesKey("notification_quick_reply_enabled")
        val ONGOING_ACTIVITIES_ENABLED = booleanPreferencesKey("ongoing_activities_enabled")
        val SPLIT_ISLAND_ENABLED = booleanPreferencesKey("split_island_enabled")
        val SPLIT_PILL_SIDE = stringPreferencesKey("split_pill_side")
        val HARDWARE_FEEDBACK_ENABLED = booleanPreferencesKey("hardware_feedback_enabled")
        val HIDE_IN_FULLSCREEN_ENABLED = booleanPreferencesKey("hide_in_fullscreen_enabled")
        val HIDE_IN_LANDSCAPE_ENABLED = booleanPreferencesKey("hide_in_landscape_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val ENERGY_RING_ENABLED = booleanPreferencesKey("energy_ring_enabled")
        val ENERGY_RING_THICKNESS_DP = floatPreferencesKey("energy_ring_thickness_dp")
        val EDGE_LIGHTING_ENABLED = booleanPreferencesKey("edge_lighting_enabled")
        val EDGE_LIGHTING_DURATION_MS = longPreferencesKey("edge_lighting_duration_ms")
        val ISLAND_LONG_PRESS_ACTION = stringPreferencesKey("island_long_press_action")
        val ACCENT_COLOR_MODE = stringPreferencesKey("accent_color_mode")
        val CUSTOM_ACCENT_COLOR = intPreferencesKey("custom_accent_color")
        val CAPSULE_BORDER_GLOW_ENABLED = booleanPreferencesKey("capsule_border_glow_enabled")
        val MEDIA_PROGRESS_STYLE = stringPreferencesKey("media_progress_style")
        val IDLE_TAP_BOUNCE_ENABLED = booleanPreferencesKey("idle_tap_bounce_enabled")
        val UNLOCK_ANIM_ENABLED = booleanPreferencesKey("unlock_anim_enabled")
        val ASSISTANT_WAVEFORM_ENABLED = booleanPreferencesKey("assistant_waveform_enabled")
        val MEDIA_OUTPUT_MODE = stringPreferencesKey("media_output_mode")
        val NOTIF_FILTER_MODE = stringPreferencesKey("notif_filter_mode")
        val NOTIF_FILTER_PACKAGES = stringSetPreferencesKey("notif_filter_packages")
        val NOTIF_FILTER_INCLUDE_SYSTEM = booleanPreferencesKey("notif_filter_include_system")
        val NOTIF_FILTER_PROTECT_CRITICAL = booleanPreferencesKey("notif_filter_protect_critical")
        val NOTIF_TAP_ANYWHERE_TO_CLOSE = booleanPreferencesKey("notif_tap_anywhere_to_close")
        val NOTIF_TAP_CLOSE_SCOPE = stringPreferencesKey("notif_tap_close_scope")
        val NOTIF_SWIPE_UP_COLLAPSE = booleanPreferencesKey("notif_swipe_up_collapse")
        val NOTIF_SWIPE_HORIZONTAL_DISMISS = booleanPreferencesKey("notif_swipe_horizontal_dismiss")
        val NOTIF_SWIPE_DISMISS_FROM_SYSTEM = booleanPreferencesKey("notif_swipe_dismiss_from_system")
        val COMPACT_SYSTEM_EVENTS_ENABLED = booleanPreferencesKey("compact_system_events_enabled")
    }

    val configFlow: Flow<IslandConfig> = context.dataStore.data.map { prefs ->
        val side = prefs[Keys.SPLIT_PILL_SIDE]?.takeIf { it == "LEFT" || it == "RIGHT" } ?: "LEFT"
        val lang = prefs[Keys.APP_LANGUAGE]?.takeIf {
            it == CoronaLocale.MODE_SYSTEM || it == CoronaLocale.MODE_ZH_TW || it == CoronaLocale.MODE_EN
        } ?: CoronaLocale.MODE_SYSTEM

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
            mediaBlurBackgroundEnabled = prefs[Keys.MEDIA_BLUR_BG_ENABLED] ?: true,
            mediaBlurRadius = (prefs[Keys.MEDIA_BLUR_RADIUS] ?: 48f).coerceIn(0f, 100f),
            mediaRightTapPlayPauseEnabled = prefs[Keys.MEDIA_RIGHT_TAP_PLAY_PAUSE_ENABLED] ?: true,
            notificationModuleEnabled = prefs[Keys.NOTIFICATION_MODULE_ENABLED] ?: true,
            notificationQuickReplyEnabled = prefs[Keys.NOTIFICATION_QUICK_REPLY_ENABLED] ?: true,
            ongoingActivitiesEnabled = prefs[Keys.ONGOING_ACTIVITIES_ENABLED] ?: true,
            splitIslandEnabled = prefs[Keys.SPLIT_ISLAND_ENABLED] ?: true,
            splitPillSide = side,
            hardwareFeedbackEnabled = prefs[Keys.HARDWARE_FEEDBACK_ENABLED] ?: true,
            hideInFullscreenEnabled = prefs[Keys.HIDE_IN_FULLSCREEN_ENABLED] ?: true,
            hideInLandscapeEnabled = prefs[Keys.HIDE_IN_LANDSCAPE_ENABLED] ?: true,
            appLanguage = lang,
            energyRingEnabled = prefs[Keys.ENERGY_RING_ENABLED] ?: false,
            energyRingThicknessDp = (prefs[Keys.ENERGY_RING_THICKNESS_DP] ?: 2.5f).coerceIn(1f, 8f),
            edgeLightingEnabled = prefs[Keys.EDGE_LIGHTING_ENABLED] ?: false,
            edgeLightingDurationMs = (prefs[Keys.EDGE_LIGHTING_DURATION_MS] ?: 2000L).coerceIn(1000L, 4000L),
            islandLongPressAction = prefs[Keys.ISLAND_LONG_PRESS_ACTION]?.takeIf {
                it == "OPEN_APP" || it == "PRIMARY_ACTION" || it == "VOICE_ASSISTANT" || it == "NONE"
            } ?: "OPEN_APP",
            accentColorMode = prefs[Keys.ACCENT_COLOR_MODE]?.takeIf {
                it == "DYNAMIC" || it == "CUSTOM"
            } ?: "DYNAMIC",
            customAccentColor = prefs[Keys.CUSTOM_ACCENT_COLOR] ?: Color.parseColor("#0A84FF"),
            capsuleBorderGlowEnabled = prefs[Keys.CAPSULE_BORDER_GLOW_ENABLED] ?: false,
            mediaProgressStyle = prefs[Keys.MEDIA_PROGRESS_STYLE]?.takeIf {
                it == "WAVE" || it == "PILL"
            } ?: "WAVE",
            idleTapBounceEnabled = prefs[Keys.IDLE_TAP_BOUNCE_ENABLED] ?: true,
            unlockAnimEnabled = prefs[Keys.UNLOCK_ANIM_ENABLED] ?: true,
            assistantWaveformEnabled = prefs[Keys.ASSISTANT_WAVEFORM_ENABLED] ?: true,
            mediaOutputMode = prefs[Keys.MEDIA_OUTPUT_MODE]?.takeIf {
                it == "SAMSUNG_DIRECT" || it == "SYSTEM_SWITCHER" || it == "SAMSUNG_SHIZUKU"
            } ?: "SAMSUNG_DIRECT",
            notifFilterMode = prefs[Keys.NOTIF_FILTER_MODE]?.takeIf {
                it == "ALL" || it == "BLACKLIST" || it == "WHITELIST"
            } ?: "ALL",
            notifFilterPackages = prefs[Keys.NOTIF_FILTER_PACKAGES] ?: emptySet(),
            notifFilterIncludeSystem = prefs[Keys.NOTIF_FILTER_INCLUDE_SYSTEM] ?: false,
            notifFilterProtectCritical = prefs[Keys.NOTIF_FILTER_PROTECT_CRITICAL] ?: true,
            notifTapAnywhereToClose = prefs[Keys.NOTIF_TAP_ANYWHERE_TO_CLOSE] ?: true,
            notifTapCloseScope = prefs[Keys.NOTIF_TAP_CLOSE_SCOPE]?.takeIf {
                it == "CARD_AND_OUTSIDE" || it == "OUTSIDE_ONLY"
            } ?: "CARD_AND_OUTSIDE",
            notifSwipeUpCollapse = prefs[Keys.NOTIF_SWIPE_UP_COLLAPSE] ?: true,
            notifSwipeHorizontalDismiss = prefs[Keys.NOTIF_SWIPE_HORIZONTAL_DISMISS] ?: true,
            notifSwipeDismissFromSystem = prefs[Keys.NOTIF_SWIPE_DISMISS_FROM_SYSTEM] ?: false,
            compactSystemEventsEnabled = prefs[Keys.COMPACT_SYSTEM_EVENTS_ENABLED] ?: true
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
            prefs[Keys.MEDIA_BLUR_BG_ENABLED] = config.mediaBlurBackgroundEnabled
            prefs[Keys.MEDIA_BLUR_RADIUS] = config.mediaBlurRadius.coerceIn(0f, 100f)
            prefs[Keys.MEDIA_RIGHT_TAP_PLAY_PAUSE_ENABLED] = config.mediaRightTapPlayPauseEnabled
            prefs[Keys.NOTIFICATION_MODULE_ENABLED] = config.notificationModuleEnabled
            prefs[Keys.NOTIFICATION_QUICK_REPLY_ENABLED] = config.notificationQuickReplyEnabled
            prefs[Keys.ONGOING_ACTIVITIES_ENABLED] = config.ongoingActivitiesEnabled
            prefs[Keys.SPLIT_ISLAND_ENABLED] = config.splitIslandEnabled
            prefs[Keys.SPLIT_PILL_SIDE] = if (config.splitPillSide == "RIGHT") "RIGHT" else "LEFT"
            prefs[Keys.HARDWARE_FEEDBACK_ENABLED] = config.hardwareFeedbackEnabled
            prefs[Keys.HIDE_IN_FULLSCREEN_ENABLED] = config.hideInFullscreenEnabled
            prefs[Keys.HIDE_IN_LANDSCAPE_ENABLED] = config.hideInLandscapeEnabled
            prefs[Keys.APP_LANGUAGE] = config.appLanguage
            prefs[Keys.ENERGY_RING_ENABLED] = config.energyRingEnabled
            prefs[Keys.ENERGY_RING_THICKNESS_DP] = config.energyRingThicknessDp.coerceIn(1f, 8f)
            prefs[Keys.EDGE_LIGHTING_ENABLED] = config.edgeLightingEnabled
            prefs[Keys.EDGE_LIGHTING_DURATION_MS] = config.edgeLightingDurationMs.coerceIn(1000L, 4000L)
            prefs[Keys.ISLAND_LONG_PRESS_ACTION] = config.islandLongPressAction
            prefs[Keys.ACCENT_COLOR_MODE] = if (config.accentColorMode == "CUSTOM") "CUSTOM" else "DYNAMIC"
            prefs[Keys.CUSTOM_ACCENT_COLOR] = config.customAccentColor
            prefs[Keys.CAPSULE_BORDER_GLOW_ENABLED] = config.capsuleBorderGlowEnabled
            prefs[Keys.MEDIA_PROGRESS_STYLE] = if (config.mediaProgressStyle == "PILL") "PILL" else "WAVE"
            prefs[Keys.IDLE_TAP_BOUNCE_ENABLED] = config.idleTapBounceEnabled
            prefs[Keys.UNLOCK_ANIM_ENABLED] = config.unlockAnimEnabled
            prefs[Keys.ASSISTANT_WAVEFORM_ENABLED] = config.assistantWaveformEnabled
            prefs[Keys.MEDIA_OUTPUT_MODE] = when (config.mediaOutputMode) {
                "SYSTEM_SWITCHER", "SAMSUNG_SHIZUKU" -> config.mediaOutputMode
                else -> "SAMSUNG_DIRECT"
            }
            prefs[Keys.NOTIF_FILTER_MODE] = when (config.notifFilterMode) {
                "BLACKLIST", "WHITELIST" -> config.notifFilterMode
                else -> "ALL"
            }
            prefs[Keys.NOTIF_FILTER_PACKAGES] = config.notifFilterPackages
            prefs[Keys.NOTIF_FILTER_INCLUDE_SYSTEM] = config.notifFilterIncludeSystem
            prefs[Keys.NOTIF_FILTER_PROTECT_CRITICAL] = config.notifFilterProtectCritical
            prefs[Keys.NOTIF_TAP_ANYWHERE_TO_CLOSE] = config.notifTapAnywhereToClose
            prefs[Keys.NOTIF_TAP_CLOSE_SCOPE] = if (config.notifTapCloseScope == "OUTSIDE_ONLY") "OUTSIDE_ONLY" else "CARD_AND_OUTSIDE"
            prefs[Keys.NOTIF_SWIPE_UP_COLLAPSE] = config.notifSwipeUpCollapse
            prefs[Keys.NOTIF_SWIPE_HORIZONTAL_DISMISS] = config.notifSwipeHorizontalDismiss
            prefs[Keys.NOTIF_SWIPE_DISMISS_FROM_SYSTEM] = config.notifSwipeDismissFromSystem
            prefs[Keys.COMPACT_SYSTEM_EVENTS_ENABLED] = config.compactSystemEventsEnabled
        }
    }
}
