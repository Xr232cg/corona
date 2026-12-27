package com.xr232cg.corona.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.core.data.IslandConfig

@Composable
fun OverviewTab(
    config: IslandConfig,
    accessibilityEnabled: Boolean,
    notificationEnabled: Boolean,
    batteryUnrestricted: Boolean,
    onToggleIsland: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val statusText = when {
        !accessibilityEnabled -> "尚未開啟無障礙服務，動態島無法懸浮顯示"
        !config.islandEnabled -> "動態島已手動停用"
        else -> "動態島運行中"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("主控開關", style = MaterialTheme.typography.titleMedium)
                ToggleRow(
                    title = "啟用動態島",
                    subtitle = statusText,
                    checked = config.islandEnabled,
                    onCheckedChange = onToggleIsland
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("權限與系統狀態", style = MaterialTheme.typography.titleMedium)

                Text("1. 無障礙服務：${if (accessibilityEnabled) "已開啟" else "未開啟"}")
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("前往開啟無障礙服務") }

                HorizontalDivider()

                Text("2. 通知存取權（媒體控制與通知彈窗）：${if (notificationEnabled) "已開啟" else "未開啟"}")
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("前往開啟通知存取權") }

                HorizontalDivider()

                Text("3. 電池無限制：${if (batteryUnrestricted) "已開啟" else "未設定"}")
                Button(onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                }) { Text("設為不受電池限制") }

                Text(
                    "One UI 提示：請至「設定 → 鎖定螢幕和 AOD → Now Bar」關閉媒體播放器，避免狀態列膠囊重疊。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
