package com.xr232cg.corona.ui.pie

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.PieActionId
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.core.model.SurfaceStyle
import com.xr232cg.corona.pie.ActionRegistry
import com.xr232cg.corona.pie.PieGeometry
import com.xr232cg.corona.pie.PieLayoutMetrics
import com.xr232cg.corona.ui.CoronaSectionCard
import com.xr232cg.corona.ui.CoronaSegmentedBar
import com.xr232cg.corona.ui.CoronaToggleRow
import java.util.UUID

@Composable
fun PieWheelPreviewCard(
    config: PieConfig,
    activeSide: PieSide,
    simulateHover: Boolean,
    onSimulateHoverChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val slots = if (activeSide == PieSide.LEFT) config.leftWheelSlots else config.rightWheelSlots
    val enabledSlots = slots.filter { it.enabled }
    val g = config.global
    val style = g.surfaceStyle
    val androidPath = remember { AndroidPath() }
    val tempOval = remember { RectF() }

    CoronaSectionCard(
        title = context.getString(R.string.ui_preview_title)
    ) {
        CoronaToggleRow(
            title = context.getString(R.string.pie_preview_hover),
            checked = simulateHover,
            onCheckedChange = onSimulateHoverChange
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .padding(top = 4.dp)
        ) {
            val scale = 0.56f
            val metrics = PieLayoutMetrics.compute(
                global = g,
                density = density * scale,
                hasSliders = g.outerRingEnabled
            )
            val cx = if (activeSide == PieSide.RIGHT) size.width - 14f else 14f
            val cy = size.height * 0.5f
            val totalSweep = g.totalSweepDeg
            val startOffset = if (activeSide == PieSide.RIGHT) 180f - totalSweep * 0.5f else -totalSweep * 0.5f
            val baseColor = Color(g.panelBgColor)
            val selColor = Color(g.selectedBgColor)
            val sliderColor = Color(g.sliderFillColor)

            val hoverIdx = if (simulateHover && enabledSlots.isNotEmpty()) enabledSlots.size / 2 else -1

            // Outer slider ring preview
            if (g.outerRingEnabled) {
                val visibleSliders = config.outerSliders.filter { it.enabled }.take(g.outerRingMaxVisible.coerceIn(1, 3))
                if (visibleSliders.isNotEmpty()) {
                    val sStep = totalSweep / visibleSliders.size
                    visibleSliders.forEachIndexed { idx, _ ->
                        val sStart = startOffset + idx * sStep + 3f
                        val sEnd = sStart + (sStep - 6f).coerceAtLeast(8f)
                        PieGeometry.buildRoundedSectorPath(
                            outPath = androidPath,
                            tempOval = tempOval,
                            cx = cx,
                            cy = cy,
                            innerR = metrics.outerInnerR,
                            outerR = metrics.outerOuterR,
                            startDeg = sStart,
                            endDeg = sEnd,
                            gapPx = 0f,
                            cornerR = metrics.sliderStrokePx * 0.45f
                        )
                        drawPath(path = androidPath.asComposePath(), color = Color(0x44FFFFFF))
                        val fillEnd = sStart + (sEnd - sStart) * (0.45f + idx * 0.18f).coerceAtMost(0.92f)
                        PieGeometry.buildRoundedSectorPath(
                            outPath = androidPath,
                            tempOval = tempOval,
                            cx = cx,
                            cy = cy,
                            innerR = metrics.outerInnerR,
                            outerR = metrics.outerOuterR,
                            startDeg = sStart,
                            endDeg = fillEnd,
                            gapPx = 0f,
                            cornerR = metrics.sliderStrokePx * 0.45f
                        )
                        drawPath(path = androidPath.asComposePath(), color = sliderColor.copy(alpha = 0.85f))
                    }
                }
            }

            // Layer 1 sectors
            if (enabledSlots.isNotEmpty()) {
                val step = totalSweep / enabledSlots.size
                enabledSlots.forEachIndexed { idx, slot ->
                    val isSel = idx == hoverIdx
                    val alphaMul = if (hoverIdx >= 0 && !isSel) g.unselectedAlpha else 1f
                    val fillColor = when {
                        isSel -> selColor
                        slot.type == PieSlotType.MENU_REF -> selColor.copy(alpha = 0.35f * g.baseSlotAlpha * alphaMul)
                        else -> baseColor.copy(alpha = g.baseSlotAlpha * alphaMul)
                    }
                    val sink = if (isSel && style == SurfaceStyle.RETRO_3D) g.retroBevelDepthDp * density * scale * 0.55f else 0f
                    if (style == SurfaceStyle.RETRO_3D) {
                        val depth = g.retroBevelDepthDp * density * scale
                        PieGeometry.buildRoundedSectorPath(
                            outPath = androidPath,
                            tempOval = tempOval,
                            cx = cx + depth * 0.5f,
                            cy = cy + depth * 0.85f,
                            innerR = metrics.l1InnerR,
                            outerR = metrics.l1OuterR,
                            startDeg = startOffset + idx * step,
                            endDeg = startOffset + (idx + 1) * step,
                            gapPx = metrics.slotGapPx,
                            cornerR = metrics.sectorCornerPx
                        )
                        drawPath(path = androidPath.asComposePath(), color = Color(0xCC06070A))
                    }

                    PieGeometry.buildRoundedSectorPath(
                        outPath = androidPath,
                        tempOval = tempOval,
                        cx = cx + sink * 0.5f,
                        cy = cy + sink * 0.85f,
                        innerR = metrics.l1InnerR,
                        outerR = metrics.l1OuterR,
                        startDeg = startOffset + idx * step,
                        endDeg = startOffset + (idx + 1) * step,
                        gapPx = metrics.slotGapPx,
                        cornerR = metrics.sectorCornerPx
                    )
                    val cp = androidPath.asComposePath()
                    drawPath(path = cp, color = fillColor)
                    val strokeColor = when (style) {
                        SurfaceStyle.MINIMAL -> Color(0x28FFFFFF).copy(alpha = 0.25f * alphaMul)
                        SurfaceStyle.FROSTED_GLASS -> Color(0x88FFFFFF).copy(alpha = 0.55f * alphaMul)
                        SurfaceStyle.RETRO_3D -> Color(if (isSel) 0x99FFFFFF else 0x55FFFFFF)
                    }
                    drawPath(path = cp, color = strokeColor, style = Stroke(width = if (style == SurfaceStyle.MINIMAL) 1.2f else 2f))
                }
            }

            // Center hub
            drawCircle(
                color = baseColor.copy(alpha = 0.88f),
                radius = metrics.deadR * 0.86f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color(0x44FFFFFF),
                radius = metrics.deadR * 0.86f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6f)
            )
        }
    }
}

