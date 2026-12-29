package com.xr232cg.corona.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.SurfaceStyle

@Composable
fun ConfigSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    CoronaToggleRow(title, subtitle, checked, enabled, onCheckedChange)
}

@Composable
fun CoronaToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun CoronaSectionCard(
    title: String,
    subtitle: String? = null,
    @DrawableRes iconRes: Int? = null,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember(collapsible, initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (collapsible) it.clickable { expanded = !expanded } else it },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (collapsible) {
                    Icon(
                        painter = painterResource(
                            if (expanded) R.drawable.ic_corona_up else R.drawable.ic_corona_down
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (!collapsible || expanded) {
                content()
            }
        }
    }
}

@Composable
fun CoronaSegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable(enabled = enabled) { onSelect(idx) }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            selected -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CoronaSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    enabled: Boolean = true,
    onChange: (Float) -> Unit,
    onStepMinus: (() -> Unit)? = null,
    onStepPlus: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onStepMinus != null) {
                    StepCircleButton("−", enabled, onStepMinus)
                }
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.primary
                )
                if (onStepPlus != null) {
                    StepCircleButton("+", enabled, onStepPlus)
                }
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            enabled = enabled
        )
    }
}

@Composable
private fun StepCircleButton(
    symbol: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoronaColorSwatchRow(
    label: String,
    selectedColorArgb: Long,
    presets: List<Long>,
    allowAlphaSlider: Boolean = false,
    onColorSelected: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val selectedRgb = selectedColorArgb and 0x00FFFFFFL
            presets.forEach { preset ->
                val isSelected = (preset and 0x00FFFFFFL) == selectedRgb
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(preset.toInt()))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable {
                            val currentAlpha = selectedColorArgb and 0xFF000000L
                            val merged = if (allowAlphaSlider) currentAlpha or (preset and 0x00FFFFFFL) else preset
                            onColorSelected(merged)
                        }
                )
            }
        }
        if (allowAlphaSlider) {
            val alphaFrac = ((selectedColorArgb ushr 24) and 0xFFL).toFloat() / 255f
            CoronaSliderRow(
                label = LocalContext.current.getString(R.string.ui_opacity),
                valueText = "${(alphaFrac * 100).toInt()}%",
                value = alphaFrac,
                range = 0.15f..1f,
                onChange = { next ->
                    val a = (next.coerceIn(0.15f, 1f) * 255f).toLong() shl 24
                    onColorSelected(a or (selectedColorArgb and 0x00FFFFFFL))
                }
            )
        }
    }
}

@Composable
fun CoronaStylePickerRow(
    selectedStyle: SurfaceStyle,
    onSelect: (SurfaceStyle) -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StylePreviewCard(
            style = SurfaceStyle.MINIMAL,
            label = context.getString(R.string.style_minimal),
            selected = selectedStyle == SurfaceStyle.MINIMAL,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(SurfaceStyle.MINIMAL) }
        )
        StylePreviewCard(
            style = SurfaceStyle.FROSTED_GLASS,
            label = context.getString(R.string.style_frosted_glass),
            selected = selectedStyle == SurfaceStyle.FROSTED_GLASS,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(SurfaceStyle.FROSTED_GLASS) }
        )
        StylePreviewCard(
            style = SurfaceStyle.RETRO_3D,
            label = context.getString(R.string.style_retro_3d),
            selected = selectedStyle == SurfaceStyle.RETRO_3D,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(SurfaceStyle.RETRO_3D) }
        )
    }
}

@Composable
private fun StylePreviewCard(
    style: SurfaceStyle,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        ) {
            val w = size.width
            val h = size.height
            val rad = CornerRadius(h * 0.45f, h * 0.45f)
            when (style) {
                SurfaceStyle.MINIMAL -> {
                    drawRoundRect(color = Color(0xFF101014), cornerRadius = rad)
                    drawRoundRect(
                        color = Color(0x33FFFFFF),
                        cornerRadius = rad,
                        style = Stroke(width = 1.5f)
                    )
                }
                SurfaceStyle.FROSTED_GLASS -> {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0x6688B8FF), Color(0x33222630)),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        ),
                        cornerRadius = rad
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xAAFFFFFF), Color(0x22FFFFFF)),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        ),
                        cornerRadius = rad,
                        style = Stroke(width = 2f)
                    )
                }
                SurfaceStyle.RETRO_3D -> {
                    // Extruded bottom-right base
                    drawRoundRect(
                        color = Color(0xFF0A0A0D),
                        topLeft = Offset(3f, 4f),
                        size = Size(w - 3f, h - 4f),
                        cornerRadius = rad
                    )
                    // Raised top-left face
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF3A3E4A), Color(0xFF1E2028)),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        ),
                        topLeft = Offset(0f, 0f),
                        size = Size(w - 4f, h - 5f),
                        cornerRadius = rad
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0x88FFFFFF), Color(0x66000000)),
                            start = Offset.Zero,
                            end = Offset(w - 4f, h - 5f)
                        ),
                        topLeft = Offset(0f, 0f),
                        size = Size(w - 4f, h - 5f),
                        cornerRadius = rad,
                        style = Stroke(width = 2f)
                    )
                }
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
