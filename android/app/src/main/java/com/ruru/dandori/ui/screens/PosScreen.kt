@file:OptIn(ExperimentalLayoutApi::class)

package com.ruru.dandori.ui.screens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ruru.dandori.R
import com.ruru.dandori.data.AppError
import com.ruru.dandori.data.CartLine
import com.ruru.dandori.data.CheckoutInput
import com.ruru.dandori.data.OrderType
import com.ruru.dandori.data.Payment
import com.ruru.dandori.data.Problem
import com.ruru.dandori.data.fromDb
import com.ruru.dandori.db.Item
import com.ruru.dandori.domain.PricedOrder
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.Cart
import com.ruru.dandori.ui.ItemImage
import com.ruru.dandori.ui.Tab
import com.ruru.dandori.ui.UiMessage
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.EmptyText
import com.ruru.dandori.ui.components.ErrorText
import com.ruru.dandori.ui.components.Field
import com.ruru.dandori.ui.components.FormDialog
import com.ruru.dandori.ui.components.Heading
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.PrimaryButton
import com.ruru.dandori.ui.components.SecondaryButton
import com.ruru.dandori.ui.components.Segmented
import com.ruru.dandori.ui.components.SmallAction
import com.ruru.dandori.ui.message
import com.ruru.dandori.ui.money
import com.ruru.dandori.ui.problemRes
import com.ruru.dandori.ui.serialText
import com.ruru.dandori.ui.text
import com.ruru.dandori.ui.theme.LocalTokens

/** 點餐（F2）：左邊品項、右邊購物車 */
@Composable
fun PosScreen(vm: AppViewModel) {
    val v = vm.dataVersion
    val categories = remember(v) { vm.menu.categories() }
    val items = remember(v) { vm.menu.items() }
    val stock = remember(v) { vm.menu.stockLevels() }
    val images = remember(v) { vm.menu.imageStamps() }
    var categoryId by remember { mutableStateOf<String?>(null) }
    val itemMap = items.associateBy { it.id }

    fun stockOf(item: Item): Long? = if (item.track_stock.fromDb()) stock[item.id] ?: 0 else null

    fun tryAdd(item: Item) {
        val left = stockOf(item)
        when {
            item.sold_out.fromDb() -> vm.notice = UiMessage(problemRes(Problem.SOLD_OUT), listOf(item.name))
            left != null && Cart.qtyOf(vm.cartLines, item.id) + 1 > left -> vm.notice = UiMessage(problemRes(Problem.OUT_OF_STOCK), listOf(item.name))
            else -> vm.cartLines = Cart.add(vm.cartLines, item.id)
        }
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (items.isEmpty()) {
                EmptyText(stringResource(R.string.pos_no_menu))
                SecondaryButton(stringResource(R.string.pos_go_menu), "pos_go_menu") { vm.tab = Tab.MENU }
                return@Column
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(categoryId == null, { categoryId = null }, { Text(stringResource(R.string.pos_all)) }, Modifier.testTag("pos_category_all"))
                categories.forEach { c ->
                    FilterChip(categoryId == c.id, { categoryId = c.id }, { Text(c.name) }, Modifier.testTag("pos_category_${c.name}"))
                }
            }
            val categoryOrder = categories.mapIndexed { index, c -> c.id to index }.toMap()
            val shown = items.filter { categoryId == null || it.category_id == categoryId }
                .sortedWith(compareBy({ categoryOrder[it.category_id] ?: Int.MAX_VALUE }, { it.sort_order }, { it.name }))
            LazyVerticalGrid(GridCells.Adaptive(148.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.id }) { item -> ItemTile(vm, item, stockOf(item), images.isNotEmpty(), images[item.id]) { tryAdd(item) } }
            }
        }
        CartPanel(vm, itemMap, Modifier.width(400.dp).fillMaxHeight())
    }
}

