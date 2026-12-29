package com.xr232cg.corona.ui.pie

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.core.model.SurfaceStyle
import com.xr232cg.corona.ui.CoronaColorSwatchRow
import com.xr232cg.corona.ui.CoronaSectionCard
import com.xr232cg.corona.ui.CoronaSegmentedBar
import com.xr232cg.corona.ui.CoronaSliderRow
import com.xr232cg.corona.ui.CoronaStylePickerRow
import com.xr232cg.corona.ui.CoronaToggleRow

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
        CoronaSectionCard(title = context.getString(R.string.tab_pie)) {
            CoronaToggleRow(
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

        CoronaSegmentedBar(
            options = listOf(
                context.getString(R.string.pie_subtab_handle),
                context.getString(R.string.pie_subtab_appearance),
                context.getString(R.string.pie_subtab_wheel_menus),
                context.getString(R.string.pie_subtab_outer)
            ),
            selectedIndex = subTab,
            onSelect = { subTab = it }
        )

        when (subTab) {
            0 -> PieHandlesAndInteractionSection(config, onUpdateConfig)
            1 -> PieStyleAndSizeSection(config, onUpdateConfig)
            2 -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PieWheelEditor(config, onUpdateConfig, onResetDefault)
                PieMenusEditor(config, onUpdateConfig)
            }
            3 -> PieOuterRingEditor(config, onUpdateConfig)
        }
    }
}

