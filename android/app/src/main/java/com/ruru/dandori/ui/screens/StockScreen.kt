package com.ruru.dandori.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ruru.dandori.R
import com.ruru.dandori.data.AppError
import com.ruru.dandori.data.fromDb
import com.ruru.dandori.db.Item
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.UiMessage
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.Cell
import com.ruru.dandori.ui.components.EmptyText
import com.ruru.dandori.ui.components.Field
import com.ruru.dandori.ui.components.FormDialog
import com.ruru.dandori.ui.components.Heading
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.PrimaryButton
import com.ruru.dandori.ui.components.SecondaryButton
import com.ruru.dandori.ui.components.TableRow
import com.ruru.dandori.ui.message
import com.ruru.dandori.ui.mdhm
import com.ruru.dandori.ui.reasonRes
import com.ruru.dandori.ui.serialText
import com.ruru.dandori.ui.text
import com.ruru.dandori.ui.theme.LocalTokens

/** 庫存（F7）：賣完全員；補貨、盤點限老闆 */
@Composable
fun StockScreen(vm: AppViewModel) {
    val v = vm.dataVersion
    val items = remember(v) { vm.menu.items().filter { it.track_stock.fromDb() } }
    val stock = remember(v) { vm.menu.stockLevels() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = items.firstOrNull { it.id == selectedId } ?: items.firstOrNull()
    val moves = remember(v, selected?.id) { selected?.let { vm.menu.moves(it.id) }.orEmpty() }
    var restocking by remember { mutableStateOf(false) }
    var counting by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Heading(stringResource(R.string.stock_tracked), Modifier.weight(1f))
                if (vm.isOwner && items.isNotEmpty()) {
                    PrimaryButton(stringResource(R.string.stock_restock), "stock_restock") { restocking = true }
                    SecondaryButton(stringResource(R.string.stock_count), "stock_count") { counting = true }
                }
            }
            if (items.isEmpty()) {
                EmptyText(stringResource(R.string.stock_empty))
            } else {
                TableRow(header = true) {
                    Cell(stringResource(R.string.menu_col_name), 2f, bold = true)
                    Cell(stringResource(R.string.menu_col_left), 1f, bold = true)
                    Cell(stringResource(R.string.menu_col_sold_out), 1f, bold = true)
                }
                LazyColumn {
                    items(items, key = { it.id }) { item ->
                        val c = LocalTokens.current.colors
                        TableRow(
                            Modifier
                                .background(if (item.id == selected?.id) c.surfaceAlt else c.surface, MaterialTheme.shapes.small)
                                .clickable { selectedId = item.id }
                                .testTag("stock_${item.name}"),
                        ) {
                            Cell(item.name, 2f)
                            Cell((stock[item.id] ?: 0).toString(), 1f, bold = true)
                            Row(Modifier.weight(1f)) {
                                Switch(item.sold_out.fromDb(), { on -> vm.act { vm.menu.setSoldOut(item.id, on) } })
                            }
                        }
                    }
                }
            }
            Muted(stringResource(R.string.stock_untracked_hint))
        }
        Panel(Modifier.width(400.dp).fillMaxHeight()) {
            Heading(selected?.let { stringResource(R.string.stock_moves_of, it.name) } ?: stringResource(R.string.stock_moves))
            if (selected != null && moves.isEmpty()) EmptyText(stringResource(R.string.stock_moves_empty))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(moves, key = { it.id }) { m ->
                    val qty = if (m.qty > 0) "+${m.qty}" else m.qty.toString()
                    val order = m.order_serial?.let { " " + serialText(it) }.orEmpty()
                    Body("${mdhm(m.created_at)} ${stringResource(reasonRes(m.reason))} $qty$order")
                    Muted(m.staff_name + (m.note?.let { "「$it」" }.orEmpty()))
                }
            }
        }
    }

    if (restocking) RestockDialog(vm, items, selected?.id) { restocking = false }
    if (counting) CountDialog(vm, items, stock) { counting = false }
}

@Composable
private fun RestockDialog(vm: AppViewModel, items: List<Item>, defaultId: String?, onDismiss: () -> Unit) {
    var itemId by remember { mutableStateOf(defaultId ?: items.first().id) }
    var qty by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<AppError?>(null) }
    FormDialog(
        stringResource(R.string.stock_restock),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = { error = vm.attempt { vm.menu.restock(vm.actor, itemId, qty.toLongOrNull(), note) }; if (error == null) onDismiss() },
        onDismiss = onDismiss,
    ) {
        items.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    val chosen = item.id == itemId
                    if (chosen) PrimaryButton(item.name, "restock_item_${item.name}") { itemId = item.id }
                    else SecondaryButton(item.name, "restock_item_${item.name}") { itemId = item.id }
                }
            }
        }
        Field(stringResource(R.string.stock_qty), qty, { qty = it.filter(Char::isDigit).take(5) }, "restock_qty", number = true)
        Field(stringResource(R.string.stock_note), note, { note = it }, "restock_note", Modifier.fillMaxWidth(), placeholder = stringResource(R.string.stock_note_example))
    }
}

@Composable
private fun CountDialog(vm: AppViewModel, items: List<Item>, stock: Map<String, Long>, onDismiss: () -> Unit) {
    val actual = remember { mutableStateMapOf<String, String>() }
    var error by remember { mutableStateOf<AppError?>(null) }
    FormDialog(
        stringResource(R.string.stock_count),
        stringResource(R.string.stock_count_submit),
        error?.message()?.text(),
        onConfirm = {
            var written = 0
            error = vm.attempt {
                written = vm.menu.submitCount(vm.actor, actual.filterValues { it.isNotBlank() }.mapValues { it.value.toLong() })
            }
            if (error == null) {
                vm.notice = UiMessage(R.string.stock_count_done, listOf(written))
                onDismiss()
            }
        },
        onDismiss = onDismiss,
    ) {
        Muted(stringResource(R.string.stock_count_hint))
        items.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Body(item.name, Modifier.width(140.dp))
                Body(stringResource(R.string.stock_system_qty, stock[item.id] ?: 0), Modifier.width(120.dp))
                Field(stringResource(R.string.stock_actual), actual[item.id].orEmpty(), { actual[item.id] = it.filter(Char::isDigit).take(5) }, "count_${item.name}", Modifier.width(140.dp), number = true)
            }
        }
    }
}
