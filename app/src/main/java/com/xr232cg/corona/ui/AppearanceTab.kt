package com.xr232cg.corona.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.core.data.IslandConfig

@Composable
fun AppearanceTab(
    config: IslandConfig,
    onUpdateConfig: (IslandConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!config.islandEnabled) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "目前動態島總開關已關閉，數值仍可預先調整。",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("挖孔位置與大小校準（即時生效）", style = MaterialTheme.typography.titleMedium)

                ConfigSlider("X 偏移 (${config.offsetX.toInt()} dp)", config.offsetX, -60f..60f) {
                    onUpdateConfig(config.copy(offsetX = it))
                }
                ConfigSlider("Y 偏移 (${config.offsetY.toInt()} dp)", config.offsetY, 0f..60f) {
                    onUpdateConfig(config.copy(offsetY = it))
                }
                ConfigSlider("寬度 (${config.widthDp.toInt()} dp)", config.widthDp, 80f..220f) {
                    onUpdateConfig(config.copy(widthDp = it))
                }
                ConfigSlider("高度 (${config.heightDp.toInt()} dp)", config.heightDp, 24f..56f) {
                    onUpdateConfig(config.copy(heightDp = it))
                }
                ConfigSlider("圓角 (${config.cornerRadiusDp.toInt()} dp)", config.cornerRadiusDp, 8f..32f) {
                    onUpdateConfig(config.copy(cornerRadiusDp = it))
                }
            }
        }
    }
}
