package com.xr232cg.corona.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xr232cg.corona.R
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.services.ShizukuBridge
import com.xr232cg.corona.services.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeaturesTab(
    config: IslandConfig,
    writeSecureGranted: Boolean,
    bluetoothConnectGranted: Boolean,
    onShizukuGranted: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onLanguageSelected: (String) -> Unit,
    onUpdateConfig: (IslandConfig) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var showAppPickerDialog by remember { mutableStateOf(false) }
    val shizukuStatus by ShizukuBridge.statusFlow.collectAsState()
    var localWriteSecure by remember(writeSecureGranted) { mutableStateOf(writeSecureGranted) }
    var verifyMessage by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner, context) {
        ShizukuBridge.ensureListenersRegistered(context)
        ShizukuBridge.setPermissionResultCallback { granted ->
            if (granted) {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                    }
                    localWriteSecure = ok || ShizukuBridge.hasWriteSecureSettingsPermission(context)
                    onShizukuGranted(localWriteSecure)
                    val msg = context.getString(
                        if (localWriteSecure) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                    )
                    verifyMessage = if (localWriteSecure) "" else msg
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            } else {
                verifyMessage = context.getString(R.string.features_shizuku_hint_open)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val st = ShizukuBridge.refreshStatus(context)
                val hasPerm = ShizukuBridge.hasWriteSecureSettingsPermission(context)
                localWriteSecure = hasPerm
                onShizukuGranted(hasPerm)
                if (hasPerm || st == ShizukuStatus.AUTHORIZED) {
                    verifyMessage = ""
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ShizukuBridge.setPermissionResultCallback(null)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_media_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_enable),
                    subtitle = context.getString(R.string.features_media_enable_sub),
                    checked = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaModuleEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_blur),
                    subtitle = context.getString(R.string.features_media_blur_sub),
                    checked = config.mediaBlurBackgroundEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaBlurBackgroundEnabled = it)) }
                )
                if (config.mediaModuleEnabled && config.mediaBlurBackgroundEnabled) {
                    ConfigSlider(
                        label = context.getString(
                            R.string.features_media_blur_radius,
                            config.mediaBlurRadius.toInt()
                        ),
                        value = config.mediaBlurRadius,
                        range = 0f..100f
                    ) {
                        onUpdateConfig(config.copy(mediaBlurRadius = it.coerceIn(0f, 100f)))
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.features_media_right_tap),
                    subtitle = context.getString(R.string.features_media_right_tap_sub),
                    checked = config.mediaRightTapPlayPauseEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaRightTapPlayPauseEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_output),
                    subtitle = context.getString(R.string.features_media_output_sub),
                    checked = config.mediaOutputButtonEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaOutputButtonEnabled = it)) }
                )
                if (config.mediaModuleEnabled && config.mediaOutputButtonEnabled) {
                    Text(
                        context.getString(R.string.features_output_mode_title),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LanguageChip(
                            label = context.getString(R.string.output_mode_samsung_direct),
                            selected = config.mediaOutputMode == "SAMSUNG_DIRECT",
                            onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SAMSUNG_DIRECT")) }
                        )
                        LanguageChip(
                            label = context.getString(R.string.output_mode_system_switcher),
                            selected = config.mediaOutputMode == "SYSTEM_SWITCHER",
                            onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SYSTEM_SWITCHER")) }
                        )
                        LanguageChip(
                            label = context.getString(R.string.output_mode_samsung_shizuku),
                            selected = config.mediaOutputMode == "SAMSUNG_SHIZUKU",
                            onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SAMSUNG_SHIZUKU")) }
                        )
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_long_press_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_long_press_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.long_press_open_app),
                        selected = config.islandLongPressAction == "OPEN_APP",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "OPEN_APP")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_primary_action),
                        selected = config.islandLongPressAction == "PRIMARY_ACTION",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "PRIMARY_ACTION")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_voice_assistant),
                        selected = config.islandLongPressAction == "VOICE_ASSISTANT",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "VOICE_ASSISTANT")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_none),
                        selected = config.islandLongPressAction == "NONE",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "NONE")) }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_activities_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_activities_enable),
                    subtitle = context.getString(R.string.features_activities_enable_sub),
                    checked = config.ongoingActivitiesEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(ongoingActivitiesEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_split_enable),
                    subtitle = context.getString(R.string.features_split_enable_sub),
                    checked = config.splitIslandEnabled,
                    enabled = config.ongoingActivitiesEnabled || config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(splitIslandEnabled = it)) }
                )
                Text(
                    context.getString(R.string.features_split_side),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isLeft = config.splitPillSide == "LEFT"
                    if (isLeft) {
                        FilledTonalButton(enabled = config.splitIslandEnabled, onClick = {}) {
                            Text(context.getString(R.string.features_split_left))
                        }
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "RIGHT")) }
                        ) { Text(context.getString(R.string.features_split_right)) }
                    } else {
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "LEFT")) }
                        ) { Text(context.getString(R.string.features_split_left)) }
                        FilledTonalButton(enabled = config.splitIslandEnabled, onClick = {}) {
                            Text(context.getString(R.string.features_split_right))
                        }
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_hardware_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_hardware_enable),
                    subtitle = context.getString(R.string.features_hardware_enable_sub),
                    checked = config.hardwareFeedbackEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hardwareFeedbackEnabled = it)) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Text(
                        context.getString(
                            if (bluetoothConnectGranted) R.string.features_bt_granted
                            else R.string.features_bt_denied
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!bluetoothConnectGranted) {
                        OutlinedButton(onClick = onRequestBluetoothPermission) {
                            Text(context.getString(R.string.features_bt_btn))
                        }
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_avoidance_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_hide_fullscreen),
                    subtitle = context.getString(R.string.features_hide_fullscreen_sub),
                    checked = config.hideInFullscreenEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hideInFullscreenEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_hide_landscape),
                    subtitle = context.getString(R.string.features_hide_landscape_sub),
                    checked = config.hideInLandscapeEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hideInLandscapeEnabled = it)) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_notif_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_notif_enable),
                    subtitle = context.getString(R.string.features_notif_enable_sub),
                    checked = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationModuleEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_notif_reply),
                    subtitle = context.getString(R.string.features_notif_reply_sub),
                    checked = config.notificationQuickReplyEnabled,
                    enabled = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationQuickReplyEnabled = it)) }
                )
                ConfigSlider(
                    label = context.getString(
                        R.string.features_notif_duration,
                        config.notificationDurationSec
                    ),
                    value = config.notificationDurationSec.toFloat(),
                    range = 2f..15f,
                    steps = 12
                ) {
                    onUpdateConfig(config.copy(notificationDurationSec = it.toInt().coerceIn(2, 15)))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_notif_filter_title),
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_all),
                        selected = config.notifFilterMode == "ALL",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "ALL")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_blacklist),
                        selected = config.notifFilterMode == "BLACKLIST",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "BLACKLIST")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_whitelist),
                        selected = config.notifFilterMode == "WHITELIST",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "WHITELIST")) }
                    )
                }
                ToggleRow(
                    title = context.getString(R.string.notif_filter_protect_critical),
                    subtitle = context.getString(R.string.notif_filter_protect_critical_sub),
                    checked = config.notifFilterProtectCritical,
                    onCheckedChange = { onUpdateConfig(config.copy(notifFilterProtectCritical = it)) }
                )
                OutlinedButton(
                    enabled = config.notifFilterMode != "ALL",
                    onClick = { showAppPickerDialog = true }
                ) {
                    Text(context.getString(R.string.notif_filter_edit_btn, config.notifFilterPackages.size))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_notif_gestures_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_tap_close),
                    subtitle = context.getString(R.string.notif_gesture_tap_close_sub),
                    checked = config.notifTapAnywhereToClose,
                    enabled = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notifTapAnywhereToClose = it)) }
                )
                if (config.notificationModuleEnabled && config.notifTapAnywhereToClose) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguageChip(
                            label = context.getString(R.string.notif_gesture_scope_both),
                            selected = config.notifTapCloseScope == "CARD_AND_OUTSIDE",
                            onClick = { onUpdateConfig(config.copy(notifTapCloseScope = "CARD_AND_OUTSIDE")) }
                        )
                        LanguageChip(
                            label = context.getString(R.string.notif_gesture_scope_outside),
                            selected = config.notifTapCloseScope == "OUTSIDE_ONLY",
                            onClick = { onUpdateConfig(config.copy(notifTapCloseScope = "OUTSIDE_ONLY")) }
                        )
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_swipe_up),
                    subtitle = context.getString(R.string.notif_gesture_swipe_up_sub),
                    checked = config.notifSwipeUpCollapse,
                    enabled = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeUpCollapse = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_swipe_horiz),
                    subtitle = context.getString(R.string.notif_gesture_swipe_horiz_sub),
                    checked = config.notifSwipeHorizontalDismiss,
                    enabled = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeHorizontalDismiss = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_dismiss_system),
                    subtitle = context.getString(R.string.notif_gesture_dismiss_system_sub),
                    checked = config.notifSwipeDismissFromSystem,
                    enabled = config.notificationModuleEnabled && config.notifSwipeHorizontalDismiss,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeDismissFromSystem = it)) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_language_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_language_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguageChip(
                        label = context.getString(R.string.lang_system),
                        selected = config.appLanguage == CoronaLocale.MODE_SYSTEM,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_SYSTEM) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.lang_zh_tw),
                        selected = config.appLanguage == CoronaLocale.MODE_ZH_TW,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_ZH_TW) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.lang_en),
                        selected = config.appLanguage == CoronaLocale.MODE_EN,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_EN) }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_advanced_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_advanced_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val secStatus = context.getString(
                    if (localWriteSecure) R.string.status_granted else R.string.status_not_granted
                )
                val shizukuStatusText = context.getString(
                    when (shizukuStatus) {
                        ShizukuStatus.NOT_INSTALLED -> R.string.shizuku_status_not_installed
                        ShizukuStatus.BINDER_DEAD -> R.string.shizuku_status_binder_dead
                        ShizukuStatus.NOT_AUTHORIZED -> R.string.shizuku_status_not_authorized
                        ShizukuStatus.AUTHORIZED -> R.string.shizuku_status_authorized
                    }
                )
                Text(
                    context.getString(R.string.features_adb_status_line, secStatus),
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val (ok, detail) = ShizukuBridge.verifyWriteSecureSettingsActive(context)
                            localWriteSecure = ok
                            onShizukuGranted(ok)
                            val msg = context.getString(
                                if (ok) R.string.features_verify_ok else R.string.features_verify_fail,
                                detail
                            )
                            verifyMessage = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    ) { Text(context.getString(R.string.features_verify_adb_btn)) }

                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val cmd = ShizukuBridge.adbGrantCommand(context)
                            cm.setPrimaryClip(ClipData.newPlainText("ADB Command", cmd))
                            Toast.makeText(
                                context,
                                context.getString(R.string.features_adb_copied),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) { Text(context.getString(R.string.features_adb_btn)) }
                }

                Text(
                    context.getString(R.string.features_shizuku_status_line, shizukuStatusText),
                    style = MaterialTheme.typography.bodySmall
                )
                if (verifyMessage.isNotBlank()) {
                    Text(
                        verifyMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            val st = ShizukuBridge.refreshStatus(context)
                            when (st) {
                                ShizukuStatus.AUTHORIZED -> {
                                    verifyMessage = ""
                                    scope.launch {
                                        val granted = withContext(Dispatchers.IO) {
                                            ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                                        }
                                        localWriteSecure = granted || ShizukuBridge.hasWriteSecureSettingsPermission(context)
                                        onShizukuGranted(localWriteSecure)
                                        val msg = context.getString(
                                            if (localWriteSecure) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                                        )
                                        verifyMessage = if (localWriteSecure) "" else msg
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                                ShizukuStatus.NOT_AUTHORIZED -> {
                                    verifyMessage = ""
                                    val started = ShizukuBridge.requestShizukuPermission(context)
                                    if (!started) {
                                        verifyMessage = context.getString(R.string.features_shizuku_hint_open)
                                    }
                                }
                                else -> {
                                    verifyMessage = context.getString(R.string.features_shizuku_hint_open)
                                }
                            }
                        }
                    ) { Text(context.getString(R.string.features_shizuku_retry_btn)) }

                    OutlinedButton(
                        onClick = {
                            val opened = ShizukuBridge.openShizukuApp(context)
                            if (!opened) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.shizuku_status_not_installed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    ) { Text(context.getString(R.string.features_open_shizuku_btn)) }

                    OutlinedButton(
                        onClick = {
                            ShizukuBridge.refreshStatus(context)
                            val hasPerm = ShizukuBridge.hasWriteSecureSettingsPermission(context)
                            localWriteSecure = hasPerm
                            onShizukuGranted(hasPerm)
                        }
                    ) { Text(context.getString(R.string.features_refresh_status_btn)) }
                }

                ToggleRow(
                    title = context.getString(R.string.features_suppress_headsup),
                    checked = config.suppressSystemHeadsUp,
                    enabled = localWriteSecure,
                    onCheckedChange = { onUpdateConfig(config.copy(suppressSystemHeadsUp = it)) }
                )
                Text(
                    context.getString(R.string.features_headsup_oneui_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val allAppsIntent = Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)
                        val started = runCatching {
                            context.startActivity(allAppsIntent)
                            true
                        }.getOrDefault(false)
                        if (!started) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                )
                            }
                        }
                    }
                ) {
                    Text(context.getString(R.string.features_open_notif_settings))
                }
            }
        }
    }

    if (showAppPickerDialog) {
        AppFilterPickerDialog(
            initialSelected = config.notifFilterPackages,
            initialIncludeSystem = config.notifFilterIncludeSystem,
            onDismiss = { showAppPickerDialog = false },
            onSave = { selected, includeSystem ->
                showAppPickerDialog = false
                onUpdateConfig(
                    config.copy(
                        notifFilterPackages = selected,
                        notifFilterIncludeSystem = includeSystem
                    )
                )
            }
        )
    }
}

