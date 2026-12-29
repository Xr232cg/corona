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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.PieActionId
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.pie.ActionRegistry
import com.xr232cg.corona.ui.ToggleRow
import java.util.UUID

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

    val activeSide = if (config.global.independentSideWheels) editingSide else PieSide.RIGHT
    val slots = if (activeSide == PieSide.LEFT) config.leftWheelSlots else config.rightWheelSlots

    fun replaceSlots(newSlots: List<PieSlotItem>) {
        onUpdateConfig { cur ->
            if (activeSide == PieSide.LEFT) cur.copy(leftWheelSlots = newSlots)
            else cur.copy(rightWheelSlots = newSlots)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToggleRow(
                    title = context.getString(R.string.pie_independent_wheels),
                    checked = config.global.independentSideWheels,
                    onCheckedChange = { checked ->
                        onUpdateConfig { cur -> cur.copy(global = cur.global.copy(independentSideWheels = checked)) }
                    }
                )
                if (config.global.independentSideWheels) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PieChip(
                            label = context.getString(R.string.pie_editing_right),
                            selected = editingSide == PieSide.RIGHT,
                            onClick = { editingSide = PieSide.RIGHT }
                        )
                        PieChip(
                            label = context.getString(R.string.pie_editing_left),
                            selected = editingSide == PieSide.LEFT,
                            onClick = { editingSide = PieSide.LEFT }
                        )
                    }
                }

                // Live orientation preview arc
                val enabledSlots = slots.filter { it.enabled }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(top = 6.dp)
                ) {
                    val radius = size.minDimension * 0.72f
                    val cx = if (activeSide == PieSide.RIGHT) size.width - 12f else 12f
                    val cy = size.height * 0.5f
                    val strokeW = 28f
                    val topLeft = Offset(cx - radius, cy - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)
                    val totalSweep = 164f
                    val startOffset = if (activeSide == PieSide.RIGHT) 180f - totalSweep * 0.5f else -totalSweep * 0.5f

                    if (enabledSlots.isNotEmpty()) {
                        val step = totalSweep / enabledSlots.size
                        enabledSlots.forEachIndexed { idx, slot ->
                            val color = if (slot.type == PieSlotType.MENU_REF) Color(0xFF0A84FF) else Color(0xFF2D2D36)
                            drawArc(
                                color = color,
                                startAngle = startOffset + idx * step + 1.5f,
                                sweepAngle = (step - 3f).coerceAtLeast(3f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW)
                            )
                        }
                    }
                    drawCircle(
                        color = Color(0x44FFFFFF),
                        radius = radius * 0.36f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }

        slots.forEachIndexed { idx, slot ->
            val label = when (slot.type) {
                PieSlotType.ACTION -> ActionRegistry.actionByName(slot.targetId)
                    ?.let { context.getString(ActionRegistry.labelRes(it)) } ?: slot.targetId
                PieSlotType.MENU_REF -> config.menus.firstOrNull { it.id == slot.targetId }?.name ?: slot.targetId
            }
            val typeTag = if (slot.type == PieSlotType.MENU_REF) "MENU" else "ACTION"

            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                    TextButton(
                        enabled = idx > 0,
                        onClick = {
                            val list = slots.toMutableList()
                            val tmp = list[idx - 1]
                            list[idx - 1] = list[idx]
                            list[idx] = tmp
                            replaceSlots(list)
                        }
                    ) { Text("↑") }
                    TextButton(
                        enabled = idx < slots.lastIndex,
                        onClick = {
                            val list = slots.toMutableList()
                            val tmp = list[idx + 1]
                            list[idx + 1] = list[idx]
                            list[idx] = tmp
                            replaceSlots(list)
                        }
                    ) { Text("↓") }
                    Switch(
                        checked = slot.enabled,
                        onCheckedChange = { checked ->
                            replaceSlots(slots.map { if (it.id == slot.id) it.copy(enabled = checked) else it })
                        }
                    )
                    TextButton(onClick = { replaceSlots(slots.filterNot { it.id == slot.id }) }) {
                        Text("✕")
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { addingNewSlot = true }) {
                Text(context.getString(R.string.pie_add_slot))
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PieChip(
                            label = context.getString(R.string.pie_slot_type_actions),
                            selected = !showMenusTab,
                            onClick = { showMenusTab = false }
                        )
                        PieChip(
                            label = context.getString(R.string.pie_slot_type_menus),
                            selected = showMenusTab,
                            onClick = { showMenusTab = true }
                        )
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    if (!showMenusTab || !allowMenuRef) {
                        items(PieActionId.entries) { act ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelected(PieSlotType.ACTION, act.name) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(ActionRegistry.shortGlyph(act), style = MaterialTheme.typography.titleMedium)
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("⊞", style = MaterialTheme.typography.titleMedium)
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