/** 品項格固定高度，一排才會整齊；有圖片模式時每格上面都有圖片區（沒圖的顯示品名第一個字） */
@Composable
private fun ItemTile(vm: AppViewModel, item: Item, left: Long?, withImage: Boolean, imageStamp: Long?, onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    val unavailable = item.sold_out.fromDb() || (left != null && left <= 0)
    Column(
        Modifier
            .height(if (withImage) 220.dp else 116.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (unavailable) c.surfaceAlt else c.surface)
            .border(1.dp, c.outline, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("item_${item.name}"),
    ) {
        if (withImage) ItemImage(vm, item.id, imageStamp, item.name, Modifier.fillMaxWidth().height(104.dp))
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = if (unavailable) c.muted else c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(money(item.price), color = if (unavailable) c.muted else c.onSurface)
            when {
                item.sold_out.fromDb() -> Text(stringResource(R.string.pos_sold_out), color = c.danger)
                left != null -> Text(stringResource(R.string.pos_left, left), color = if (left <= 0) c.danger else c.muted)
            }
        }
    }
}

@Composable
private fun CartPanel(vm: AppViewModel, items: Map<String, Item>, modifier: Modifier) {
    val v = vm.dataVersion
    val threshold = remember(v) { vm.shop.shop()?.redeem_threshold ?: 10 }
    val member = remember(v, vm.memberId) { vm.memberId?.let { vm.members.byId(it) }?.takeIf { it.deleted_at == null } }
    val points = remember(v, member?.id) { member?.let { vm.members.points(it.id) } ?: 0 }
    val quickNotes = remember(v) { vm.shop.quickNotes() }
    val priced = remember(v, vm.cartLines) { vm.orders.quote(vm.cartLines, items) }
    var noteFor by remember { mutableStateOf<Int?>(null) }
    var checkout by remember { mutableStateOf(false) }
    val stock = remember(v) { vm.menu.stockLevels() }

    Panel(modifier) {
        Segmented(
            listOf(
                OrderType.DINE_IN to stringResource(R.string.type_dine_in),
                OrderType.TAKEOUT to stringResource(R.string.type_takeout),
                OrderType.DELIVERY to stringResource(R.string.type_delivery),
            ),
            vm.orderType,
            "order_type",
            Modifier.fillMaxWidth(),
        ) { vm.orderType = it }
        if (vm.orderType == OrderType.DINE_IN) Field(stringResource(R.string.pos_table), vm.tableNo, { vm.tableNo = it }, "pos_table", Modifier.fillMaxWidth())
        if (vm.orderType == OrderType.DELIVERY) Muted(stringResource(R.string.pos_delivery_hint))
        MemberBox(vm, member?.let { MemberView(it.id, it.name, it.phone, it.note, points) })

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (vm.cartLines.isEmpty()) item { EmptyText(stringResource(R.string.pos_cart_empty)) }
            itemsIndexed(vm.cartLines) { index, line ->
                val item = items[line.itemId] ?: return@itemsIndexed
                val usedPoints = Cart.redeemedCount(vm.cartLines) * threshold
                CartRow(
                    line = line,
                    item = item,
                    index = index,
                    canRedeem = member != null && !line.redeemed && item.earns_points.fromDb() && points - usedPoints >= threshold,
                    onQty = { qty ->
                        val left = if (item.track_stock.fromDb()) stock[item.id] ?: 0 else null
                        val total = Cart.qtyOf(vm.cartLines, item.id) - line.qty + qty
                        if (left != null && qty > line.qty && total > left) {
                            vm.notice = UiMessage(problemRes(Problem.OUT_OF_STOCK), listOf(item.name))
                        } else {
                            vm.cartLines = Cart.setQty(vm.cartLines, index, qty)
                        }
                    },
                    onNote = { noteFor = index },
                    onRedeem = { vm.cartLines = Cart.redeem(vm.cartLines, index) },
                    onUnredeem = { vm.cartLines = Cart.unredeem(vm.cartLines, index) },
                    onRemove = { vm.cartLines = Cart.setQty(vm.cartLines, index, 0) },
                )
            }
        }
        Field(stringResource(R.string.pos_order_note), vm.orderNote, { vm.orderNote = it }, "pos_order_note", Modifier.fillMaxWidth())
        Totals(priced)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(stringResource(R.string.pos_clear), "pos_clear", enabled = vm.cartLines.isNotEmpty()) { vm.clearCart() }
            PrimaryButton(stringResource(R.string.pos_checkout, money(priced.total)), "pos_checkout", Modifier.weight(1f), enabled = vm.cartLines.isNotEmpty()) { checkout = true }
        }
    }

    noteFor?.let { index ->
        val line = vm.cartLines.getOrNull(index)
        if (line == null) noteFor = null else NoteDialog(line.note.orEmpty(), quickNotes, { noteFor = null }) { note ->
            vm.cartLines = Cart.setNote(vm.cartLines, index, note)
            noteFor = null
        }
    }
    if (checkout) CheckoutDialog(vm, priced) { checkout = false }
}

