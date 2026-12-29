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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.SurfaceStyle

@Composable
fun OverviewTab(
    config: IslandConfig,
    pieConfig: PieConfig,
    accessibilityEnabled: Boolean,
    notificationEnabled: Boolean,
    batteryUnrestricted: Boolean,
    onToggleIsland: (Boolean) -> Unit,
    onTogglePie: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val piePaused by CoronaEventBus.piePaused.collectAsState()
    val statusText = when {
        !accessibilityEnabled -> context.getString(R.string.overview_status_no_a11y)
        !config.islandEnabled -> context.getString(R.string.overview_status_disabled)
        else -> context.getString(R.string.overview_status_running)
    }

    val enabledStr = context.getString(R.string.status_enabled)
    val disabledStr = context.getString(R.string.status_disabled)
    val notSetStr = context.getString(R.string.status_not_set)

    val islandStyleLabel = when (SurfaceStyle.fromName(config.islandSurfaceStyle)) {
        SurfaceStyle.MINIMAL -> context.getString(R.string.style_minimal)
        SurfaceStyle.FROSTED_GLASS -> context.getString(R.string.style_frosted_glass)
        SurfaceStyle.RETRO_3D -> context.getString(R.string.style_retro_3d)
    }
    val pieStyleLabel = when (pieConfig.global.surfaceStyle) {
        SurfaceStyle.MINIMAL -> context.getString(R.string.style_minimal)
        SurfaceStyle.FROSTED_GLASS -> context.getString(R.string.style_frosted_glass)
        SurfaceStyle.RETRO_3D -> context.getString(R.string.style_retro_3d)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CoronaSectionCard(title = context.getString(R.string.overview_master_title)) {
            CoronaToggleRow(
                title = context.getString(R.string.overview_enable_island),
                subtitle = statusText,
                checked = config.islandEnabled,
                onCheckedChange = onToggleIsland
            )
            Text(
                text = context.getString(R.string.overview_style_summary, islandStyleLabel, pieStyleLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        CoronaSectionCard(title = context.getString(R.string.overview_pie_title)) {
            CoronaToggleRow(
                title = context.getString(R.string.overview_pie_enable),
                subtitle = context.getString(if (piePaused) R.string.pie_paused_banner else R.string.pie_tile_active),
                checked = pieConfig.global.pieEnabled,
                onCheckedChange = onTogglePie
            )
            OutlinedButton(onClick = { CoronaEventBus.setPiePaused(!piePaused) }) {
                Text(context.getString(if (piePaused) R.string.pie_resume_btn else R.string.pie_pause_btn))
            }
        }

        CoronaSectionCard(title = context.getString(R.string.overview_permissions_title)) {
            Text(
                context.getString(
                    R.string.overview_a11y_status,
                    if (accessibilityEnabled) enabledStr else disabledStr
                )
            )
            Button(onClick = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }) { Text(context.getString(R.string.overview_a11y_btn)) }

            HorizontalDivider()

            Text(
                context.getString(
                    R.string.overview_notif_status,
                    if (notificationEnabled) enabledStr else disabledStr
                )
            )
            Button(onClick = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }) { Text(context.getString(R.string.overview_notif_btn)) }

            HorizontalDivider()

            Text(
                context.getString(
                    R.string.overview_battery_status,
                    if (batteryUnrestricted) enabledStr else notSetStr
                )
            )
            Button(onClick = {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                context.startActivity(intent)
            }) { Text(context.getString(R.string.overview_battery_btn)) }

            Text(
                context.getString(R.string.overview_oneui_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
