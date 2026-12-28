package com.xr232cg.corona.services

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log

class OutputSwitcherActivity : Activity() {

    companion object {
        private const val TAG = "OutputSwitcher"
    }

    private val handler = Handler(Looper.getMainLooper())
    private var launchedOnce = false
    private val finishRunnable = Runnable {
        if (!isFinishing && !isDestroyed) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun onResume() {
        super.onResume()
        if (launchedOnce) return
        launchedOnce = true
        window.decorView.post {
            var shown = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                shown = runCatching {
                    val router = MediaRouter2.getInstance(this)
                    router.showSystemOutputSwitcher()
                }.onFailure {
                    Log.w(TAG, "MediaRouter2.showSystemOutputSwitcher() failed", it)
                }.getOrDefault(false)
            }
            Log.d(TAG, "OutputSwitcherActivity showSystemOutputSwitcher sdk=${Build.VERSION.SDK_INT} shown=$shown")
            if (shown) {
                handler.postDelayed(finishRunnable, 150L)
            } else {
                fallbackToVolumePanelOrSlider()
                finish()
            }
        }
    }

    private fun fallbackToVolumePanelOrSlider() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val started = runCatching {
                startActivity(Intent(Settings.Panel.ACTION_VOLUME))
                true
            }.getOrDefault(false)
            Log.d(TAG, "OutputSwitcherActivity fallback ACTION_VOLUME started=$started")
            if (started) return
        }
        val am = getSystemService(AUDIO_SERVICE) as? AudioManager
        am?.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )
        Log.d(TAG, "OutputSwitcherActivity fallback adjustStreamVolume FLAG_SHOW_UI")
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(finishRunnable)
        if (!isFinishing && !isDestroyed) {
            finish()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(finishRunnable)
        super.onDestroy()
    }
}