@Composable
private fun Totals(priced: PricedOrder) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row { Body(stringResource(R.string.pos_subtotal), Modifier.weight(1f)); Body(money(priced.subtotal)) }
        if (priced.discount > 0) Row {
            Body(priced.promotion?.name.orEmpty(), Modifier.weight(1f))
            Body(money(-priced.discount), Modifier.testTag("pos_discount"))
        }
        Row {
            Text(stringResource(R.string.pos_total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(money(priced.total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("pos_total"))
        }
    }
}

@Composable
private fun CartRow(
    line: CartLine,
    item: Item,
    index: Int,
    canRedeem: Boolean,
    onQty: (Int) -> Unit,
    onNote: () -> Unit,
    onRedeem: () -> Unit,
    onUnredeem: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = LocalTokens.current.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.surfaceAlt, MaterialTheme.shapes.small)
            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            .testTag("cart_line_$index"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            line.note?.let { Muted(it) }
            if (line.redeemed) SmallAction(stringResource(R.string.pos_unredeem), "cart_unredeem_$index", onClick = onUnredeem)
            else if (canRedeem) SmallAction(stringResource(R.string.pos_redeem), "cart_redeem_$index", onClick = onRedeem)
        }
        MiniButton(stringResource(R.string.pos_note), "cart_note_$index", onClick = onNote)
        if (line.redeemed) {
            Body(stringResource(R.string.pos_redeemed_line), Modifier.padding(horizontal = 8.dp))
        } else {
            MiniButton("−", "cart_minus_$index") { onQty(line.qty - 1) }
            Text(line.qty.toString(), Modifier.widthIn(min = 20.dp).testTag("cart_qty_$index"), fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            MiniButton("＋", "cart_plus_$index") { onQty(line.qty + 1) }
            Text(money(item.price * line.qty), Modifier.width(56.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        MiniButton("✕", "cart_remove_$index", danger = true, onClick = onRemove)
    }
}

/** 購物車裡的小按鈕：40dp 見方，一行才放得下 */
@Composable
private fun MiniButton(text: String, tag: String, danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    Box(
        Modifier
            .widthIn(min = 40.dp)
            .height(40.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (danger) c.danger else MaterialTheme.colorScheme.primary, fontSize = 16.sp, maxLines = 1)
    }
}

private data class MemberView(val id: String, val name: String?, val phone: String, val note: String?, val points: Long)

@Composable
private fun MemberBox(vm: AppViewModel, member: MemberView?) {
    var phone by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<AppError?>(null) }
    var notFound by remember { mutableStateOf(false) }
    if (member != null) {
        Row(Modifier.fillMaxWidth().testTag("pos_member"), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Body(listOfNotNull(member.name, member.phone).joinToString(" "), bold = true)
                Body(stringResource(R.string.pos_member_points, member.points), Modifier.testTag("pos_member_points"))
                member.note?.let { Muted(stringResource(R.string.pos_member_note, it)) }
            }
            SmallAction(stringResource(R.string.pos_member_remove), "pos_member_remove") {
                vm.memberId = null
                var lines = vm.cartLines
                while (lines.any { it.redeemed }) lines = Cart.unredeem(lines, lines.indexOfFirst { it.redeemed })
                vm.cartLines = lines
            }
        }
        return
    }
    fun find() {
        error = null
        try {
            val found = vm.members.find(phone)
            if (found == null) notFound = true else { vm.memberId = found.id; phone = "" }
        } catch (e: AppError) {
            error = e
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(
            stringResource(R.string.pos_member_phone), phone, { phone = it; notFound = false; error = null }, "pos_member_phone", Modifier.weight(1f),
            number = true, onDone = ::find,
        )
        SecondaryButton(stringResource(R.string.pos_member_find), "pos_member_find", onClick = ::find)
    }
    error?.let { ErrorText(it.message().text()) }
    if (notFound) Row(verticalAlignment = Alignment.CenterVertically) {
        Muted(stringResource(R.string.pos_member_not_found), Modifier.weight(1f))
        SmallAction(stringResource(R.string.pos_member_create), "pos_member_create") {
            vm.attempt {
                vm.memberId = vm.members.save(null, phone, null, null).id
                phone = ""
                notFound = false
            }?.let { error = it }
        }
    }
}

@Composable
private fun NoteDialog(current: String, quickNotes: List<String>, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    var note by remember { mutableStateOf(current) }
    FormDialog(stringResource(R.string.pos_note_title), stringResource(R.string.save), null, { onSave(note) }, onDismiss) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickNotes.forEach { q ->
                FilterChip(false, { note = if (note.isBlank()) q else "$note、$q" }, { Text(q) }, Modifier.testTag("quick_note_$q"))
            }
        }
        Field(stringResource(R.string.pos_note), note, { note = it }, "note_input", Modifier.fillMaxWidth())
    }
}