@Composable
private fun PieStyleAndSizeSection(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    val g = config.global
    var simulateHover by remember { mutableStateOf(false) }

    PieWheelPreviewCard(
        config = config,
        activeSide = PieSide.RIGHT,
        simulateHover = simulateHover,
        onSimulateHoverChange = { simulateHover = it }
    )

    CoronaSectionCard(title = context.getString(R.string.ui_surface_style_title)) {
        CoronaStylePickerRow(
            selectedStyle = g.surfaceStyle,
            onSelect = { style ->
                onUpdateConfig { it.copy(global = it.global.copy(surfaceStyle = style)) }
            }
        )
        if (g.surfaceStyle == SurfaceStyle.FROSTED_GLASS) {
            CoronaSliderRow(
                label = context.getString(R.string.ui_glass_blur_radius, g.glassBlurRadiusDp.toInt()),
                valueText = "${g.glassBlurRadiusDp.toInt()}dp",
                value = g.glassBlurRadiusDp,
                range = 8f..32f,
                onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(glassBlurRadiusDp = v)) } }
            )
        }
        if (g.surfaceStyle == SurfaceStyle.RETRO_3D) {
            CoronaSliderRow(
                label = context.getString(R.string.ui_retro_depth, g.retroBevelDepthDp),
                valueText = "${String.format(java.util.Locale.US, "%.1f", g.retroBevelDepthDp)}dp",
                value = g.retroBevelDepthDp,
                range = 1.5f..5f,
                onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(retroBevelDepthDp = v)) } }
            )
        }
    }

    CoronaSectionCard(title = context.getString(R.string.pie_size_title)) {
        CoronaSliderRow(
            label = context.getString(R.string.pie_wheel_radius, g.wheelRadiusDp.toInt()),
            valueText = "${g.wheelRadiusDp.toInt()}dp",
            value = g.wheelRadiusDp,
            range = 90f..190f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(wheelRadiusDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_dead_zone, g.deadZoneRadiusDp.toInt()),
            valueText = "${g.deadZoneRadiusDp.toInt()}dp",
            value = g.deadZoneRadiusDp,
            range = 24f..72f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(deadZoneRadiusDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_layer1_thickness, g.layer1ThicknessDp.toInt()),
            valueText = "${g.layer1ThicknessDp.toInt()}dp",
            value = g.layer1ThicknessDp,
            range = 36f..96f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(layer1ThicknessDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_layer2_thickness, g.layer2ThicknessDp.toInt()),
            valueText = "${g.layer2ThicknessDp.toInt()}dp",
            value = g.layer2ThicknessDp,
            range = 36f..84f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(layer2ThicknessDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_slider_thickness, g.outerSliderThicknessDp.toInt()),
            valueText = "${g.outerSliderThicknessDp.toInt()}dp",
            value = g.outerSliderThicknessDp,
            range = 10f..28f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(outerSliderThicknessDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_ring_gap, g.ringGapDp.toInt()),
            valueText = "${g.ringGapDp.toInt()}dp",
            value = g.ringGapDp,
            range = 4f..20f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(ringGapDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_slot_gap, g.slotGapDp.toInt()),
            valueText = "${g.slotGapDp.toInt()}dp",
            value = g.slotGapDp,
            range = 2f..10f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(slotGapDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_sector_corner, g.sectorCornerRadiusDp.toInt()),
            valueText = "${g.sectorCornerRadiusDp.toInt()}dp",
            value = g.sectorCornerRadiusDp,
            range = 0f..20f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(sectorCornerRadiusDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_total_sweep, g.totalSweepDeg.toInt()),
            valueText = "${g.totalSweepDeg.toInt()}°",
            value = g.totalSweepDeg,
            range = 120f..190f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(totalSweepDeg = v)) } }
        )
    }

    CoronaSectionCard(title = context.getString(R.string.pie_color_title)) {
        CoronaColorSwatchRow(
            label = context.getString(R.string.pie_color_selected_bg),
            selectedColorArgb = g.selectedBgColor,
            presets = listOf(0xFF2F6BFFL, 0xFF0A84FFL, 0xFF30D158L, 0xFFFF9F0AL, 0xFFFF375FL, 0xFFBF5AF2L),
            allowAlphaSlider = false,
            onColorSelected = { c ->
                onUpdateConfig { it.copy(global = it.global.copy(selectedBgColor = c)) }
            }
        )
        CoronaColorSwatchRow(
            label = context.getString(R.string.pie_color_slider_fill),
            selectedColorArgb = g.sliderFillColor,
            presets = listOf(0xFF0A84FFL, 0xFF64D2FFL, 0xFF30D158L, 0xFFFF9F0AL, 0xFFFFFFFFL),
            allowAlphaSlider = false,
            onColorSelected = { c ->
                onUpdateConfig { it.copy(global = it.global.copy(sliderFillColor = c)) }
            }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_unselected_alpha, (g.unselectedAlpha * 100).toInt()),
            valueText = "${(g.unselectedAlpha * 100).toInt()}%",
            value = g.unselectedAlpha,
            range = 0.25f..1.0f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(unselectedAlpha = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_base_slot_alpha, (g.baseSlotAlpha * 100).toInt()),
            valueText = "${(g.baseSlotAlpha * 100).toInt()}%",
            value = g.baseSlotAlpha,
            range = 0.20f..1.0f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(baseSlotAlpha = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_scrim_alpha, (g.scrimAlpha * 100).toInt()),
            valueText = "${(g.scrimAlpha * 100).toInt()}%",
            value = g.scrimAlpha,
            range = 0f..0.75f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(scrimAlpha = v)) } }
        )
    }
}

