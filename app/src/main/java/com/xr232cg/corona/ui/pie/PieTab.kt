package com.xr232cg.corona.ui.pie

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
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.model.Layer1ExpandBehavior
import com.xr232cg.corona.core.model.MenuTriggerMode
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieImeMode
import com.xr232cg.corona.ui.ConfigSlider
import com.xr232cg.corona.ui.ToggleRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PieTab(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit,
    onResetDefault: () -> Unit
) {
    val context = LocalContext.current
    val piePaused by CoronaEventBus.piePaused.collectAsState()
    var subTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToggleRow(
                    title = context.getString(R.string.pie_enable_master),
                    checked = config.global.pieEnabled,
                    onCheckedChange = { checked ->
                        onUpdateConfig { cur -> cur.copy(global = cur.global.copy(pieEnabled = checked)) }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        context.getString(if (piePaused) R.string.pie_paused_banner else R.string.pie_tile_active),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (piePaused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(onClick = { CoronaEventBus.setPiePaused(!piePaused) }) {
                        Text(context.getString(if (piePaused) R.string.pie_resume_btn else R.string.pie_pause_btn))
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PieChip(context.getString(R.string.pie_subtab_handle), subTab == 0) { subTab = 0 }
            PieChip(context.getString(R.string.pie_subtab_wheel), subTab == 1) { subTab = 1 }
            PieChip(context.getString(R.string.pie_subtab_menus), subTab == 2) { subTab = 2 }
            PieChip(context.getString(R.string.pie_subtab_outer), subTab == 3) { subTab = 3 }
        }

        when (subTab) {
            0 -> PieHandlesAndInteractionSection(config, onUpdateConfig)
            1 -> PieWheelEditor(config, onUpdateConfig, onResetDefault)
            2 -> PieMenusEditor(config, onUpdateConfig)
            3 -> PieOuterRingEditor(config, onUpdateConfig)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PieHandlesAndInteractionSection(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    val g = config.global

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleRow(
                title = context.getString(R.string.pie_left_handle),
                checked = g.leftHandleEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(leftHandleEnabled = c)) } }
            )
            ToggleRow(
                title = context.getString(R.string.pie_right_handle),
                checked = g.rightHandleEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(rightHandleEnabled = c)) } }
            )
            ConfigSlider(
                label = context.getString(R.string.pie_handle_width, g.handleWidthDp.toInt()),
                value = g.handleWidthDp,
                range = 8f..28f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleWidthDp = v)) } }
            ConfigSlider(
                label = context.getString(R.string.pie_handle_height, g.handleHeightDp.toInt()),
                value = g.handleHeightDp,
                range = 80f..200f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleHeightDp = v)) } }
            ConfigSlider(
                label = context.getString(R.string.pie_handle_y, (g.handleOffsetYPercent * 100).toInt()),
                value = g.handleOffsetYPercent,
                range = 0.15f..0.85f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleOffsetYPercent = v)) } }
            Text(
                context.getString(R.string.pie_handle_y_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ConfigSlider(
                label = context.getString(R.string.pie_handle_alpha, (g.handleAlpha * 100).toInt()),
                value = g.handleAlpha,
                range = 0f..0.8f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleAlpha = v)) } }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ConfigSlider(
                label = context.getString(R.string.pie_wheel_radius, g.wheelRadiusDp.toInt()),
                value = g.wheelRadiusDp,
                range = 90f..148f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(wheelRadiusDp = v)) } }
            ConfigSlider(
                label = context.getString(R.string.pie_dead_zone, g.deadZoneRadiusDp.toInt()),
                value = g.deadZoneRadiusDp,
                range = 24f..56f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(deadZoneRadiusDp = v)) } }
            ToggleRow(
                title = context.getString(R.string.pie_haptics),
                checked = g.hapticEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(hapticEnabled = c)) } }
            )

            Text(context.getString(R.string.pie_ime_mode_title), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PieChip(context.getString(R.string.pie_ime_shift), g.imeMode == PieImeMode.SHIFT_UP) {
                    onUpdateConfig { it.copy(global = it.global.copy(imeMode = PieImeMode.SHIFT_UP)) }
                }
                PieChip(context.getString(R.string.pie_ime_hide), g.imeMode == PieImeMode.HIDE) {
                    onUpdateConfig { it.copy(global = it.global.copy(imeMode = PieImeMode.HIDE)) }
                }
                PieChip(context.getString(R.string.pie_ime_ignore), g.imeMode == PieImeMode.IGNORE) {
                    onUpdateConfig { it.copy(global = it.global.copy(imeMode = PieImeMode.IGNORE)) }
                }
            }

            Text(context.getString(R.string.pie_layer1_behavior_title), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PieChip(context.getString(R.string.pie_layer1_dim), g.layer1ExpandBehavior == Layer1ExpandBehavior.DIM) {
                    onUpdateConfig { it.copy(global = it.global.copy(layer1ExpandBehavior = Layer1ExpandBehavior.DIM)) }
                }
                PieChip(context.getString(R.string.pie_layer1_hide), g.layer1ExpandBehavior == Layer1ExpandBehavior.HIDE) {
                    onUpdateConfig { it.copy(global = it.global.copy(layer1ExpandBehavior = Layer1ExpandBehavior.HIDE)) }
                }
            }

            Text(context.getString(R.string.pie_trigger_mode_title), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PieChip(context.getString(R.string.pie_trigger_dwell), g.menuTriggerMode == MenuTriggerMode.DWELL) {
                    onUpdateConfig { it.copy(global = it.global.copy(menuTriggerMode = MenuTriggerMode.DWELL)) }
                }
                PieChip(context.getString(R.string.pie_trigger_release), g.menuTriggerMode == MenuTriggerMode.RELEASE_TO_LOCK) {
                    onUpdateConfig { it.copy(global = it.global.copy(menuTriggerMode = MenuTriggerMode.RELEASE_TO_LOCK)) }
                }
            }
            if (g.menuTriggerMode == MenuTriggerMode.DWELL) {
                ConfigSlider(
                    label = context.getString(R.string.pie_dwell_ms, g.menuDwellMs),
                    value = g.menuDwellMs.toFloat(),
                    range = 100f..450f
                ) { v -> onUpdateConfig { it.copy(global = it.global.copy(menuDwellMs = v.toInt().coerceIn(100, 450))) } }
            }
        }
    }
}
