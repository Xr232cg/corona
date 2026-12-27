package com.xr232cg.corona.ui

import android.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.data.IslandConfig

@Composable
fun AppearanceTab(
    config: IslandConfig,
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
        if (!config.islandEnabled) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = context.getString(R.string.appearance_disabled_banner),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_card_title),
                    style = MaterialTheme.typography.titleMedium
                )

                ConfigSlider(
                    context.getString(R.string.appearance_offset_x, config.offsetX.toInt()),
                    config.offsetX,
                    -60f..60f
                ) {
                    onUpdateConfig(config.copy(offsetX = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_offset_y, config.offsetY.toInt()),
                    config.offsetY,
                    0f..60f
                ) {
                    onUpdateConfig(config.copy(offsetY = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_width, config.widthDp.toInt()),
                    config.widthDp,
                    80f..220f
                ) {
                    onUpdateConfig(config.copy(widthDp = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_height, config.heightDp.toInt()),
                    config.heightDp,
                    24f..56f
                ) {
                    onUpdateConfig(config.copy(heightDp = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_corner, config.cornerRadiusDp.toInt()),
                    config.cornerRadiusDp,
                    8f..32f
                ) {
                    onUpdateConfig(config.copy(cornerRadiusDp = it))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_energy_ring_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_energy_ring_enable),
                    subtitle = context.getString(R.string.appearance_energy_ring_sub),
                    checked = config.energyRingEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(energyRingEnabled = it)) }
                )
                ConfigSlider(
                    label = context.getString(
                        R.string.appearance_energy_ring_thickness,
                        config.energyRingThicknessDp
                    ),
                    value = config.energyRingThicknessDp,
                    range = 1f..8f
                ) {
                    onUpdateConfig(config.copy(energyRingThicknessDp = it.coerceIn(1f, 8f)))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_edge_lighting_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_edge_lighting_enable),
                    subtitle = context.getString(R.string.appearance_edge_lighting_sub),
                    checked = config.edgeLightingEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(edgeLightingEnabled = it)) }
                )
                ConfigSlider(
                    label = context.getString(
                        R.string.appearance_edge_lighting_duration,
                        config.edgeLightingDurationMs / 1000f
                    ),
                    value = config.edgeLightingDurationMs.toFloat(),
                    range = 1000f..4000f,
                    steps = 5
                ) {
                    onUpdateConfig(
                        config.copy(edgeLightingDurationMs = it.toLong().coerceIn(1000L, 4000L))
                    )
                }
                Button(
                    enabled = config.edgeLightingEnabled && config.islandEnabled,
                    onClick = {
                        CoronaEventBus.triggerEdgeLight(Color.parseColor("#0A84FF"))
                    }
                ) {
                    Text(context.getString(R.string.appearance_edge_lighting_test))
                }
            }
        }
    }
}
