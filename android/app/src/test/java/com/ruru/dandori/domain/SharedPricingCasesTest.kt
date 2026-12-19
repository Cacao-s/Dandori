package com.ruru.dandori.domain

import com.ruru.dandori.sharedFile
import java.time.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** shared/test-cases/pricing.json：iOS 之後跑同一批（D-16） */
class SharedPricingCasesTest {

    @Serializable
    private data class CaseFile(val cases: List<Case>)

    @Serializable
    private data class Case(
        val name: String,
        val now: String,
        val lines: List<Line>,
        val promotions: List<Promo>,
        val expected: Expected,
    )

    @Serializable
    private data class Line(val item: String, val category: String, val price: Long, val qty: Int, val redeemed: Boolean = false)

    @Serializable
    private data class Promo(
        val id: String,
        val name: String,
        val kind: String,
        val scope: String,
        val targets: List<String>,
        val payPercent: Int,
        val daysMask: Int = 0,
        val startTime: String? = null,
        val endTime: String? = null,
        val startDate: String? = null,
        val endDate: String? = null,
        val active: Boolean = true,
    )

    @Serializable
    private data class Expected(val subtotal: Long, val discount: Long, val total: Long, val promotion: String?)

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun sharedCases() {
        val file = json.decodeFromString(CaseFile.serializer(), sharedFile("test-cases/pricing.json").readText())
        file.cases.forEach { case ->
            val result = Pricing.price(
                case.lines.map { PriceLine(it.item, it.category, it.price, it.qty, it.redeemed) },
                case.promotions.map {
                    PromotionRule(
                        it.id, it.name, PromotionKind.of(it.kind), PromotionScope.of(it.scope), it.targets.toSet(), it.payPercent,
                        it.daysMask, it.startTime, it.endTime, it.startDate, it.endDate, it.active,
                    )
                },
                LocalDateTime.parse(case.now),
            )
            assertEquals(case.name, case.expected.subtotal, result.subtotal)
            assertEquals(case.name, case.expected.discount, result.discount)
            assertEquals(case.name, case.expected.total, result.total)
            assertEquals(case.name, case.expected.promotion, result.promotion?.id)
        }
    }
}
