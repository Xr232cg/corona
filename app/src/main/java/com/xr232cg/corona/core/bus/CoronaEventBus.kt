package com.xr232cg.corona.core.bus

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import com.xr232cg.corona.core.model.SystemEventToast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaState(
    val hasActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val packageName: String = "",
    val sessionCount: Int = 0,
    val sessionActivity: PendingIntent? = null
)

data class NotificationReplyAction(
    val label: String,
    val remoteInput: RemoteInput,
    val actionIntent: PendingIntent
)

data class NotificationPayload(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val appIcon: Bitmap? = null,
    val bigPicture: Bitmap? = null,
    val isScreenshot: Boolean = false,
    val isClearable: Boolean = true,
    val replyAction: NotificationReplyAction? = null,
    val markReadIntent: PendingIntent? = null,
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList()
)

data class BatteryState(
    val levelPct: Int = 100,
    val isCharging: Boolean = false,
    val isFastCharging: Boolean = false
)

data class DndState(
    val isActive: Boolean = false,
    val filter: Int = 1,
    val label: String = ""
)

data class SystemModeState(
    val key: String = "",
    val title: String = "",
    val icon: Bitmap? = null,
    val isActive: Boolean = false
)

data class EdgeLightEvent(
    val id: Long,
    val color: Int
)

enum class UnlockAnimState {
    NONE,
    SCANNING,
    UNLOCKED
}

enum class AssistantWaveState {
    NONE,
    LISTENING,
    SPEAKING
}

interface MediaControlDelegate {
    fun togglePlayPause()
    fun skipToNext()
    fun skipToPrevious()
    fun seekTo(positionMs: Long)
    fun switchSession(delta: Int)
}

interface NotificationActionDelegate {
    fun dismissSystemNotification(key: String)
}

object CoronaEventBus {
    private val _mediaState = MutableStateFlow(MediaState())
    val mediaState: StateFlow<MediaState> = _mediaState.asStateFlow()

    private val _activeNotification = MutableStateFlow<NotificationPayload?>(null)
    val activeNotification: StateFlow<NotificationPayload?> = _activeNotification.asStateFlow()

    private val _ongoingActivities = MutableStateFlow<List<IslandActivity>>(emptyList())
    val ongoingActivities: StateFlow<List<IslandActivity>> = _ongoingActivities.asStateFlow()

    private val _systemEventToast = MutableStateFlow<SystemEventToast?>(null)
    val systemEventToast: StateFlow<SystemEventToast?> = _systemEventToast.asStateFlow()

    private val _isLandscapeOrFullscreen = MutableStateFlow(false)
    val isLandscapeOrFullscreen: StateFlow<Boolean> = _isLandscapeOrFullscreen.asStateFlow()

    private val _batteryState = MutableStateFlow(BatteryState())
    val batteryState: StateFlow<BatteryState> = _batteryState.asStateFlow()

    private val _dndState = MutableStateFlow(DndState())
    val dndState: StateFlow<DndState> = _dndState.asStateFlow()

    private val _systemModeState = MutableStateFlow(SystemModeState())
    val systemModeState: StateFlow<SystemModeState> = _systemModeState.asStateFlow()

    private val _edgeLightEvent = MutableStateFlow<EdgeLightEvent?>(null)
    val edgeLightEvent: StateFlow<EdgeLightEvent?> = _edgeLightEvent.asStateFlow()

    private val _unlockAnimState = MutableStateFlow(UnlockAnimState.NONE)
    val unlockAnimState: StateFlow<UnlockAnimState> = _unlockAnimState.asStateFlow()

    private val _assistantWaveState = MutableStateFlow(AssistantWaveState.NONE)
    val assistantWaveState: StateFlow<AssistantWaveState> = _assistantWaveState.asStateFlow()

    private val _systemRecordingActive = MutableStateFlow(false)
    val systemRecordingActive: StateFlow<Boolean> = _systemRecordingActive.asStateFlow()

    private val _piePaused = MutableStateFlow(false)
    val piePaused: StateFlow<Boolean> = _piePaused.asStateFlow()

    private val _imeVisible = MutableStateFlow(false)
    val imeVisible: StateFlow<Boolean> = _imeVisible.asStateFlow()

    private val _imeHeightPx = MutableStateFlow(0)
    val imeHeightPx: StateFlow<Int> = _imeHeightPx.asStateFlow()

    @Volatile
    var mediaControlDelegate: MediaControlDelegate? = null

    @Volatile
    var notificationActionDelegate: NotificationActionDelegate? = null

    @Volatile
    var latestConfig: IslandConfig = IslandConfig()

    fun updateMediaState(state: MediaState) {
        _mediaState.value = state
    }

    fun postNotification(payload: NotificationPayload) {
        _activeNotification.value = payload
    }

    fun dismissNotification(key: String? = null) {
        val current = _activeNotification.value ?: return
        if (key == null || current.key == key) {
            _activeNotification.value = null
        }
    }

    fun upsertActivity(activity: IslandActivity) {
        val current = _ongoingActivities.value.filterNot { it.key == activity.key }
        _ongoingActivities.value = (current + activity).sortedWith(
            compareByDescending<IslandActivity> { it.type.priority }
                .thenByDescending { it.updatedAt }
        )
    }

    fun removeActivity(key: String) {
        val current = _ongoingActivities.value
        if (current.any { it.key == key }) {
            _ongoingActivities.value = current.filterNot { it.key == key }
        }
    }

    fun clearActivities() {
        if (_ongoingActivities.value.isNotEmpty()) {
            _ongoingActivities.value = emptyList()
        }
    }

    fun postSystemToast(toast: SystemEventToast) {
        _systemEventToast.value = toast
    }

    fun clearSystemToast(id: Long? = null) {
        val current = _systemEventToast.value ?: return
        if (id == null || current.id == id) {
            _systemEventToast.value = null
        }
    }

    fun updateLandscapeOrFullscreen(hidden: Boolean) {
        _isLandscapeOrFullscreen.value = hidden
    }

    fun updateBatteryState(state: BatteryState) {
        _batteryState.value = state
    }

    fun updateDndState(state: DndState) {
        _dndState.value = state
    }

    fun updateSystemModeState(state: SystemModeState) {
        _systemModeState.value = state
    }

    fun triggerEdgeLight(color: Int) {
        _edgeLightEvent.value = EdgeLightEvent(
            id = System.nanoTime(),
            color = color
        )
    }

    fun clearEdgeLight(id: Long? = null) {
        val current = _edgeLightEvent.value ?: return
        if (id == null || current.id == id) {
            _edgeLightEvent.value = null
        }
    }

    fun updateUnlockAnimState(state: UnlockAnimState) {
        _unlockAnimState.value = state
    }

    fun updateAssistantWaveState(state: AssistantWaveState) {
        _assistantWaveState.value = state
    }

    fun updateSystemRecordingActive(active: Boolean) {
        _systemRecordingActive.value = active
    }

    fun setPiePaused(paused: Boolean) {
        _piePaused.value = paused
    }

    fun updateImeState(visible: Boolean, heightPx: Int) {
        _imeVisible.value = visible
        _imeHeightPx.value = heightPx.coerceAtLeast(0)
    }
}
