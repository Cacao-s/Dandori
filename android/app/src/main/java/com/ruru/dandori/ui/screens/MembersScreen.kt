package com.ruru.dandori.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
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
import com.ruru.dandori.data.AppError
import com.ruru.dandori.db.Member
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.ConfirmDialog
import com.ruru.dandori.ui.components.EmptyText
import com.ruru.dandori.ui.components.Field
import com.ruru.dandori.ui.components.FormDialog
import com.ruru.dandori.ui.components.Heading
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.PrimaryButton
import com.ruru.dandori.ui.components.SmallAction
import com.ruru.dandori.ui.components.Title
import com.ruru.dandori.ui.md
import com.ruru.dandori.ui.message
import com.ruru.dandori.ui.money
import com.ruru.dandori.ui.paymentRes
import com.ruru.dandori.ui.serialText
import com.ruru.dandori.ui.text
import com.ruru.dandori.ui.theme.LocalTokens

/** 會員（F6，全員）：左邊搜尋清單、右邊點數與消費紀錄 */
@Composable
fun MembersScreen(vm: AppViewModel) {
    val v = vm.dataVersion
    var query by remember { mutableStateOf("") }
    val list = remember(v, query) { vm.members.search(query) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Member?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Member?>(null) }
    val selected = remember(v, selectedId) { selectedId?.let { vm.members.byId(it) }?.takeIf { it.deleted_at == null } }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(Modifier.width(380.dp).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(stringResource(R.string.members_search), query, { query = it }, "members_search", Modifier.weight(1f))
                PrimaryButton(stringResource(R.string.members_add), "members_add") { creating = true }
            }
            if (list.isEmpty()) EmptyText(stringResource(if (query.isBlank()) R.string.members_empty else R.string.members_no_match))
            LazyColumn {
                items(list, key = { it.id }) { m ->
                    val c = LocalTokens.current.colors
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (m.id == selectedId) c.surfaceAlt else c.surface, MaterialTheme.shapes.small)
                            .clickable { selectedId = m.id }
                            .padding(8.dp)
                            .testTag("member_${m.phone}"),
                    ) {
                        Body(m.name ?: "－", Modifier.weight(1f))
                        Body(m.phone, Modifier.weight(1.5f))
                        Body(stringResource(R.string.points_n, m.points))
                    }
                }
            }
        }
        Panel(Modifier.weight(1f).fillMaxHeight()) {
            if (selected == null) {
                EmptyText(stringResource(R.string.members_pick))
            } else {
                MemberDetail(vm, selected, onEdit = { editing = selected }, onDelete = { deleting = selected })
            }
        }
    }

    if (creating || editing != null) {
        MemberDialog(vm, editing) { saved ->
            creating = false
            editing = null
            saved?.let { selectedId = it }
        }
    }
    deleting?.let { m ->
        ConfirmDialog(
            title = stringResource(R.string.members_delete_title),
            text = stringResource(R.string.members_delete_text, m.phone),
            confirmLabel = stringResource(R.string.members_delete),
            danger = true,
            onConfirm = { vm.act { vm.members.delete(m.id) }; deleting = null; selectedId = null },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun MemberDetail(vm: AppViewModel, m: Member, onEdit: () -> Unit, onDelete: () -> Unit) {
    val v = vm.dataVersion
    val points = remember(v, m.id) { vm.members.points(m.id) }
    val threshold = remember(v) { vm.shop.shop()?.redeem_threshold ?: 10 }
    val top = remember(v, m.id) { vm.members.topItems(m.id) }
    val orders = remember(v, m.id) { vm.members.orders(m.id) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Title(listOfNotNull(m.name, m.phone).joinToString("  "), Modifier.weight(1f))
        SmallAction(stringResource(R.string.edit), "member_edit", onClick = onEdit)
        SmallAction(stringResource(R.string.members_delete), "member_delete", danger = true, onClick = onDelete)
    }
    Body(stringResource(R.string.members_points_line, points, threshold), Modifier.testTag("member_points"), bold = true)
    m.note?.let { Body(stringResource(R.string.pos_member_note, it)) }
    Body(
        if (top.isEmpty()) stringResource(R.string.members_top_none)
        else stringResource(R.string.members_top, top.joinToString("、") { "${it.name} ${it.qty}" }),
    )
    Heading(stringResource(R.string.members_history))
    if (orders.isEmpty()) EmptyText(stringResource(R.string.members_history_empty))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(orders, key = { it.id }) { o ->
            val voided = if (o.status == "void") stringResource(R.string.members_voided) else ""
            Column {
                Body("${md(o.created_at)} ${serialText(o.serial)} ${money(o.total)} ${stringResource(paymentRes(o.payment))}$voided")
            }
        }
    }
}

@Composable
private fun MemberDialog(vm: AppViewModel, member: Member?, onDone: (String?) -> Unit) {
    var phone by remember { mutableStateOf(member?.phone.orEmpty()) }
    var name by remember { mutableStateOf(member?.name.orEmpty()) }
    var note by remember { mutableStateOf(member?.note.orEmpty()) }
    var error by remember { mutableStateOf<AppError?>(null) }
    FormDialog(
        stringResource(if (member == null) R.string.members_add else R.string.members_edit),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = {
            var id: String? = null
            error = vm.attempt { id = vm.members.save(member?.id, phone, name, note).id }
            if (error == null) onDone(id)
        },
        onDismiss = { onDone(null) },
    ) {
        Field(stringResource(R.string.members_phone), phone, { phone = it }, "member_phone", Modifier.fillMaxWidth(), number = true)
        Field(stringResource(R.string.members_name), name, { name = it }, "member_name", Modifier.fillMaxWidth())
        Field(stringResource(R.string.members_note), note, { note = it }, "member_note", Modifier.fillMaxWidth())
        Muted(stringResource(R.string.members_phone_hint))
    }
}