@Composable
fun PieWheelEditor(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit,
    onResetDefault: () -> Unit
) {
    val context = LocalContext.current
    var editingSide by remember { mutableStateOf(PieSide.RIGHT) }
    var pickingForSlotId by remember { mutableStateOf<String?>(null) }
    var addingNewSlot by remember { mutableStateOf(false) }
    var simulateHover by remember { mutableStateOf(false) }

    val activeSide = if (config.global.independentSideWheels) editingSide else PieSide.RIGHT
    val slots = if (activeSide == PieSide.LEFT) config.leftWheelSlots else config.rightWheelSlots

    fun replaceSlots(newSlots: List<PieSlotItem>) {
        onUpdateConfig { cur ->
            if (activeSide == PieSide.LEFT) cur.copy(leftWheelSlots = newSlots)
            else cur.copy(rightWheelSlots = newSlots)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CoronaSectionCard(title = context.getString(R.string.pie_subtab_wheel)) {
            CoronaToggleRow(
                title = context.getString(R.string.pie_independent_wheels),
                checked = config.global.independentSideWheels,
                onCheckedChange = { checked ->
                    onUpdateConfig { cur -> cur.copy(global = cur.global.copy(independentSideWheels = checked)) }
                }
            )
            if (config.global.independentSideWheels) {
                CoronaSegmentedBar(
                    options = listOf(
                        context.getString(R.string.pie_editing_right),
                        context.getString(R.string.pie_editing_left)
                    ),
                    selectedIndex = if (editingSide == PieSide.RIGHT) 0 else 1,
                    onSelect = { idx -> editingSide = if (idx == 0) PieSide.RIGHT else PieSide.LEFT }
                )
            }
        }

        PieWheelPreviewCard(
            config = config,
            activeSide = activeSide,
            simulateHover = simulateHover,
            onSimulateHoverChange = { simulateHover = it }
        )

        slots.forEachIndexed { idx, slot ->
            val label = when (slot.type) {
                PieSlotType.ACTION -> ActionRegistry.actionByName(slot.targetId)
                    ?.let { context.getString(ActionRegistry.labelRes(it)) } ?: slot.targetId
                PieSlotType.MENU_REF -> config.menus.firstOrNull { it.id == slot.targetId }?.name ?: slot.targetId
            }
            val iconRes = when (slot.type) {
                PieSlotType.ACTION -> ActionRegistry.actionByName(slot.targetId)
                    ?.let { ActionRegistry.iconRes(it) } ?: R.drawable.ic_corona_menu_grid
                PieSlotType.MENU_REF -> R.drawable.ic_corona_menu_grid
            }
            val typeTag = if (slot.type == PieSlotType.MENU_REF) "MENU" else "ACTION"

            CoronaSectionCard(title = "") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = if (slot.type == PieSlotType.MENU_REF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { pickingForSlotId = slot.id }
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            typeTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        enabled = idx > 0,
                        onClick = {
                            val list = slots.toMutableList()
                            val tmp = list[idx - 1]
                            list[idx - 1] = list[idx]
                            list[idx] = tmp
                            replaceSlots(list)
                        }
                    ) {
                        Icon(painterResource(R.drawable.ic_corona_up), contentDescription = "Move up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        enabled = idx < slots.lastIndex,
                        onClick = {
                            val list = slots.toMutableList()
                            val tmp = list[idx + 1]
                            list[idx + 1] = list[idx]
                            list[idx] = tmp
                            replaceSlots(list)
                        }
                    ) {
                        Icon(painterResource(R.drawable.ic_corona_down), contentDescription = "Move down", modifier = Modifier.size(18.dp))
                    }
                    Switch(
                        checked = slot.enabled,
                        onCheckedChange = { checked ->
                            replaceSlots(slots.map { if (it.id == slot.id) it.copy(enabled = checked) else it })
                        }
                    )
                    IconButton(onClick = { replaceSlots(slots.filterNot { it.id == slot.id }) }) {
                        Icon(painterResource(R.drawable.ic_corona_close), contentDescription = "Remove", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { addingNewSlot = true }) {
                Icon(painterResource(R.drawable.ic_corona_add), contentDescription = null, modifier = Modifier.size(16.dp))
                Text(context.getString(R.string.pie_add_slot), modifier = Modifier.padding(start = 6.dp))
            }
            OutlinedButton(onClick = onResetDefault) {
                Text(context.getString(R.string.pie_reset_default))
            }
        }
    }

    if (pickingForSlotId != null || addingNewSlot) {
        SlotTargetPickerDialog(
            config = config,
            allowMenuRef = true,
            onDismiss = {
                pickingForSlotId = null
                addingNewSlot = false
            },
            onSelected = { type, targetId ->
                val targetSlotId = pickingForSlotId
                if (addingNewSlot) {
                    replaceSlots(
                        slots + PieSlotItem(
                            id = "slot_${UUID.randomUUID().toString().take(8)}",
                            enabled = true,
                            type = type,
                            targetId = targetId
                        )
                    )
                } else if (targetSlotId != null) {
                    replaceSlots(
                        slots.map {
                            if (it.id == targetSlotId) it.copy(type = type, targetId = targetId) else it
                        }
                    )
                }
                pickingForSlotId = null
                addingNewSlot = false
            }
        )
    }
}

@Composable
fun SlotTargetPickerDialog(
    config: PieConfig,
    allowMenuRef: Boolean,
    onDismiss: () -> Unit,
    onSelected: (PieSlotType, String) -> Unit
) {
    val context = LocalContext.current
    var showMenusTab by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.pie_pick_slot_content)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (allowMenuRef) {
                    CoronaSegmentedBar(
                        options = listOf(
                            context.getString(R.string.pie_slot_type_actions),
                            context.getString(R.string.pie_slot_type_menus)
                        ),
                        selectedIndex = if (showMenusTab) 1 else 0,
                        onSelect = { showMenusTab = it == 1 }
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    if (!showMenusTab || !allowMenuRef) {
                        items(PieActionId.entries) { act ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelected(PieSlotType.ACTION, act.name) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(ActionRegistry.iconRes(act)),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(context.getString(ActionRegistry.labelRes(act)))
                            }
                        }
                    } else {
                        items(config.menus, key = { it.id }) { menu ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelected(PieSlotType.MENU_REF, menu.id) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_corona_menu_grid),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(menu.name)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.pie_close))
            }
        }
    )
}

@Composable
fun PieChip(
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