@Composable
private fun PieHandlesAndInteractionSection(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    val g = config.global

    CoronaSectionCard(title = context.getString(R.string.pie_subtab_handle)) {
        CoronaToggleRow(
            title = context.getString(R.string.pie_left_handle),
            checked = g.leftHandleEnabled,
            onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(leftHandleEnabled = c)) } }
        )
        CoronaToggleRow(
            title = context.getString(R.string.pie_right_handle),
            checked = g.rightHandleEnabled,
            onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(rightHandleEnabled = c)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_handle_thickness, g.handleBarThicknessDp),
            valueText = "${String.format(java.util.Locale.US, "%.1f", g.handleBarThicknessDp)}dp",
            value = g.handleBarThicknessDp,
            range = 2f..12f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(handleBarThicknessDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_handle_width, g.handleWidthDp.toInt()),
            valueText = "${g.handleWidthDp.toInt()}dp",
            value = g.handleWidthDp,
            range = 8f..28f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(handleWidthDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_handle_height, g.handleHeightDp.toInt()),
            valueText = "${g.handleHeightDp.toInt()}dp",
            value = g.handleHeightDp,
            range = 80f..200f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(handleHeightDp = v)) } }
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_handle_y, (g.handleOffsetYPercent * 100).toInt()),
            valueText = "${(g.handleOffsetYPercent * 100).toInt()}%",
            value = g.handleOffsetYPercent,
            range = 0.15f..0.85f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(handleOffsetYPercent = v)) } }
        )
        Text(
            context.getString(R.string.pie_handle_y_tip),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CoronaSliderRow(
            label = context.getString(R.string.pie_handle_alpha, (g.handleAlpha * 100).toInt()),
            valueText = "${(g.handleAlpha * 100).toInt()}%",
            value = g.handleAlpha,
            range = 0f..0.8f,
            onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(handleAlpha = v)) } }
        )
    }

    CoronaSectionCard(title = context.getString(R.string.pie_interaction_title)) {
        CoronaToggleRow(
            title = context.getString(R.string.pie_haptics),
            checked = g.hapticEnabled,
            onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(hapticEnabled = c)) } }
        )
        Text(context.getString(R.string.pie_ime_mode_title), style = MaterialTheme.typography.bodyMedium)
        CoronaSegmentedBar(
            options = listOf(
                context.getString(R.string.pie_ime_shift),
                context.getString(R.string.pie_ime_hide),
                context.getString(R.string.pie_ime_ignore)
            ),
            selectedIndex = when (g.imeMode) {
                PieImeMode.SHIFT_UP -> 0
                PieImeMode.HIDE -> 1
                PieImeMode.IGNORE -> 2
            },
            onSelect = { idx ->
                val mode = when (idx) {
                    0 -> PieImeMode.SHIFT_UP
                    1 -> PieImeMode.HIDE
                    else -> PieImeMode.IGNORE
                }
                onUpdateConfig { it.copy(global = it.global.copy(imeMode = mode)) }
            }
        )

        Text(context.getString(R.string.pie_layer1_behavior_title), style = MaterialTheme.typography.bodyMedium)
        CoronaSegmentedBar(
            options = listOf(
                context.getString(R.string.pie_layer1_dim),
                context.getString(R.string.pie_layer1_hide)
            ),
            selectedIndex = if (g.layer1ExpandBehavior == Layer1ExpandBehavior.DIM) 0 else 1,
            onSelect = { idx ->
                val b = if (idx == 0) Layer1ExpandBehavior.DIM else Layer1ExpandBehavior.HIDE
                onUpdateConfig { it.copy(global = it.global.copy(layer1ExpandBehavior = b)) }
            }
        )

        Text(context.getString(R.string.pie_trigger_mode_title), style = MaterialTheme.typography.bodyMedium)
        CoronaSegmentedBar(
            options = listOf(
                context.getString(R.string.pie_trigger_dwell),
                context.getString(R.string.pie_trigger_release)
            ),
            selectedIndex = if (g.menuTriggerMode == MenuTriggerMode.DWELL) 0 else 1,
            onSelect = { idx ->
                val m = if (idx == 0) MenuTriggerMode.DWELL else MenuTriggerMode.RELEASE_TO_LOCK
                onUpdateConfig { it.copy(global = it.global.copy(menuTriggerMode = m)) }
            }
        )
        if (g.menuTriggerMode == MenuTriggerMode.DWELL) {
            CoronaSliderRow(
                label = context.getString(R.string.pie_dwell_ms, g.menuDwellMs),
                valueText = "${g.menuDwellMs}ms",
                value = g.menuDwellMs.toFloat(),
                range = 100f..450f,
                onChange = { v -> onUpdateConfig { it.copy(global = it.global.copy(menuDwellMs = v.toInt().coerceIn(100, 450))) } }
            )
        }
    }
}
