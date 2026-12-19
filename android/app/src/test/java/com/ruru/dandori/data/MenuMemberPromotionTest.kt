package com.ruru.dandori.data

import com.ruru.dandori.TestShop
import com.ruru.dandori.domain.PromotionKind
import com.ruru.dandori.domain.PromotionRule
import com.ruru.dandori.domain.PromotionScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MenuMemberPromotionTest {

    private lateinit var t: TestShop
    private lateinit var clerk: Actor

    @Before
    fun setUp() {
        t = TestShop()
        clerk = Actor(t.staff.add(t.owner, "小美", Role.STAFF, "5678").id, Role.STAFF)
    }

    @Test
    fun categoryWithItemsCannotBeDeleted() {
        val drinks = t.category("飲料")
        val tea = t.item(drinks, "紅茶", 30)
        assertEquals(Problem.CATEGORY_NOT_EMPTY, assertThrows(AppError::class.java) { t.menu.deleteCategory(drinks) }.problem)
        t.menu.deleteItem(tea)
        t.menu.deleteCategory(drinks)
        assertTrue(t.menu.categories().isEmpty())
        assertEquals(Problem.CATEGORY_REQUIRED, assertThrows(AppError::class.java) { t.menu.saveItem(null, drinks, "綠茶", 30, true, false, 0) }.problem)
        assertEquals(Problem.PRICE_INVALID, assertThrows(AppError::class.java) { t.menu.saveItem(null, t.category("甜點"), "布丁", -1, true, false, 0) }.problem)
    }

    @Test
    fun itemImagesAreReplacedRemovedAndDroppedWithTheItem() {
        val drinks = t.category("飲料")
        val tea = t.item(drinks, "紅茶", 30)
        val item = t.menu.items().first { it.id == tea }
        fun save(image: ImageUpdate) = t.menu.saveItem(tea, drinks, item.name, item.price, true, false, 0, image)

        save(ImageUpdate.Set(byteArrayOf(1, 2, 3)))
        assertEquals(listOf<Byte>(1, 2, 3), t.menu.image(tea)!!.toList())
        val first = t.menu.imageStamps().getValue(tea)
        t.clock.advanceMinutes(1)
        save(ImageUpdate.Keep)
        assertEquals(first, t.menu.imageStamps().getValue(tea))
        save(ImageUpdate.Set(byteArrayOf(4)))
        assertTrue(t.menu.imageStamps().getValue(tea) > first)
        save(ImageUpdate.Remove)
        assertNull(t.menu.image(tea))

        assertEquals(Problem.IMAGE_INVALID, assertThrows(AppError::class.java) { save(ImageUpdate.Set(ByteArray(MenuRepository.MAX_IMAGE_BYTES + 1))) }.problem)
        assertEquals(Problem.IMAGE_INVALID, assertThrows(AppError::class.java) { save(ImageUpdate.Set(ByteArray(0))) }.problem)

        // 新增品項時一起存圖；下架時圖一起刪掉
        val pudding = t.menu.saveItem(null, drinks, "布丁", 45, true, false, 1, ImageUpdate.Set(byteArrayOf(9)))
        assertEquals(setOf(pudding), t.menu.imageStamps().keys)
        t.menu.deleteItem(pudding)
        assertTrue(t.menu.imageStamps().isEmpty())
    }

    @Test
    fun stockAdjustmentsAreOwnerOnly() {
        val pudding = t.item(t.category("甜點"), "布丁", 45, trackStock = true)
        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.menu.restock(clerk, pudding, 5, null) }.problem)
        assertEquals(Problem.QTY_INVALID, assertThrows(AppError::class.java) { t.menu.restock(t.owner, pudding, 0, null) }.problem)
        t.menu.restock(t.owner, pudding, 12, "早上烤了 12 個")
        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.menu.submitCount(clerk, mapOf(pudding to 10)) }.problem)
        assertEquals(1, t.menu.submitCount(t.owner, mapOf(pudding to 10)))
        assertEquals(0, t.menu.submitCount(t.owner, mapOf(pudding to 10)))
        val moves = t.menu.moves(pudding)
        assertEquals(listOf("count", "restock"), moves.map { it.reason })
        assertEquals("阿明", moves[0].staff_name)
        assertEquals(10L, t.menu.stockLevels()[pudding])
    }

    @Test
    fun phoneIsUniqueUntilMemberIsDeleted() {
        val wang = t.members.save(null, "0912-345-678", "王小姐", "少冰")
        assertEquals("0912345678", wang.phone)
        assertEquals(wang.id, t.members.find("0912345678")!!.id)
        assertEquals(Problem.PHONE_TAKEN, assertThrows(AppError::class.java) { t.members.save(null, "0912345678", null, null) }.problem)
        assertEquals(Problem.PHONE_INVALID, assertThrows(AppError::class.java) { t.members.save(null, "123", null, null) }.problem)
        t.members.delete(wang.id)
        assertNull(t.members.find("0912345678"))
        val chen = t.members.save(null, "0912345678", "陳先生", null)
        assertEquals("陳先生", t.members.search("0912").single().name)
        assertEquals(chen.id, t.members.find("0912345678")!!.id)
    }

    @Test
    fun memberHistoryAndTopItems() {
        val drinks = t.category("飲料")
        val tea = t.item(drinks, "紅茶", 30)
        val milk = t.item(drinks, "奶茶", 40)
        val wang = t.members.save(null, "0912345678", "王小姐", null)
        fun buy(vararg lines: CartLine) = t.orders.checkout(clerk, CheckoutInput(lines.toList(), OrderType.TAKEOUT, memberId = wang.id, payment = Payment.MOBILE))
        buy(CartLine(tea, 2), CartLine(milk, 1))
        buy(CartLine(milk, 3))
        val voided = buy(CartLine(tea, 9))
        t.orders.void(t.owner, voided.id)
        assertEquals(3, t.members.orders(wang.id).size)
        assertEquals(listOf("奶茶" to 4L, "紅茶" to 2L), t.members.topItems(wang.id).map { it.name to it.qty })
        assertEquals(6, t.members.points(wang.id))
        assertEquals(6, t.members.search("王").single().points)
    }

    @Test
    fun promotionsValidateAndAreOwnerOnly() {
        val drinks = t.category("飲料")
        val rule = PromotionRule("", "第二杯半價", PromotionKind.SECOND, PromotionScope.CATEGORY, setOf(drinks), 50)
        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.promotions.save(clerk, rule) }.problem)
        assertEquals(Problem.TARGETS_REQUIRED, assertThrows(AppError::class.java) { t.promotions.save(t.owner, rule.copy(targetIds = emptySet())) }.problem)
        assertEquals(Problem.PERCENT_INVALID, assertThrows(AppError::class.java) { t.promotions.save(t.owner, rule.copy(payPercent = 101)) }.problem)
        assertEquals(Problem.TIME_INVALID, assertThrows(AppError::class.java) { t.promotions.save(t.owner, rule.copy(startTime = "14:00")) }.problem)
        assertEquals(Problem.DATE_INVALID, assertThrows(AppError::class.java) { t.promotions.save(t.owner, rule.copy(startDate = "2026-12-20", endDate = "2026-12-01")) }.problem)

        val id = t.promotions.save(t.owner, rule.copy(daysMask = 62, startTime = "14:00", endTime = "17:00"))
        val saved = t.promotions.rules().single()
        assertEquals(setOf(drinks), saved.targetIds)
        assertEquals(62, saved.daysMask)

        t.promotions.save(t.owner, saved.copy(scope = PromotionScope.ALL, active = false))
        val updated = t.promotions.rules().single()
        assertTrue(updated.targetIds.isEmpty())
        assertEquals(false, updated.active)
        t.promotions.delete(t.owner, id)
        assertTrue(t.promotions.rules().isEmpty())
    }

    @Test
    fun settingsAreOwnerOnlyAndBackupReminder() {
        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.shop.updateSettings(clerk, "x", 10, emptyList()) }.problem)
        assertEquals(Problem.THRESHOLD_INVALID, assertThrows(AppError::class.java) { t.shop.updateSettings(t.owner, "小茶屋", 0, emptyList()) }.problem)
        t.shop.updateSettings(t.owner, "大茶屋", 8, listOf(" 半糖 ", "", "半糖", "無糖"))
        assertEquals("大茶屋", t.shop.shop()!!.shop_name)
        assertEquals(listOf("半糖", "無糖"), t.shop.quickNotes())

        // 剛開店不提醒；開店滿 7 天還沒備份才提醒
        assertEquals(false, t.shop.backupDue())
        t.clock.advanceMinutes(7 * 24 * 60 + 1)
        assertTrue(t.shop.backupDue())
        t.shop.markBackedUp(t.owner)
        assertEquals(false, t.shop.backupDue())
        t.clock.advanceMinutes(7 * 24 * 60 + 1)
        assertTrue(t.shop.backupDue())
    }
}
