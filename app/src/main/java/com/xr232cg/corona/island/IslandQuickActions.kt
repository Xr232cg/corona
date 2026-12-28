package com.xr232cg.corona.island

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.xr232cg.corona.R

class IslandQuickActions(
    context: Context,
    private val onGlobalAction: (Int) -> Boolean,
    private val onBriefFocusAction: (() -> Unit) -> Unit,
    private val onCloseRequested: () -> Unit
) : LinearLayout(context) {

    private var localizedCtx: Context = context
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val clipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    private var torchCameraId: String? = null
    private var isTorchOn = false
    private var lastClipboardText: String = ""

    private val titleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
    }

    private val closeBtn = TextView(context).apply {
        text = "✕"
        setTextColor(Color.WHITE)
        textSize = 12f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dpToPx(8f), dpToPx(2f), dpToPx(8f), dpToPx(2f))
        setOnClickListener { onCloseRequested() }
    }

    private val torchBtn = makeActionChip { toggleTorch() }
    private val screenshotBtn = makeActionChip { takeScreenshot() }
    private val lockBtn = makeActionChip { lockScreen() }
    private val cameraBtn = makeActionChip { openCamera() }
    private val soundModeBtn = makeActionChip { cycleSoundMode() }
    private val clipboardRow = TextView(context).apply {
        setTextColor(Color.parseColor("#E6FFFFFF"))
        textSize = 12f
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#24FFFFFF"))
            cornerRadius = dpToPx(10f).toFloat()
        }
        setPadding(dpToPx(12f), dpToPx(8f), dpToPx(12f), dpToPx(8f))
        setOnClickListener { handleClipboardClick() }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                isTorchOn = enabled
                updateTorchChipStyle()
            }
        }
    }

    init {
        orientation = VERTICAL
        resolveTorchCameraId()
        runCatching { cameraManager?.registerTorchCallback(torchCallback, mainHandler) }

        val headerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(closeBtn)

        val row1 = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row1.addView(torchBtn, chipLp(endMargin = dpToPx(6f)))
        row1.addView(screenshotBtn, chipLp(endMargin = dpToPx(6f)))
        row1.addView(lockBtn, chipLp(endMargin = 0))

        val row2 = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row2.addView(cameraBtn, chipLp(endMargin = dpToPx(6f)))
        row2.addView(soundModeBtn, chipLp(endMargin = 0))

        addView(headerRow)
        addView(row1, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dpToPx(8f)
        })
        addView(row2, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dpToPx(6f)
        })
        addView(clipboardRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dpToPx(8f)
        })

        refreshLocalizedTexts(context)
    }

    fun refreshLocalizedTexts(localizedContext: Context) {
        localizedCtx = localizedContext
        titleView.text = localizedContext.getString(R.string.qa_title)
        torchBtn.text = localizedContext.getString(R.string.qa_torch)
        screenshotBtn.text = localizedContext.getString(R.string.qa_screenshot)
        lockBtn.text = localizedContext.getString(R.string.qa_lock_screen)
        cameraBtn.text = localizedContext.getString(R.string.qa_camera)
        updateSoundModeLabel()
        updateTorchChipStyle()
        updateClipboardLabel()
    }

    fun onOpened() {
        updateSoundModeLabel()
        updateTorchChipStyle()
        refreshClipboardWithFocus()
    }

    fun release() {
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
    }

    private fun resolveTorchCameraId() {
        val cm = cameraManager ?: return
        runCatching {
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                    torchCameraId = id
                    return
                }
            }
            torchCameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }
    }

    private fun toggleTorch() {
        val cm = cameraManager
        val id = torchCameraId
        if (cm == null || id == null) {
            Toast.makeText(context, localizedCtx.getString(R.string.qa_torch_unavailable), Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val next = !isTorchOn
            cm.setTorchMode(id, next)
            isTorchOn = next
            updateTorchChipStyle()
        }.onFailure {
            Toast.makeText(context, localizedCtx.getString(R.string.qa_torch_unavailable), Toast.LENGTH_SHORT).show()
        }
    }

    private fun takeScreenshot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Toast.makeText(context, localizedCtx.getString(R.string.qa_requires_api28), Toast.LENGTH_SHORT).show()
            return
        }
        onCloseRequested()
        mainHandler.postDelayed({
            onGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
        }, 180L)
    }

    private fun lockScreen() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Toast.makeText(context, localizedCtx.getString(R.string.qa_requires_api28), Toast.LENGTH_SHORT).show()
            return
        }
        onCloseRequested()
        onGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    }

    private fun openCamera() {
        onCloseRequested()
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!started) {
            Toast.makeText(context, localizedCtx.getString(R.string.qa_camera_unavailable), Toast.LENGTH_SHORT).show()
        }
    }

    private fun cycleSoundMode() {
        val am = audioManager ?: return
        val nextMode = when (am.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        if (nextMode == AudioManager.RINGER_MODE_SILENT &&
            notificationManager?.isNotificationPolicyAccessGranted == false
        ) {
            Toast.makeText(context, localizedCtx.getString(R.string.qa_dnd_policy_required), Toast.LENGTH_SHORT).show()
            onCloseRequested()
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }
        runCatching {
            am.ringerMode = nextMode
            updateSoundModeLabel()
        }
    }

    private fun refreshClipboardWithFocus() {
        onBriefFocusAction {
            val clipText = runCatching {
                clipboardManager?.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(context)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
            }.getOrDefault("")
            lastClipboardText = clipText
            updateClipboardLabel()
        }
    }

    private fun handleClipboardClick() {
        if (lastClipboardText.isBlank()) {
            refreshClipboardWithFocus()
            return
        }
        runCatching {
            clipboardManager?.setPrimaryClip(ClipData.newPlainText("Corona", lastClipboardText))
            Toast.makeText(context, localizedCtx.getString(R.string.qa_clipboard_copied), Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateTorchChipStyle() {
        val bg = torchBtn.background as? GradientDrawable ?: return
        bg.setColor(
            if (isTorchOn) Color.parseColor("#FF9F0A") else Color.parseColor("#2EFFFFFF")
        )
        torchBtn.setTextColor(if (isTorchOn) Color.BLACK else Color.WHITE)
    }

    private fun updateSoundModeLabel() {
        val resId = when (audioManager?.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> R.string.qa_sound_vibrate
            AudioManager.RINGER_MODE_SILENT -> R.string.qa_sound_silent
            else -> R.string.qa_sound_ring
        }
        soundModeBtn.text = localizedCtx.getString(resId)
    }

    private fun updateClipboardLabel() {
        clipboardRow.text = if (lastClipboardText.isBlank()) {
            localizedCtx.getString(R.string.qa_clipboard_empty)
        } else {
            "📋 $lastClipboardText"
        }
    }

    private fun chipLp(endMargin: Int): LayoutParams =
        LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = endMargin
        }

    private fun makeActionChip(onClick: () -> Unit): TextView =
        TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2EFFFFFF"))
                cornerRadius = dpToPx(10f).toFloat()
            }
            setPadding(dpToPx(8f), dpToPx(8f), dpToPx(8f), dpToPx(8f))
            setOnClickListener { onClick() }
        }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
