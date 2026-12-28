package com.xr232cg.corona.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.services.ShizukuBridge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeaturesTab(
    config: IslandConfig,
    writeSecureGranted: Boolean,
    shizukuAvailable: Boolean,
    bluetoothConnectGranted: Boolean,
    onShizukuGranted: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onLanguageSelected: (String) -> Unit,
    onUpdateConfig: (IslandConfig) -> Unit
) {
    val context = LocalContext.current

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
                ToggleRow(
                    title = context.getString(R.string.features_media_output),
                    subtitle = context.getString(R.string.features_media_output_sub),
                    checked = config.mediaOutputButtonEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaOutputButtonEnabled = it)) }
                )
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
                        Button(onClick = {}) { Text(context.getString(R.string.features_split_left)) }
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "RIGHT")) }
                        ) { Text(context.getString(R.string.features_split_right)) }
                    } else {
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "LEFT")) }
                        ) { Text(context.getString(R.string.features_split_left)) }
                        Button(onClick = {}) { Text(context.getString(R.string.features_split_right)) }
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
                    if (writeSecureGranted) R.string.status_granted else R.string.status_not_granted
                )
                val shizukuStatus = context.getString(
                    if (shizukuAvailable) R.string.status_available else R.string.status_unavailable
                )
                Text(
                    context.getString(R.string.features_advanced_status, secStatus, shizukuStatus),
                    style = MaterialTheme.typography.bodySmall
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !writeSecureGranted && shizukuAvailable,
                        onClick = {
                            if (ShizukuBridge.isShizukuPermissionGranted()) {
                                val granted = ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                                onShizukuGranted(granted)
                                val msg = context.getString(
                                    if (granted) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                                )
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            } else {
                                ShizukuBridge.requestShizukuPermission()
                            }
                        }
                    ) { Text(context.getString(R.string.features_shizuku_btn)) }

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

                ToggleRow(
                    title = context.getString(R.string.features_suppress_headsup),
                    checked = config.suppressSystemHeadsUp,
                    enabled = writeSecureGranted,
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
