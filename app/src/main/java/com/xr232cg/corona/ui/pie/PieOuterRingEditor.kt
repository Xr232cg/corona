package com.xr232cg.corona.ui.pie

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.OuterSliderType
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.SliderVisibilityMode
import com.xr232cg.corona.pie.OuterSliderController
import com.xr232cg.corona.ui.ConfigSlider
import com.xr232cg.corona.ui.ToggleRow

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
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToggleRow(
                    title = context.getString(R.string.pie_outer_enable),
                    checked = config.global.outerRingEnabled,
                    onCheckedChange = { checked ->
                        onUpdateConfig { cur -> cur.copy(global = cur.global.copy(outerRingEnabled = checked)) }
                    }
                )
                ConfigSlider(
                    label = context.getString(R.string.pie_outer_max_visible, config.global.outerRingMaxVisible),
                    value = config.global.outerRingMaxVisible.toFloat(),
                    range = 1f..3f,
                    steps = 1
                ) { v ->
                    onUpdateConfig { cur -> cur.copy(global = cur.global.copy(outerRingMaxVisible = v.toInt().coerceIn(1, 3))) }
                }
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
        }

        val sliders = config.outerSliders
        sliders.forEachIndexed { idx, slider ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "${OuterSliderController.shortGlyph(slider.type)}  ${context.getString(OuterSliderController.labelRes(slider.type))}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(enabled = idx > 0, onClick = {
                            val list = sliders.toMutableList()
                            val tmp = list[idx - 1]
                            list[idx - 1] = list[idx]
                            list[idx] = tmp
                            onUpdateConfig { it.copy(outerSliders = list) }
                        }) { Text("↑") }
                        TextButton(enabled = idx < sliders.lastIndex, onClick = {
                            val list = sliders.toMutableList()
                            val tmp = list[idx + 1]
                            list[idx + 1] = list[idx]
                            list[idx] = tmp
                            onUpdateConfig { it.copy(outerSliders = list) }
                        }) { Text("↓") }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PieChip(
                                label = context.getString(R.string.pie_vis_always),
                                selected = slider.visibilityMode == SliderVisibilityMode.ALWAYS,
                                onClick = {
                                    onUpdateConfig { cur ->
                                        cur.copy(outerSliders = cur.outerSliders.map { if (it.id == slider.id) it.copy(visibilityMode = SliderVisibilityMode.ALWAYS) else it })
                                    }
                                }
                            )
                            PieChip(
                                label = context.getString(R.string.pie_vis_conditional),
                                selected = slider.visibilityMode == SliderVisibilityMode.CONDITIONAL,
                                onClick = {
                                    onUpdateConfig { cur ->
                                        cur.copy(outerSliders = cur.outerSliders.map { if (it.id == slider.id) it.copy(visibilityMode = SliderVisibilityMode.CONDITIONAL) else it })
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
