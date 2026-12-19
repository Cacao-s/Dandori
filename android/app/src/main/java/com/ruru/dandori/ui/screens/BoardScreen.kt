package com.ruru.dandori.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ruru.dandori.R
import com.ruru.dandori.data.BoardOrder
import com.ruru.dandori.data.fromDb
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.ConfirmDialog
import com.ruru.dandori.ui.components.EmptyText
import com.ruru.dandori.ui.components.Heading
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.PrimaryButton
import com.ruru.dandori.ui.components.SmallAction
import com.ruru.dandori.ui.hm
import com.ruru.dandori.ui.money
import com.ruru.dandori.ui.orderTypeRes
import com.ruru.dandori.ui.paymentRes
import com.ruru.dandori.ui.serialText

/** 出餐看板（F3）：製作中 → 可取餐 → 已完成；作廢限老闆 */
@Composable
fun BoardScreen(vm: AppViewModel) {
    val board = remember(vm.dataVersion) { vm.orders.board() }
    var voiding by remember { mutableStateOf<BoardOrder?>(null) }
    var showVoided by remember { mutableStateOf(false) }
    val voided = board.filter { it.order.status == "void" }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                Triple("making", R.string.status_making, R.string.board_advance_ready),
                Triple("ready", R.string.status_ready, R.string.board_advance_done),
                Triple("done", R.string.status_done, null),
            ).forEach { (status, title, action) ->
                val orders = board.filter { it.order.status == status }.let { list ->
                    if (status == "done") list.sortedByDescending { it.order.status_at }.take(20) else list
                }
                Panel(Modifier.weight(1f).fillMaxHeight().testTag("board_$status")) {
                    Heading(stringResource(R.string.board_column, stringResource(title), orders.size))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (orders.isEmpty()) item { EmptyText(stringResource(R.string.board_empty)) }
                        items(orders, key = { it.order.id }) { o ->
                            OrderCard(
                                o,
                                actionLabel = action?.let { stringResource(it) },
                                canVoid = vm.isOwner,
                                onAdvance = { vm.act { vm.orders.advance(o.order.id) } },
                                onVoid = { voiding = o },
                            )
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Body(stringResource(R.string.board_voided_today, voided.size))
            if (voided.isNotEmpty()) SmallAction(stringResource(if (showVoided) R.string.collapse else R.string.expand), "board_toggle_voided") { showVoided = !showVoided }
        }
        if (showVoided) voided.forEach { o ->
            Muted("${serialText(o.order.serial)} ${money(o.order.total)} ${o.order.voided_at?.let { hm(it) }.orEmpty()}")
        }
    }

    voiding?.let { o ->
        val tracked = o.lines.joinToString("、") { "${it.name} × ${it.qty}" }
        ConfirmDialog(
            title = stringResource(R.string.void_title, serialText(o.order.serial)),
            text = stringResource(R.string.void_text, money(o.order.total), tracked),
            confirmLabel = stringResource(R.string.void_confirm),
            danger = true,
            onConfirm = {
                vm.act { vm.orders.void(vm.actor, o.order.id) }
                voiding = null
            },
            onDismiss = { voiding = null },
        )
    }
}

@Composable
private fun OrderCard(o: BoardOrder, actionLabel: String?, canVoid: Boolean, onAdvance: () -> Unit, onVoid: () -> Unit) {
    val order = o.order
    Column(Modifier.fillMaxWidth().testTag("order_${serialText(order.serial)}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Heading("${serialText(order.serial)} ${stringResource(orderTypeRes(order.type))}${order.table_no?.let { " $it" }.orEmpty()}", Modifier.weight(1f))
            Muted(hm(order.created_at))
        }
        o.lines.forEach { line ->
            val extras = listOfNotNull(line.note, if (line.redeemed.fromDb()) stringResource(R.string.board_redeemed) else null)
            Body("• ${line.name} × ${line.qty}${if (extras.isEmpty()) "" else "  " + extras.joinToString(" ")}")
        }
        order.note?.let { Muted(it) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Muted("${money(order.total)}・${stringResource(paymentRes(order.payment))}")
            Spacer(Modifier.weight(1f))
            if (canVoid) SmallAction(stringResource(R.string.void_action), "void_${serialText(order.serial)}", danger = true, onClick = onVoid)
            actionLabel?.let { PrimaryButton(it, "advance_${serialText(order.serial)}", onClick = onAdvance) }
        }
    }
}