@Composable
private fun AppFilterPickerDialog(
    initialSelected: Set<String>,
    initialIncludeSystem: Boolean,
    onDismiss: () -> Unit,
    onSave: (Set<String>, Boolean) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var includeSystem by remember { mutableStateOf(initialIncludeSystem) }
    var selectedPackages by remember { mutableStateOf(initialSelected) }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(includeSystem) {
        loading = true
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherPkgs = pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                PackageManager.MATCH_ALL
            ).mapTo(HashSet()) { it.activityInfo.packageName }

            val allInfos = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            allInfos.mapNotNull { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isLauncher = info.packageName in launcherPkgs
                if (!includeSystem && !isLauncher) return@mapNotNull null
                if (info.packageName == context.packageName) return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(info).toString() }
                    .getOrDefault(info.packageName)
                InstalledAppEntry(info.packageName, label, isSystem)
            }.sortedWith(compareByDescending<InstalledAppEntry> { it.packageName in selectedPackages }.thenBy { it.label.lowercase() })
        }
        loading = false
    }

    val filtered = remember(apps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.notif_filter_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(context.getString(R.string.notif_filter_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeSystem = !includeSystem }
                ) {
                    Checkbox(
                        checked = includeSystem,
                        onCheckedChange = { includeSystem = it }
                    )
                    Text(context.getString(R.string.notif_filter_include_system))
                }
                if (loading) {
                    Text(
                        context.getString(R.string.notif_filter_loading),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val checked = app.packageName in selectedPackages
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPackages = if (checked) {
                                            selectedPackages - app.packageName
                                        } else {
                                            selectedPackages + app.packageName
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNowChecked ->
                                        selectedPackages = if (isNowChecked) {
                                            selectedPackages + app.packageName
                                        } else {
                                            selectedPackages - app.packageName
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedPackages, includeSystem) }) {
                Text(context.getString(R.string.notif_filter_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.notif_filter_cancel))
            }
        }
    )
}

@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}
