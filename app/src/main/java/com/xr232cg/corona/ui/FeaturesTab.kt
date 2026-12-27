package com.xr232cg.corona.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.services.ShizukuBridge

@Composable
fun FeaturesTab(
    config: IslandConfig,
    writeSecureGranted: Boolean,
    shizukuAvailable: Boolean,
    onShizukuGranted: (Boolean) -> Unit,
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
                Text("媒體控制", style = MaterialTheme.typography.titleMedium)
                ToggleRow(
                    title = "啟用媒體控制",
                    subtitle = "顯示正在播放的專輯封面、進度條與播放控制",
                    checked = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaModuleEnabled = it)) }
                )
                ToggleRow(
                    title = "顯示輸出裝置與聲音面板按鍵",
                    subtitle = "在媒體展開卡片右上角顯示快速切換輸出與音量按鍵",
                    checked = config.mediaOutputButtonEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaOutputButtonEnabled = it)) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("通知彈窗", style = MaterialTheme.typography.titleMedium)
                ToggleRow(
                    title = "啟用通知彈窗",
                    subtitle = "收到高優先級通知時於動態島自動展開",
                    checked = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationModuleEnabled = it)) }
                )
                ToggleRow(
                    title = "顯示快速回覆與已讀按鈕",
                    subtitle = "支援 RemoteInput 直接回覆與標記已讀",
                    checked = config.notificationQuickReplyEnabled,
                    enabled = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationQuickReplyEnabled = it)) }
                )
                ConfigSlider(
                    label = "通知展開停留時間 (${config.notificationDurationSec} 秒)",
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
                Text("系統整合（進階）", style = MaterialTheme.typography.titleMedium)
                Text(
                    "透過 WRITE_SECURE_SETTINGS 關閉系統原生 Heads-up 橫幅，避免與動態島通知重疊；停用無障礙服務或總開關時自動還原。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "WRITE_SECURE_SETTINGS：${if (writeSecureGranted) "已授權" else "未授權"}" +
                        "  |  Shizuku：${if (shizukuAvailable) "可用" else "未啟動/未安裝"}",
                    style = MaterialTheme.typography.bodySmall
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !writeSecureGranted && shizukuAvailable,
                        onClick = {
                            if (ShizukuBridge.isShizukuPermissionGranted()) {
                                val granted = ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                                onShizukuGranted(granted)
                                val msg = if (granted) "授權成功" else "Shizuku 授權失敗"
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            } else {
                                ShizukuBridge.requestShizukuPermission()
                            }
                        }
                    ) { Text("Shizuku 一鍵授權") }

                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val cmd = ShizukuBridge.adbGrantCommand(context)
                            cm.setPrimaryClip(ClipData.newPlainText("ADB Command", cmd))
                            Toast.makeText(context, "已複製 ADB 指令", Toast.LENGTH_SHORT).show()
                        }
                    ) { Text("複製 ADB 指令") }
                }

                ToggleRow(
                    title = "隱藏系統懸浮通知（Heads-up）",
                    checked = config.suppressSystemHeadsUp,
                    enabled = writeSecureGranted,
                    onCheckedChange = { onUpdateConfig(config.copy(suppressSystemHeadsUp = it)) }
                )
            }
        }
    }
}
