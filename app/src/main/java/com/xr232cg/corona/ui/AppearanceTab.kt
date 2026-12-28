package com.xr232cg.corona.ui

import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.data.IslandConfig

private val ACCENT_SWATCHES = listOf(
    Color.parseColor("#0A84FF"), // Ice Blue
    Color.parseColor("#34C759"), // Emerald
    Color.parseColor("#FF9F0A"), // Amber
    Color.parseColor("#FF375F"), // Rose Red
    Color.parseColor("#BF5AF2"), // Violet
    Color.parseColor("#00E5FF"), // Cyan
    Color.parseColor("#FF453A"), // Coral Red
    Color.WHITE                  // Pure White
)

@OptIn(ExperimentalLayoutApi::class)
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
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.appearance_accent_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.appearance_accent_mode),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleChip(
                        label = context.getString(R.string.appearance_accent_dynamic),
                        selected = config.accentColorMode == "DYNAMIC",
                        onClick = { onUpdateConfig(config.copy(accentColorMode = "DYNAMIC")) }
                    )
                    StyleChip(
                        label = context.getString(R.string.appearance_accent_custom),
                        selected = config.accentColorMode == "CUSTOM",
                        onClick = { onUpdateConfig(config.copy(accentColorMode = "CUSTOM")) }
                    )
                }
                if (config.accentColorMode == "CUSTOM") {
                    Text(
                        context.getString(R.string.appearance_custom_color_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ACCENT_SWATCHES.forEach { swatch ->
                            val selected = config.customAccentColor == swatch
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(ComposeColor(swatch))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else ComposeColor(0x44FFFFFF),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateConfig(config.copy(customAccentColor = swatch))
                                    }
                            )
                        }
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.appearance_border_glow),
                    subtitle = context.getString(R.string.appearance_border_glow_sub),
                    checked = config.capsuleBorderGlowEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(capsuleBorderGlowEnabled = it)) }
                )
                Text(
                    context.getString(R.string.appearance_progress_style_title),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleChip(
                        label = context.getString(R.string.appearance_progress_wave),
                        selected = config.mediaProgressStyle == "WAVE",
                        onClick = { onUpdateConfig(config.copy(mediaProgressStyle = "WAVE")) }
                    )
                    StyleChip(
                        label = context.getString(R.string.appearance_progress_pill),
                        selected = config.mediaProgressStyle == "PILL",
                        onClick = { onUpdateConfig(config.copy(mediaProgressStyle = "PILL")) }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_effects_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_idle_bounce),
                    subtitle = context.getString(R.string.appearance_idle_bounce_sub),
                    checked = config.idleTapBounceEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(idleTapBounceEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_unlock_anim),
                    subtitle = context.getString(R.string.appearance_unlock_anim_sub),
                    checked = config.unlockAnimEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(unlockAnimEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_assistant_wave),
                    subtitle = context.getString(R.string.appearance_assistant_wave_sub),
                    checked = config.assistantWaveformEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(assistantWaveformEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_compact_events),
                    subtitle = context.getString(R.string.appearance_compact_events_sub),
                    checked = config.compactSystemEventsEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(compactSystemEventsEnabled = it)) }
                )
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

@Composable
private fun StyleChip(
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
