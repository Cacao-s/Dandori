package com.ruru.dandori.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesAndReportsTest {

    @Test
    fun staffCodes() {
        assertEquals("002", Rules.normalizeCode("2"))
        assertEquals("012", Rules.normalizeCode(" 12 "))
        assertEquals("", Rules.normalizeCode("abc"))
        assertEquals("002", Rules.nextCode("001"))
        assertEquals("001", Rules.nextCode("000"))
    }

    @Test
    fun phonesAndPins() {
        assertEquals("0912345678", Rules.normalizePhone("0912-345-678"))
        assertTrue(Rules.isPhone("0912345678"))
        assertFalse(Rules.isPhone("1234567"))
        assertTrue(Rules.isPin("0000"))
        assertFalse(Rules.isPin("123"))
        assertFalse(Rules.isPin("12a4"))
    }

    @Test
    fun timesAndWeeks() {
        assertTrue(Rules.isTime("09:30"))
        assertFalse(Rules.isTime("24:00"))
        assertFalse(Rules.isTime("9:30"))
        val tuesday = LocalDate.parse("2026-12-15")
        assertEquals(LocalDate.parse("2026-12-14"), Rules.weekStart(tuesday))
        assertEquals(LocalDate.parse("2026-12-20"), Rules.weekDates(tuesday).last())
        assertEquals(LocalDate.parse("2026-12-21"), Rules.weekStart(LocalDate.parse("2026-12-21")))
        assertEquals(508, Rules.workMinutes(0, 508 * 60_000L + 59_000))
    }

    @Test
    fun reportExcludesVoidAndRanksItems() {
        val orders = listOf(
            ReportOrder("o1", 90, 15, "cash", "done"),
            ReportOrder("o2", 60, 0, "mobile", "making"),
            ReportOrder("o3", 45, 0, "cash", "void"),
        )
        val lines = listOf(
            ReportLine("o1", "tea", "紅茶", 30, 2, false),
            ReportLine("o1", "pudding", "布丁", 45, 1, false),
            ReportLine("o2", "tea", "紅茶", 30, 1, true),
            ReportLine("o2", "tea", "紅茶", 30, 2, false),
            ReportLine("o3", "pudding", "布丁", 45, 1, false),
        )
        val r = Reports.summarize(orders, lines)
        assertEquals(150, r.revenue)
        assertEquals(2, r.orderCount)
        assertEquals(75, r.averageTicket)
        assertEquals(90, r.cash)
        assertEquals(60, r.mobile)
        assertEquals(15, r.discount)
        assertEquals(1, r.redeemedQty)
        assertEquals(1, r.voidCount)
        assertEquals(45, r.voidAmount)
        assertEquals(listOf("tea", "pudding"), r.topItems.map { it.itemId })
        assertEquals(5, r.topItems[0].qty)
        assertEquals(120, r.topItems[0].amount)
    }

    @Test
    fun averageTicketRoundsHalfUp() {
        val orders = listOf(ReportOrder("a", 10, 0, "cash", "done"), ReportOrder("b", 5, 0, "cash", "done"))
        assertEquals(8, Reports.summarize(orders, emptyList()).averageTicket)
    }
}
