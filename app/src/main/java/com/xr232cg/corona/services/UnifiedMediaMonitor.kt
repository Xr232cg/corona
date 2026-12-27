package com.xr232cg.corona.services

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.MediaControlDelegate
import com.xr232cg.corona.core.bus.MediaState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class UnifiedMediaMonitor(private val context: Context) : MediaControlDelegate {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent = ComponentName(context, UnifiedNotificationListener::class.java)

    private var controllers: List<MediaController> = emptyList()
    private var currentIndex = 0
    private var currentController: MediaController? = null
    private val registeredCallbacks =
        HashMap<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()

    private var tickerJob: Job? = null
    private var artLoadJob: Job? = null

    private var cachedArtUri: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var cachedAppIconPkg: String? = null
    private var cachedAppIconBitmap: Bitmap? = null

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { newControllers ->
            updateControllers(newControllers.orEmpty())
        }

    fun start() {
        CoronaEventBus.mediaControlDelegate = this
        try {
            sessionManager.addOnActiveSessionsChangedListener(
                sessionsChangedListener,
                listenerComponent,
                mainHandler
            )
            refreshSessions()
        } catch (_: SecurityException) {
            // 尚未授予通知存取權時靜默略過
        }
    }

    fun stop() {
        tickerJob?.cancel()
        artLoadJob?.cancel()
        clearArtCache()
        unregisterAllCallbacks()
        currentController = null
        try {
            sessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: Exception) {
        }
        if (CoronaEventBus.mediaControlDelegate === this) {
            CoronaEventBus.mediaControlDelegate = null
        }
        CoronaEventBus.updateMediaState(MediaState())
        scope.cancel()
    }

    private fun clearArtCache() {
        cachedArtUri = null
        cachedArtBitmap = null
        cachedAppIconPkg = null
        cachedAppIconBitmap = null
    }

    private fun unregisterAllCallbacks() {
        registeredCallbacks.values.forEach { (controller, cb) ->
            runCatching { controller.unregisterCallback(cb) }
        }
        registeredCallbacks.clear()
    }

    private fun refreshSessions() {
        try {
            updateControllers(sessionManager.getActiveSessions(listenerComponent))
        } catch (_: SecurityException) {
        }
    }

    private fun isActivePlaybackState(state: Int?): Boolean {
        return state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_BUFFERING ||
            state == PlaybackState.STATE_CONNECTING
    }

    private fun syncCallbacks(newList: List<MediaController>) {
        val activeTokens = newList.map { it.sessionToken }.toSet()
        val iterator = registeredCallbacks.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in activeTokens) {
                runCatching { entry.value.first.unregisterCallback(entry.value.second) }
                iterator.remove()
            }
        }

        newList.forEach { controller ->
            val token = controller.sessionToken
            if (!registeredCallbacks.containsKey(token)) {
                val cb = createControllerCallback(controller)
                controller.registerCallback(cb, mainHandler)
                registeredCallbacks[token] = controller to cb
            }
        }
    }

    private fun createControllerCallback(controller: MediaController): MediaController.Callback {
        return object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                val isTargetActive = isActivePlaybackState(state?.state)
                val current = currentController
                if (isTargetActive && current?.sessionToken != controller.sessionToken) {
                    val idx = controllers.indexOfFirst { it.sessionToken == controller.sessionToken }
                    if (idx >= 0) {
                        currentIndex = idx
                    }
                    selectController(controller)
                    return
                }
                if (!isTargetActive && current?.sessionToken == controller.sessionToken) {
                    val otherActiveIdx = controllers.indexOfFirst {
                        it.sessionToken != controller.sessionToken &&
                            isActivePlaybackState(it.playbackState?.state)
                    }
                    if (otherActiveIdx >= 0) {
                        currentIndex = otherActiveIdx
                        selectController(controllers[otherActiveIdx])
                        return
                    }
                }
                if (current?.sessionToken == controller.sessionToken) {
                    publishCurrentState()
                }
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                if (currentController?.sessionToken == controller.sessionToken) {
                    publishCurrentState()
                }
            }

            override fun onSessionDestroyed() {
                refreshSessions()
            }
        }
    }

    private fun updateControllers(newList: List<MediaController>) {
        val previousToken = currentController?.sessionToken
        controllers = newList
        syncCallbacks(newList)

        if (controllers.isEmpty()) {
            currentController = null
            currentIndex = 0
            tickerJob?.cancel()
            artLoadJob?.cancel()
            clearArtCache()
            CoronaEventBus.updateMediaState(MediaState())
            return
        }

        val activeIdx = controllers.indexOfFirst {
            isActivePlaybackState(it.playbackState?.state)
        }
        val prevIdx = if (previousToken != null) {
            controllers.indexOfFirst { it.sessionToken == previousToken }
        } else -1

        currentIndex = when {
            activeIdx >= 0 -> activeIdx
            prevIdx >= 0 -> prevIdx
            else -> 0
        }
        selectController(controllers[currentIndex])
    }

    private fun selectController(controller: MediaController) {
        if (currentController?.sessionToken != controller.sessionToken) {
            currentController = controller
            artLoadJob?.cancel()
            cachedArtUri = null
            cachedArtBitmap = null
        }
        publishCurrentState()
    }

    private fun publishCurrentState() {
        val controller = currentController
        if (controller == null) {
            tickerJob?.cancel()
            artLoadJob?.cancel()
            CoronaEventBus.updateMediaState(MediaState())
            return
        }

        val playbackState = controller.playbackState
        val metadata = controller.metadata
        val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING
        val isBuffering = playbackState?.state == PlaybackState.STATE_BUFFERING ||
            playbackState?.state == PlaybackState.STATE_CONNECTING
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val pkg = controller.packageName
        val token = controller.sessionToken

        val directBitmap = (metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON))
            ?.let { scaleBitmapIfNeeded(it, 192) }

        var resolvedArt: Bitmap? = directBitmap
        if (resolvedArt == null) {
            val artUri = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)

            if (!artUri.isNullOrBlank()) {
                if (artUri == cachedArtUri && cachedArtBitmap != null) {
                    resolvedArt = cachedArtBitmap
                } else if (artUri != cachedArtUri) {
                    cachedArtUri = artUri
                    cachedArtBitmap = null
                    loadArtAsync(artUri, token, pkg)
                }
            } else {
                cachedArtUri = null
                cachedArtBitmap = null
                artLoadJob?.cancel()
            }
        } else {
            cachedArtUri = null
            cachedArtBitmap = null
            artLoadJob?.cancel()
        }

        if (resolvedArt == null) {
            resolvedArt = getAppIconBitmap(pkg)
        }

        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val positionMs = computePosition(playbackState, durationMs)

        CoronaEventBus.updateMediaState(
            MediaState(
                hasActiveSession = true,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                title = title,
                artist = artist,
                albumArt = resolvedArt,
                durationMs = durationMs,
                positionMs = positionMs,
                packageName = pkg,
                sessionCount = controllers.size,
                sessionActivity = controller.sessionActivity
            )
        )

        if (isPlaying) {
            startTicker()
        } else {
            tickerJob?.cancel()
        }
    }

    private fun loadArtAsync(uriString: String, token: MediaSession.Token, pkg: String) {
        artLoadJob?.cancel()
        artLoadJob = scope.launch(Dispatchers.IO) {
            val bmp = decodeBitmapFromUri(uriString)?.let { scaleBitmapIfNeeded(it, 192) } ?: return@launch
            withContext(Dispatchers.Main.immediate) {
                if (cachedArtUri == uriString && currentController?.sessionToken == token) {
                    cachedArtBitmap = bmp
                    val current = CoronaEventBus.mediaState.value
                    if (current.hasActiveSession && current.packageName == pkg) {
                        CoronaEventBus.updateMediaState(current.copy(albumArt = bmp))
                    }
                }
            }
        }
    }

    private fun decodeBitmapFromUri(uriString: String): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            when (uri.scheme?.lowercase()) {
                "http", "https" -> {
                    val conn = (URL(uriString).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 3000
                        readTimeout = 3000
                        doInput = true
                    }
                    try {
                        conn.connect()
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { BitmapFactory.decodeStream(it) }
                        } else null
                    } finally {
                        conn.disconnect()
                    }
                }
                else -> {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getAppIconBitmap(pkg: String): Bitmap? {
        if (cachedAppIconPkg == pkg && cachedAppIconBitmap != null) {
            return cachedAppIconBitmap
        }
        val bmp = runCatching {
            val drawable = context.packageManager.getApplicationIcon(pkg)
            val size = 192
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
        cachedAppIconPkg = pkg
        cachedAppIconBitmap = bmp
        return bmp
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val controller = currentController ?: break
                val state = controller.playbackState ?: break
                if (state.state != PlaybackState.STATE_PLAYING) break
                val current = CoronaEventBus.mediaState.value
                val newPos = computePosition(state, current.durationMs)
                if (newPos != current.positionMs) {
                    CoronaEventBus.updateMediaState(current.copy(positionMs = newPos))
                }
            }
        }
    }

    private fun computePosition(state: PlaybackState?, durationMs: Long): Long {
        if (state == null) return 0L
        var pos = state.position
        if (state.state == PlaybackState.STATE_PLAYING && state.lastPositionUpdateTime > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
            pos += (elapsed * state.playbackSpeed).toLong()
        }
        return if (durationMs > 0L) pos.coerceIn(0L, durationMs) else pos.coerceAtLeast(0L)
    }

    private fun scaleBitmapIfNeeded(src: Bitmap, maxSize: Int): Bitmap {
        if (src.width <= maxSize && src.height <= maxSize) return src
        val ratio = minOf(maxSize.toFloat() / src.width, maxSize.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    override fun togglePlayPause() {
        val controller = currentController ?: return
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    override fun skipToNext() {
        currentController?.transportControls?.skipToNext()
    }

    override fun skipToPrevious() {
        currentController?.transportControls?.skipToPrevious()
    }

    override fun seekTo(positionMs: Long) {
        currentController?.transportControls?.seekTo(positionMs)
    }

    override fun switchSession(delta: Int) {
        if (controllers.size <= 1) return
        currentIndex = ((currentIndex + delta) % controllers.size + controllers.size) % controllers.size
        selectController(controllers[currentIndex])
    }
}
