package com.xr232cg.corona.ui.pie

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.core.model.PieSubMenu
import com.xr232cg.corona.pie.ActionRegistry
import java.util.UUID

@Composable
fun PieMenusEditor(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    var editingMenuId by remember { mutableStateOf<String?>(null) }
    var renamingMenu by remember { mutableStateOf<PieSubMenu?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val referencedIds = remember(config.rightWheelSlots, config.leftWheelSlots) {
        (config.rightWheelSlots + config.leftWheelSlots)
            .filter { it.type == PieSlotType.MENU_REF }
            .mapTo(HashSet()) { it.targetId }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        config.menus.forEach { menu ->
            val isReferenced = menu.id in referencedIds
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(menu.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                context.getString(
                                    if (isReferenced) R.string.pie_menu_referenced else R.string.pie_menu_unreferenced
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = menu.enabled,
                            onCheckedChange = { checked ->
                                onUpdateConfig { cur ->
                                    cur.copy(menus = cur.menus.map { if (it.id == menu.id) it.copy(enabled = checked) else it })
                                }
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingMenuId = menu.id }) {
                            Text(context.getString(R.string.pie_menu_edit_items, menu.items.size))
                        }
                        TextButton(onClick = { renamingMenu = menu }) {
                            Text(context.getString(R.string.pie_menu_rename))
                        }
                        TextButton(onClick = {
                            onUpdateConfig { cur ->
                                cur.copy(menus = cur.menus.filterNot { it.id == menu.id })
                            }
                        }) {
                            Text(context.getString(R.string.pie_delete))
                        }
                    }
                }
            }
        }

        Button(onClick = { showCreateDialog = true }) {
            Text(context.getString(R.string.pie_add_menu))
        }
    }

    val editingMenu = config.menus.firstOrNull { it.id == editingMenuId }
    if (editingMenu != null) {
        MenuItemsEditorDialog(
            config = config,
            menu = editingMenu,
            onDismiss = { editingMenuId = null },
            onUpdateItems = { newItems ->
                onUpdateConfig { cur ->
                    cur.copy(menus = cur.menus.map { if (it.id == editingMenu.id) it.copy(items = newItems) else it })
                }
            }
        )
    }

    if (showCreateDialog || renamingMenu != null) {
        var text by remember(renamingMenu) { mutableStateOf(renamingMenu?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                renamingMenu = null
            },
            title = {
                Text(
                    context.getString(
                        if (renamingMenu != null) R.string.pie_menu_rename else R.string.pie_add_menu
                    )
                )
            },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isNotEmpty()) {
                        val target = renamingMenu
                        if (target != null) {
                            onUpdateConfig { cur ->
                                cur.copy(menus = cur.menus.map { if (it.id == target.id) it.copy(name = trimmed) else it })
                            }
                        } else {
                            onUpdateConfig { cur ->
                                cur.copy(
                                    menus = cur.menus + PieSubMenu(
                                        id = "menu_${UUID.randomUUID().toString().take(8)}",
                                        name = trimmed
                                    )
                                )
                            }
                        }
                    }
                    showCreateDialog = false
                    renamingMenu = null
                }) { Text(context.getString(R.string.pie_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    renamingMenu = null
                }) { Text(context.getString(R.string.pie_close)) }
            }
        )
    }
}

@Composable
private fun MenuItemsEditorDialog(
    config: PieConfig,
    menu: PieSubMenu,
    onDismiss: () -> Unit,
    onUpdateItems: (List<PieSlotItem>) -> Unit
) {
    val context = LocalContext.current
    var showAddPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(menu.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    itemsIndexed(menu.items, key = { _, item -> item.id }) { idx, item ->
                        val label = ActionRegistry.actionByName(item.targetId)
                            ?.let { context.getString(ActionRegistry.labelRes(it)) } ?: item.targetId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, modifier = Modifier.weight(1f))
                            TextButton(enabled = idx > 0, onClick = {
                                val list = menu.items.toMutableList()
                                val tmp = list[idx - 1]
                                list[idx - 1] = list[idx]
                                list[idx] = tmp
                                onUpdateItems(list)
                            }) { Text("↑") }
                            TextButton(enabled = idx < menu.items.lastIndex, onClick = {
                                val list = menu.items.toMutableList()
                                val tmp = list[idx + 1]
                                list[idx + 1] = list[idx]
                                list[idx] = tmp
                                onUpdateItems(list)
                            }) { Text("↓") }
                            Switch(
                                checked = item.enabled,
                                onCheckedChange = { checked ->
                                    onUpdateItems(menu.items.map { if (it.id == item.id) it.copy(enabled = checked) else it })
                                }
                            )
                            TextButton(onClick = {
                                onUpdateItems(menu.items.filterNot { it.id == item.id })
                            }) { Text("✕") }
                        }
                    }
                }
                OutlinedButton(onClick = { showAddPicker = true }) {
                    Text(context.getString(R.string.pie_menu_add_item))
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(context.getString(R.string.pie_close)) }
        }
    )

    if (showAddPicker) {
        SlotTargetPickerDialog(
            config = config,
            allowMenuRef = false,
            onDismiss = { showAddPicker = false },
            onSelected = { type, targetId ->
                onUpdateItems(
                    menu.items + PieSlotItem(
                        id = "mi_${UUID.randomUUID().toString().take(8)}",
                        enabled = true,
                        type = type,
                        targetId = targetId
                    )
                )
                showAddPicker = false
            }
        )
    }
}
