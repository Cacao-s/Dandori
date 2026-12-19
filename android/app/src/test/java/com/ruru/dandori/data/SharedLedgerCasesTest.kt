package com.ruru.dandori.data

import com.ruru.dandori.TestShop
import com.ruru.dandori.sharedFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** shared/test-cases/ledger.json：在真的資料庫交易上跑（D-16） */
class SharedLedgerCasesTest {

    @Serializable
    private data class CaseFile(val threshold: Long, val items: List<ItemDef>, val cases: List<Case>)

    @Serializable
    private data class ItemDef(val key: String, val price: Long, val trackStock: Boolean, val earnsPoints: Boolean)

    @Serializable
    private data class Case(val name: String, val steps: List<Step>)

    @Serializable
    private data class Step(
        val op: String,
        val item: String? = null,
        val qty: Long? = null,
        val actual: Long? = null,
        val member: Boolean = false,
        val lines: List<Line> = emptyList(),
        val order: Int? = null,
        val error: String? = null,
        val expect: Expect,
    )

    @Serializable
    private data class Line(val item: String, val qty: Int, val redeemed: Boolean = false)

    @Serializable
    private data class Expect(val stock: Map<String, Long>, val points: Long)

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun sharedCases() {
        val file = json.decodeFromString(CaseFile.serializer(), sharedFile("test-cases/ledger.json").readText())
        file.cases.forEach { case -> run(file, case) }
    }

    private fun run(file: CaseFile, case: Case) {
        val t = TestShop()
        t.shop.updateSettings(t.owner, "小茶屋", file.threshold, emptyList())
        val categoryId = t.category("全部")
        val ids = file.items.associate { it.key to t.item(categoryId, it.key, it.price, it.trackStock, it.earnsPoints) }
        val member = t.members.save(null, "0912345678", "王小姐", null)
        val orders = mutableListOf<String>()

        case.steps.forEachIndexed { index, step ->
            val label = "${case.name} 第 ${index + 1} 步 ${step.op}"
            try {
                when (step.op) {
                    "restock" -> t.menu.restock(t.owner, ids.getValue(step.item!!), step.qty, null)
                    "count" -> t.menu.submitCount(t.owner, mapOf(ids.getValue(step.item!!) to step.actual!!))
                    "void" -> t.orders.void(t.owner, orders[step.order!! - 1])
                    "checkout" -> orders += t.orders.checkout(
                        t.owner,
                        CheckoutInput(
                            lines = step.lines.map { CartLine(ids.getValue(it.item), it.qty, null, it.redeemed) },
                            type = OrderType.TAKEOUT,
                            memberId = if (step.member) member.id else null,
                            payment = Payment.MOBILE,
                        ),
                    ).id
                    else -> fail("$label：不認得的操作")
                }
                if (step.error != null) fail("$label：應該失敗（${step.error}）")
            } catch (e: AppError) {
                assertEquals(label, step.error, e.problem.name)
            }
            step.expect.stock.forEach { (key, qty) -> assertEquals("$label 庫存 $key", qty, t.menu.stockOf(ids.getValue(key))) }
            assertEquals("$label 點數", step.expect.points, t.members.points(member.id))
        }
    }
}
