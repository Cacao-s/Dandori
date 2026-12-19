package com.ruru.dandori.domain

import java.time.LocalDateTime

enum class PromotionKind(val code: String) {
    SECOND("second"),
    TIMED("timed");

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

enum class PromotionScope(val code: String) {
    ALL("all"),
    CATEGORY("category"),
    ITEM("item");

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

/** 折扣活動（features.md F5）；daysMask 第 0 位是週日，0 表示每天 */
data class PromotionRule(
    val id: String,
    val name: String,
    val kind: PromotionKind,
    val scope: PromotionScope,
    val targetIds: Set<String>,
    val payPercent: Int,
    val daysMask: Int = 0,
    val startTime: String? = null,
    val endTime: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val active: Boolean = true,
)

data class PriceLine(
    val itemId: String,
    val categoryId: String,
    val price: Long,
    val qty: Int,
    val redeemed: Boolean = false,
)

data class PricedOrder(
    val subtotal: Long,
    val discount: Long,
    val total: Long,
    val promotion: PromotionRule?,
)

object Pricing {

    fun dayBit(now: LocalDateTime): Int = now.dayOfWeek.value % 7

    fun isActive(rule: PromotionRule, now: LocalDateTime): Boolean {
        if (!rule.active) return false
        val date = now.toLocalDate().toString()
        if (rule.startDate != null && date < rule.startDate) return false
        if (rule.endDate != null && date > rule.endDate) return false
        if (rule.daysMask != 0 && rule.daysMask and (1 shl dayBit(now)) == 0) return false
        if (rule.startTime != null && rule.endTime != null) {
            val time = "%02d:%02d".format(now.hour, now.minute)
            if (time < rule.startTime || time >= rule.endTime) return false
        }
        return true
    }

    /** 每件的折扣：單價 − 四捨五入(單價 × X ÷ 100) */
    fun unitDiscount(price: Long, payPercent: Int): Long = price - (price * payPercent + 50) / 100

    private fun applies(rule: PromotionRule, line: PriceLine): Boolean = !line.redeemed && when (rule.scope) {
        PromotionScope.ALL -> true
        PromotionScope.CATEGORY -> line.categoryId in rule.targetIds
        PromotionScope.ITEM -> line.itemId in rule.targetIds
    }

    fun discount(rule: PromotionRule, lines: List<PriceLine>): Long {
        val units = lines.filter { applies(rule, it) }.flatMap { line -> List(line.qty) { line.price } }
        return when (rule.kind) {
            PromotionKind.TIMED -> units.sumOf { unitDiscount(it, rule.payPercent) }
            PromotionKind.SECOND -> units.sortedDescending().chunked(2)
                .filter { it.size == 2 }
                .sumOf { unitDiscount(it[1], rule.payPercent) }
        }
    }

    /** 一筆訂單只套用一個活動，取折扣最多的；同額時取排在前面的 */
    fun price(lines: List<PriceLine>, rules: List<PromotionRule>, now: LocalDateTime): PricedOrder {
        val subtotal = lines.filter { !it.redeemed }.sumOf { it.price * it.qty }
        val best = rules.filter { isActive(it, now) }
            .map { it to discount(it, lines) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
        val discount = best?.second ?: 0
        return PricedOrder(subtotal, discount, subtotal - discount, best?.first)
    }
}
