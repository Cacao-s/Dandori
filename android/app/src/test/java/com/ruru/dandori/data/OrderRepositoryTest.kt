package com.ruru.dandori.data

import com.ruru.dandori.TestShop
import com.ruru.dandori.domain.PromotionKind
import com.ruru.dandori.domain.PromotionRule
import com.ruru.dandori.domain.PromotionScope
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class OrderRepositoryTest {

    private lateinit var t: TestShop
    private lateinit var tea: String
    private lateinit var pudding: String
    private lateinit var clerk: Actor

    @Before
    fun setUp() {
        t = TestShop()
        val drinks = t.category("飲料")
        val desserts = t.category("甜點")
        tea = t.item(drinks, "紅茶", 30)
        pudding = t.item(desserts, "布丁", 45, trackStock = true)
        t.menu.restock(t.owner, pudding, 3, "早上烤的")
        t.promotions.save(t.owner, PromotionRule("", "第二杯半價", PromotionKind.SECOND, PromotionScope.CATEGORY, setOf(drinks), 50))
        val s = t.staff.add(t.owner, "小美", Role.STAFF, "5678")
        clerk = Actor(s.id, Role.STAFF)
    }

    private fun cashOrder(received: Long, vararg lines: CartLine) =
        t.orders.checkout(clerk, CheckoutInput(lines.toList(), OrderType.TAKEOUT, payment = Payment.CASH, cashReceived = received))

    @Test
    fun checkoutPricesSnapshotsAndDeductsStock() {
        val order = cashOrder(100, CartLine(tea, 2, "少冰"), CartLine(pudding, 1))
        assertEquals(105, order.subtotal)
        assertEquals(15, order.discount)
        assertEquals(90, order.total)
        assertEquals("第二杯半價", order.promotion_name)
        assertEquals(100L, order.cash_received)
        assertEquals(1L, order.serial)
        assertEquals("2026-12-15", order.business_date)
        assertEquals(clerk.id, order.staff_id)
        assertEquals(2, t.menu.stockOf(pudding))
        val lines = t.orders.lines(order.id)
        assertEquals(listOf("紅茶", "布丁"), lines.map { it.name })
        assertEquals("少冰", lines[0].note)

        t.menu.saveItem(tea, t.menu.items().first { it.id == tea }.category_id, "大杯紅茶", 35, true, false, 0)
        assertEquals("紅茶", t.orders.lines(order.id)[0].name)
    }

    @Test
    fun serialRestartsEachDayAndVoidKeepsNumber() {
        assertEquals(1L, cashOrder(30, CartLine(tea, 1)).serial)
        val second = cashOrder(30, CartLine(tea, 1))
        t.orders.void(t.owner, second.id)
        assertEquals(3L, cashOrder(30, CartLine(tea, 1)).serial)
        t.clock.set("2026-12-16T08:00")
        val nextDay = cashOrder(30, CartLine(tea, 1))
        assertEquals(1L, nextDay.serial)
        assertEquals("2026-12-16", nextDay.business_date)
    }

    @Test
    fun rejectsShortCashSoldOutAndEmptyCart() {
        assertEquals(Problem.CASH_SHORT, assertThrows(AppError::class.java) { cashOrder(50, CartLine(tea, 2), CartLine(pudding, 1)) }.problem)
        assertEquals(Problem.CART_EMPTY, assertThrows(AppError::class.java) { cashOrder(0) }.problem)
        t.menu.setSoldOut(tea, true)
        val e = assertThrows(AppError::class.java) { cashOrder(100, CartLine(tea, 1)) }
        assertEquals(Problem.SOLD_OUT, e.problem)
        assertEquals("紅茶", e.arg)
        assertEquals(3, t.menu.stockOf(pudding))
        assertEquals(0, t.orders.board().size)
    }

    @Test
    fun mobilePaymentHasNoCashAndTableOnlyForDineIn() {
        val takeout = t.orders.checkout(clerk, CheckoutInput(listOf(CartLine(tea, 1)), OrderType.TAKEOUT, tableNo = "5", payment = Payment.MOBILE, cashReceived = 100))
        assertNull(takeout.cash_received)
        assertNull(takeout.table_no)
        val dineIn = t.orders.checkout(clerk, CheckoutInput(listOf(CartLine(tea, 1)), OrderType.DINE_IN, tableNo = " 5 ", payment = Payment.MOBILE))
        assertEquals("5", dineIn.table_no)
    }

    @Test
    fun boardAdvancesAndOnlyOwnerVoids() {
        val order = cashOrder(100, CartLine(pudding, 2))
        t.orders.advance(order.id)
        assertEquals("ready", t.orders.board().single().order.status)
        t.orders.advance(order.id)
        t.orders.advance(order.id)
        assertEquals("done", t.orders.board().single().order.status)

        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.orders.void(clerk, order.id) }.problem)
        t.orders.void(t.owner, order.id)
        val voided = t.orders.board().single().order
        assertEquals("void", voided.status)
        assertEquals(t.owner.id, voided.voided_by)
        assertEquals(3, t.menu.stockOf(pudding))
        assertEquals(Problem.ORDER_ALREADY_VOID, assertThrows(AppError::class.java) { t.orders.void(t.owner, order.id) }.problem)
        assertEquals(3, t.menu.stockOf(pudding))
    }

    @Test
    fun reportIsOwnerOnlyAndSeparatesVoids() {
        cashOrder(100, CartLine(tea, 2), CartLine(pudding, 1))
        val voided = cashOrder(30, CartLine(tea, 1))
        t.orders.void(t.owner, voided.id)
        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.orders.report(clerk, LocalDate.parse("2026-12-15"), LocalDate.parse("2026-12-15")) }.problem)
        val r = t.orders.report(t.owner, LocalDate.parse("2026-12-15"), LocalDate.parse("2026-12-15"))
        assertEquals(90, r.revenue)
        assertEquals(1, r.orderCount)
        assertEquals(1, r.voidCount)
        assertEquals(30, r.voidAmount)
        assertEquals(15, r.discount)
        val empty = t.orders.report(t.owner, LocalDate.parse("2026-12-16"), LocalDate.parse("2026-12-16"))
        assertEquals(0, empty.orderCount)
    }

    @Test
    fun redeemNeedsMember() {
        val e = assertThrows(AppError::class.java) {
            t.orders.checkout(clerk, CheckoutInput(listOf(CartLine(tea, 1, redeemed = true)), OrderType.TAKEOUT, payment = Payment.MOBILE))
        }
        assertEquals(Problem.MEMBER_REQUIRED, e.problem)
    }
}