@Composable
private fun CheckoutDialog(vm: AppViewModel, priced: PricedOrder, onDismiss: () -> Unit) {
    var payment by remember { mutableStateOf(Payment.CASH) }
    var received by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<AppError?>(null) }
    val cash = received.toLongOrNull()
    FormDialog(
        stringResource(R.string.checkout_title, money(priced.total)),
        stringResource(R.string.checkout_confirm),
        error?.message()?.text(),
        onConfirm = {
            var created: Long? = null
            error = vm.attempt {
                created = vm.orders.checkout(
                    vm.actor,
                    CheckoutInput(
                        lines = vm.cartLines,
                        type = vm.orderType,
                        tableNo = vm.tableNo,
                        note = vm.orderNote,
                        memberId = vm.memberId,
                        payment = payment,
                        cashReceived = if (payment == Payment.CASH) cash else null,
                    ),
                ).serial
            }
            created?.let {
                val change = if (payment == Payment.CASH && cash != null) cash - priced.total else 0
                vm.clearCart()
                vm.notice = if (change > 0) UiMessage(R.string.checkout_done_change, listOf(serialText(it), money(change)))
                else UiMessage(R.string.checkout_done, listOf(serialText(it)))
                onDismiss()
            }
        },
        onDismiss = onDismiss,
    ) {
        Segmented(
            listOf(Payment.CASH to stringResource(R.string.payment_cash), Payment.MOBILE to stringResource(R.string.payment_mobile)),
            payment,
            "payment",
            Modifier.fillMaxWidth(),
        ) { payment = it }
        if (payment == Payment.CASH) {
            Field(stringResource(R.string.checkout_received), received, { received = it.filter(Char::isDigit).take(7) }, "checkout_received", Modifier.fillMaxWidth(), number = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(R.string.checkout_exact), "cash_exact") { received = priced.total.toString() }
                cashSuggestions(priced.total).forEach { amount -> SecondaryButton(money(amount), "cash_$amount") { received = amount.toString() } }
            }
            when {
                cash == null -> Unit
                cash >= priced.total -> Text(
                    stringResource(R.string.checkout_change, money(cash - priced.total)),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("checkout_change"),
                )
                else -> ErrorText(stringResource(R.string.checkout_short, money(priced.total - cash)))
            }
        }
    }
}

/** 收現金的快捷金額：比應收多的下一個百元、500、1000，最多三個 */
internal fun cashSuggestions(total: Long): List<Long> = buildList {
    val next100 = (total + 99) / 100 * 100
    if (next100 > total) add(next100)
    if (500 > total) add(500L)
    if (1000 > total) add(1000L)
}.distinct().take(3)
