package com.xr232cg.corona.ui.pie

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.OuterSliderType
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.SliderVisibilityMode
import com.xr232cg.corona.pie.OuterSliderController
import com.xr232cg.corona.ui.CoronaSectionCard
import com.xr232cg.corona.ui.CoronaSegmentedBar
import com.xr232cg.corona.ui.CoronaSliderRow
import com.xr232cg.corona.ui.CoronaToggleRow

@Composable
fun PieOuterRingEditor(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var canWriteSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canWriteSettings = Settings.System.canWrite(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CoronaSectionCard(title = context.getString(R.string.pie_subtab_outer)) {
            CoronaToggleRow(
                title = context.getString(R.string.pie_outer_enable),
                checked = config.global.outerRingEnabled,
                onCheckedChange = { checked ->
                    onUpdateConfig { cur -> cur.copy(global = cur.global.copy(outerRingEnabled = checked)) }
                }
            )
            CoronaSliderRow(
                label = context.getString(R.string.pie_outer_max_visible, config.global.outerRingMaxVisible),
                valueText = "${config.global.outerRingMaxVisible}",
                value = config.global.outerRingMaxVisible.toFloat(),
                range = 1f..3f,
                steps = 1,
                onChange = { v ->
                    onUpdateConfig { cur -> cur.copy(global = cur.global.copy(outerRingMaxVisible = v.toInt().coerceIn(1, 3))) }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val statusText = context.getString(
                    if (canWriteSettings) R.string.status_granted else R.string.status_not_granted
                )
                Text(
                    context.getString(R.string.pie_write_settings_status, statusText),
                    style = MaterialTheme.typography.bodySmall
                )
                if (!canWriteSettings) {
                    OutlinedButton(onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        runCatching { context.startActivity(intent) }
                    }) {
                        Text(context.getString(R.string.pie_grant_write_settings))
                    }
                }
            }
        }

        val sliders = config.outerSliders
        sliders.forEachIndexed { idx, slider ->
            CoronaSectionCard(title = "") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(OuterSliderController.iconRes(slider.type)),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        context.getString(OuterSliderController.labelRes(slider.type)),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(enabled = idx > 0, onClick = {
                        val list = sliders.toMutableList()
                        val tmp = list[idx - 1]
                        list[idx - 1] = list[idx]
                        list[idx] = tmp
                        onUpdateConfig { it.copy(outerSliders = list) }
                    }) {
                        Icon(painterResource(R.drawable.ic_corona_up), contentDescription = "Move up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(enabled = idx < sliders.lastIndex, onClick = {
                        val list = sliders.toMutableList()
                        val tmp = list[idx + 1]
                        list[idx + 1] = list[idx]
                        list[idx] = tmp
                        onUpdateConfig { it.copy(outerSliders = list) }
                    }) {
                        Icon(painterResource(R.drawable.ic_corona_down), contentDescription = "Move down", modifier = Modifier.size(18.dp))
                    }
                    Switch(
                        checked = slider.enabled,
                        onCheckedChange = { checked ->
                            onUpdateConfig { cur ->
                                cur.copy(outerSliders = cur.outerSliders.map { if (it.id == slider.id) it.copy(enabled = checked) else it })
                            }
                        }
                    )
                }
                if (slider.type == OuterSliderType.VOICE_CALL_VOLUME) {
                    CoronaSegmentedBar(
                        options = listOf(
                            context.getString(R.string.pie_vis_always),
                            context.getString(R.string.pie_vis_conditional)
                        ),
                        selectedIndex = if (slider.visibilityMode == SliderVisibilityMode.ALWAYS) 0 else 1,
                        onSelect = { i ->
                            val mode = if (i == 0) SliderVisibilityMode.ALWAYS else SliderVisibilityMode.CONDITIONAL
                            onUpdateConfig { cur ->
                                cur.copy(outerSliders = cur.outerSliders.map { if (it.id == slider.id) it.copy(visibilityMode = mode) else it })
                            }
                        }
                    )
                }
            }
        }
    }
}
