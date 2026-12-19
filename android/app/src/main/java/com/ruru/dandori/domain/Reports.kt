package com.ruru.dandori.domain

data class ReportOrder(
    val id: String,
    val total: Long,
    val discount: Long,
    val payment: String,
    val status: String,
)

data class ReportLine(
    val orderId: String,
    val itemId: String,
    val name: String,
    val price: Long,
    val qty: Int,
    val redeemed: Boolean,
)

data class TopItem(val itemId: String, val name: String, val qty: Int, val amount: Long)

data class SalesReport(
    val revenue: Long,
    val orderCount: Int,
    val averageTicket: Long,
    val cash: Long,
    val mobile: Long,
    val discount: Long,
    val redeemedQty: Int,
    val voidCount: Int,
    val voidAmount: Long,
    val topItems: List<TopItem>,
)

/** 報表（features.md F9）：作廢單另外列，不算進實收 */
object Reports {

    fun summarize(orders: List<ReportOrder>, lines: List<ReportLine>): SalesReport {
        val valid = orders.filter { it.status != "void" }
        val voided = orders.filter { it.status == "void" }
        val validIds = valid.map { it.id }.toSet()
        val validLines = lines.filter { it.orderId in validIds }
        val revenue = valid.sumOf { it.total }
        val top = validLines.groupBy { it.itemId }.map { (itemId, group) ->
            TopItem(
                itemId = itemId,
                name = group.last().name,
                qty = group.sumOf { it.qty },
                amount = group.filter { !it.redeemed }.sumOf { it.price * it.qty },
            )
        }.sortedWith(compareByDescending<TopItem> { it.qty }.thenByDescending { it.amount }.thenBy { it.name })
        return SalesReport(
            revenue = revenue,
            orderCount = valid.size,
            averageTicket = if (valid.isEmpty()) 0 else (revenue * 2 + valid.size) / (valid.size * 2L),
            cash = valid.filter { it.payment == "cash" }.sumOf { it.total },
            mobile = valid.filter { it.payment == "mobile" }.sumOf { it.total },
            discount = valid.sumOf { it.discount },
            redeemedQty = validLines.filter { it.redeemed }.sumOf { it.qty },
            voidCount = voided.size,
            voidAmount = voided.sumOf { it.total },
            topItems = top,
        )
    }
}
