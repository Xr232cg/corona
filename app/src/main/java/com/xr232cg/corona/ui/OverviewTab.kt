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
import com.xr232cg.corona.R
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
        !accessibilityEnabled -> context.getString(R.string.overview_status_no_a11y)
        !config.islandEnabled -> context.getString(R.string.overview_status_disabled)
        else -> context.getString(R.string.overview_status_running)
    }

    val enabledStr = context.getString(R.string.status_enabled)
    val disabledStr = context.getString(R.string.status_disabled)
    val notSetStr = context.getString(R.string.status_not_set)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    context.getString(R.string.overview_master_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.overview_enable_island),
                    subtitle = statusText,
                    checked = config.islandEnabled,
                    onCheckedChange = onToggleIsland
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.overview_permissions_title),
                    style = MaterialTheme.typography.titleMedium
                )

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
}
