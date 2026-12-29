package com.xr232cg.corona.ui.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.model.SurfaceStyle
import com.xr232cg.corona.core.model.SurfaceStyleCompat
import com.xr232cg.corona.ui.AppearanceTab
import com.xr232cg.corona.ui.CoronaSectionCard
import com.xr232cg.corona.ui.CoronaSegmentedBar
import com.xr232cg.corona.ui.CoronaSliderRow
import com.xr232cg.corona.ui.CoronaStylePickerRow
import com.xr232cg.corona.ui.CoronaToggleRow
import com.xr232cg.corona.ui.FeaturesTab

/**
 * Unified Dynamic Island tab organizing Style, Notifications, and Activities
 * under a clean 3-way segmented control while reusing existing AppearanceTab
 * and FeaturesTab editors for zero regression.
 */
@Composable
fun IslandTab(
    config: IslandConfig,
    writeSecureGranted: Boolean,
    bluetoothConnectGranted: Boolean,
    onShizukuGranted: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onLanguageSelected: (String) -> Unit,
    onUpdateConfig: (IslandConfig) -> Unit
) {
    val context = LocalContext.current
    var subTab by rememberSaveable { mutableIntStateOf(0) }
    val currentStyle = SurfaceStyle.fromName(config.islandSurfaceStyle)
    val blurSupported = SurfaceStyleCompat.isCrossWindowBlurSupported(context)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            CoronaSegmentedBar(
                options = listOf(
                    context.getString(R.string.island_subtab_appearance),
                    context.getString(R.string.island_subtab_activities),
                    context.getString(R.string.island_subtab_notif)
                ),
                selectedIndex = subTab,
                onSelect = { subTab = it }
            )
        }

        when (subTab) {
            0 -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CoronaSectionCard(title = context.getString(R.string.ui_surface_style_title)) {
                    CoronaStylePickerRow(
                        selectedStyle = currentStyle,
                        onSelect = { style ->
                            onUpdateConfig(config.copy(islandSurfaceStyle = style.name))
                        }
                    )
                    if (currentStyle == SurfaceStyle.FROSTED_GLASS) {
                        CoronaSliderRow(
                            label = context.getString(R.string.ui_glass_opacity, (config.islandGlassOpacity * 100).toInt()),
                            valueText = "${(config.islandGlassOpacity * 100).toInt()}%",
                            value = config.islandGlassOpacity,
                            range = 0.45f..0.95f,
                            onChange = { v -> onUpdateConfig(config.copy(islandGlassOpacity = v)) }
                        )
                        CoronaToggleRow(
                            title = context.getString(R.string.ui_glass_backdrop_blur),
                            subtitle = context.getString(R.string.ui_glass_backdrop_blur_sub),
                            checked = config.islandBackdropBlurOnExpand,
                            onCheckedChange = { c -> onUpdateConfig(config.copy(islandBackdropBlurOnExpand = c)) }
                        )
                        if (!blurSupported) {
                            Text(
                                text = context.getString(R.string.ui_blur_fallback_tip),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (currentStyle == SurfaceStyle.RETRO_3D) {
                        CoronaSliderRow(
                            label = context.getString(R.string.ui_retro_depth, config.islandRetroDepthDp),
                            valueText = "${String.format(java.util.Locale.US, "%.1f", config.islandRetroDepthDp)}dp",
                            value = config.islandRetroDepthDp,
                            range = 1.5f..5f,
                            onChange = { v -> onUpdateConfig(config.copy(islandRetroDepthDp = v)) }
                        )
                    }
                }
                CoronaSectionCard(title = context.getString(R.string.island_subtab_activities)) {
                    CoronaSliderRow(
                        label = context.getString(R.string.island_pulldown_expand, config.pullDownHitExpandDp.toInt()),
                        valueText = "${config.pullDownHitExpandDp.toInt()}dp",
                        value = config.pullDownHitExpandDp,
                        range = 0f..16f,
                        onChange = { v -> onUpdateConfig(config.copy(pullDownHitExpandDp = v)) }
                    )
                    CoronaToggleRow(
                        title = context.getString(R.string.island_show_dnd_pill),
                        checked = config.showDndStatusPill,
                        onCheckedChange = { c -> onUpdateConfig(config.copy(showDndStatusPill = c)) }
                    )
                    CoronaToggleRow(
                        title = context.getString(R.string.island_show_mode_pill),
                        checked = config.showSystemModePill,
                        onCheckedChange = { c -> onUpdateConfig(config.copy(showSystemModePill = c)) }
                    )
                    CoronaToggleRow(
                        title = context.getString(R.string.island_show_charging_pill),
                        subtitle = context.getString(R.string.island_show_charging_pill_sub),
                        checked = config.showChargingOngoingPill,
                        onCheckedChange = { c -> onUpdateConfig(config.copy(showChargingOngoingPill = c)) }
                    )
                    Text(
                        text = context.getString(R.string.island_secondary_tap_title),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    CoronaSegmentedBar(
                        options = listOf(
                            context.getString(R.string.island_secondary_tap_swap),
                            context.getString(R.string.island_secondary_tap_expand)
                        ),
                        selectedIndex = if (config.secondaryPillTapBehavior == "EXPAND") 1 else 0,
                        onSelect = { idx ->
                            val behavior = if (idx == 1) "EXPAND" else "SWAP"
                            onUpdateConfig(config.copy(secondaryPillTapBehavior = behavior))
                        }
                    )
                    Text(
                        text = context.getString(R.string.island_dnd_suppress_title),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    CoronaSegmentedBar(
                        options = listOf(
                            context.getString(R.string.island_dnd_off),
                            context.getString(R.string.island_dnd_follow),
                            context.getString(R.string.island_dnd_suppress_all)
                        ),
                        selectedIndex = when (config.suppressNotifOnDndMode) {
                            "FOLLOW_DND" -> 1
                            "SUPPRESS_ALL" -> 2
                            else -> 0
                        },
                        onSelect = { idx ->
                            val m = when (idx) {
                                1 -> "FOLLOW_DND"
                                2 -> "SUPPRESS_ALL"
                                else -> "OFF"
                            }
                            onUpdateConfig(config.copy(suppressNotifOnDndMode = m))
                        }
                    )
                }
            }
            1 -> AppearanceTab(
                config = config,
                onUpdateConfig = onUpdateConfig
            )
            2 -> FeaturesTab(
                config = config,
                writeSecureGranted = writeSecureGranted,
                bluetoothConnectGranted = bluetoothConnectGranted,
                onShizukuGranted = onShizukuGranted,
                onRequestBluetoothPermission = onRequestBluetoothPermission,
                onLanguageSelected = onLanguageSelected,
                onUpdateConfig = onUpdateConfig
            )
        }
    }
}
