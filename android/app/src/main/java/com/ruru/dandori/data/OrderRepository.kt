package com.ruru.dandori.data

import com.ruru.dandori.db.DandoriDatabase
import com.ruru.dandori.db.Item
import com.ruru.dandori.db.Order_line
import com.ruru.dandori.db.Orders
import com.ruru.dandori.domain.PriceLine
import com.ruru.dandori.domain.PricedOrder
import com.ruru.dandori.domain.Pricing
import com.ruru.dandori.domain.ReportLine
import com.ruru.dandori.domain.ReportOrder
import com.ruru.dandori.domain.Reports
import com.ruru.dandori.domain.SalesReport
import java.time.Clock
import java.time.LocalDate

enum class OrderType(val code: String) {
    DINE_IN("dine_in"),
    TAKEOUT("takeout"),
    DELIVERY("delivery");

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

enum class Payment(val code: String) {
    CASH("cash"),
    MOBILE("mobile");

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

enum class OrderStatus(val code: String) {
    MAKING("making"),
    READY("ready"),
    DONE("done"),
    VOID("void");

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

/** 購物車的一行；兌換的那行 qty 固定 1 */
data class CartLine(val itemId: String, val qty: Int, val note: String? = null, val redeemed: Boolean = false)

data class CheckoutInput(
    val lines: List<CartLine>,
    val type: OrderType,
    val tableNo: String? = null,
    val note: String? = null,
    val memberId: String? = null,
    val payment: Payment,
    val cashReceived: Long? = null,
)

data class BoardOrder(val order: Orders, val lines: List<Order_line>)

/** 點餐結帳（F2）、出餐與作廢（F3）、報表（F9） */
class OrderRepository(
    private val db: DandoriDatabase,
    private val promotions: PromotionRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    private val q get() = db.orderQueries

    fun priceLines(lines: List<CartLine>, items: Map<String, Item>): List<PriceLine> = lines.mapNotNull { line ->
        val item = items[line.itemId] ?: return@mapNotNull null
        PriceLine(item.id, item.category_id, item.price, line.qty, line.redeemed)
    }

    /** 畫面即時顯示的小計、折扣、應收 */
    fun quote(lines: List<CartLine>, items: Map<String, Item>): PricedOrder =
        Pricing.price(priceLines(lines, items), promotions.rules(), clock.localNow())

    /** 成立訂單：驗證、計價、流水號、扣庫存、加減點數，全部在同一個交易裡 */
    fun checkout(actor: Actor, input: CheckoutInput): Orders {
        if (input.lines.isEmpty()) fail(Problem.CART_EMPTY)
        if (input.lines.any { it.qty <= 0 || (it.redeemed && it.qty != 1) }) fail(Problem.QTY_INVALID)
        val orderId = newId()
        db.transaction {
            val now = clock.millis()
            val items = input.lines.map { it.itemId }.distinct().associateWith { id ->
                db.menuQueries.itemById(id).executeAsOneOrNull()?.takeIf { it.deleted_at == null } ?: fail(Problem.ITEM_GONE)
            }
            items.values.forEach { if (it.sold_out.fromDb()) fail(Problem.SOLD_OUT, it.name) }
            val qtyByItem = input.lines.groupBy { it.itemId }.mapValues { (_, lines) -> lines.sumOf { it.qty } }
            qtyByItem.forEach { (itemId, qty) ->
                val item = items.getValue(itemId)
                if (item.track_stock.fromDb() && qty > db.menuQueries.stockOf(itemId).executeAsOne()) fail(Problem.OUT_OF_STOCK, item.name)
            }

            val member = input.memberId?.let { db.memberQueries.memberById(it).executeAsOneOrNull()?.takeIf { m -> m.deleted_at == null } }
            val redeemed = input.lines.filter { it.redeemed }
            val threshold = db.shopQueries.shop().executeAsOne().redeem_threshold
            if (redeemed.isNotEmpty()) {
                if (member == null) fail(Problem.MEMBER_REQUIRED)
                redeemed.forEach { if (!items.getValue(it.itemId).earns_points.fromDb()) fail(Problem.NOT_EARNABLE, items.getValue(it.itemId).name) }
                if (db.memberQueries.pointsOf(member.id).executeAsOne() < redeemed.size * threshold) fail(Problem.POINTS_SHORT)
            }

            val priced = Pricing.price(priceLines(input.lines, items), promotions.rules(), clock.localNow())
            val cash = if (input.payment == Payment.CASH) {
                val received = input.cashReceived ?: fail(Problem.CASH_SHORT)
                if (received < priced.total) fail(Problem.CASH_SHORT)
                received
            } else {
                null
            }

            val date = clock.today().toString()
            val serial = q.nextSerial(date).executeAsOne()
            q.insertOrder(
                orderId, date, serial, now, actor.id, member?.id, input.type.code,
                input.tableNo.blankToNull()?.takeIf { input.type == OrderType.DINE_IN }, input.note.blankToNull(),
                priced.subtotal, priced.discount, priced.total, priced.promotion?.id, priced.promotion?.name,
                input.payment.code, cash, now,
            )
            input.lines.forEachIndexed { index, line ->
                val item = items.getValue(line.itemId)
                q.insertLine(
                    newId(), orderId, index + 1L, item.id, item.category_id, item.name, item.price, line.qty.toLong(),
                    line.note.blankToNull(), line.redeemed.toDb(), item.earns_points,
                )
            }
            qtyByItem.forEach { (itemId, qty) ->
                if (items.getValue(itemId).track_stock.fromDb()) {
                    db.menuQueries.insertStockMove(newId(), itemId, -qty.toLong(), "sale", orderId, actor.id, null, now)
                }
            }
            if (member != null) {
                val earned = input.lines.filter { !it.redeemed && items.getValue(it.itemId).earns_points.fromDb() }.sumOf { it.qty }
                if (earned > 0) db.memberQueries.insertPointMove(newId(), member.id, earned.toLong(), "earn", orderId, actor.id, now)
                if (redeemed.isNotEmpty()) {
                    db.memberQueries.insertPointMove(newId(), member.id, -redeemed.size * threshold, "redeem", orderId, actor.id, now)
                }
            }
        }
        return q.orderById(orderId).executeAsOne()
    }

    /** 製作中 → 可取餐 → 已完成 */
    fun advance(orderId: String) {
        val order = q.orderById(orderId).executeAsOneOrNull() ?: fail(Problem.ORDER_NOT_FOUND)
        val next = when (OrderStatus.of(order.status)) {
            OrderStatus.MAKING -> OrderStatus.READY
            OrderStatus.READY -> OrderStatus.DONE
            else -> return
        }
        q.setStatus(next.code, clock.millis(), orderId)
    }

    /** 作廢：改狀態、庫存加回、點數倒回（老闆） */
    fun void(actor: Actor, orderId: String) {
        requireOwner(actor)
        db.transaction {
            val order = q.orderById(orderId).executeAsOneOrNull() ?: fail(Problem.ORDER_NOT_FOUND)
            if (order.status == OrderStatus.VOID.code) fail(Problem.ORDER_ALREADY_VOID)
            val now = clock.millis()
            q.voidOrder(now, now, actor.id, orderId)
            db.menuQueries.saleMovesForOrder(orderId).executeAsList().forEach { move ->
                db.menuQueries.insertStockMove(newId(), move.item_id, -move.qty, "void", orderId, actor.id, null, now)
            }
            db.memberQueries.pointNetForOrder(orderId).executeAsList().forEach { net ->
                val points = net.points ?: 0
                if (points != 0L) db.memberQueries.insertPointMove(newId(), net.member_id, -points, "void", orderId, actor.id, now)
            }
        }
    }

    fun lines(orderId: String): List<Order_line> = q.linesForOrder(orderId).executeAsList()

    /** 今天的訂單與明細（出餐看板） */
    fun board(date: LocalDate = clock.today()): List<BoardOrder> {
        val lines = q.linesForDate(date.toString()).executeAsList().groupBy { it.order_id }
        return q.ordersForDate(date.toString()).executeAsList().map { BoardOrder(it, lines[it.id].orEmpty()) }
    }

    fun report(actor: Actor, from: LocalDate, to: LocalDate): SalesReport {
        requireOwner(actor)
        val orders = q.ordersBetween(from.toString(), to.toString()).executeAsList()
        val lines = q.linesBetween(from.toString(), to.toString()).executeAsList()
        return Reports.summarize(
            orders.map { ReportOrder(it.id, it.total, it.discount, it.payment, it.status) },
            lines.map { ReportLine(it.order_id, it.item_id, it.name, it.price, it.qty.toInt(), it.redeemed.fromDb()) },
        )
    }
}
