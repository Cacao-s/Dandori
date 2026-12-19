package com.ruru.dandori.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.ruru.dandori.data.CartLine
import com.ruru.dandori.data.CheckoutInput
import com.ruru.dandori.data.ImageShrinker
import com.ruru.dandori.data.ImageUpdate
import com.ruru.dandori.data.OrderType
import com.ruru.dandori.data.Payment
import com.ruru.dandori.data.Role
import com.ruru.dandori.domain.PromotionKind
import com.ruru.dandori.domain.PromotionRule
import com.ruru.dandori.domain.PromotionScope
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 截圖測試（D-16）：每個畫面在平板橫向的樣子，資料與時間固定。
 * 平常跑 testDebugUnitTest 只會算繪、不存圖（確認每個畫面都畫得出來）；
 * 記錄基準：gradlew recordRoborazziDebug；比對：gradlew verifyRoborazziDebug（照 Cacao，比對在本機做）。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rTW-w1280dp-h800dp-land-mdpi")
class ScreenSnapshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val zone = ZoneId.systemDefault()
    private val clock = Clock.fixed(LocalDateTime.parse("2026-12-15T15:30").atZone(zone).toInstant(), zone)

    private fun newVm() = AppViewModel(RuntimeEnvironment.getApplication(), clock)

    /** 開好店、有菜單、活動、會員、訂單、班與打卡的老闆畫面 */
    private fun seeded(): AppViewModel {
        val vm = newVm()
        vm.setup("小茶屋", "阿明", "1234", "1234", listOf("少冰", "去冰", "半糖", "無糖"))
        val owner = vm.actor
        val drinks = vm.menu.run { saveCategory(null, "飲料", 0); categories().first().id }
        val desserts = vm.menu.run { saveCategory(null, "甜點", 1); categories().first { it.name == "甜點" }.id }
        vm.menu.saveItem(null, drinks, "紅茶", 30, true, false, 0)
        vm.menu.saveItem(null, drinks, "綠茶", 30, true, false, 1)
        vm.menu.saveItem(null, drinks, "奶茶", 45, true, false, 2)
        vm.menu.saveItem(null, desserts, "布丁", 45, true, true, 0)
        vm.menu.saveItem(null, desserts, "蛋糕", 60, false, true, 1)
        val items = vm.menu.items().associateBy { it.name }
        vm.menu.setSoldOut(items.getValue("奶茶").id, true)
        vm.menu.restock(owner, items.getValue("布丁").id, 12, "早上烤了 12 個")
        vm.promotions.save(owner, PromotionRule("", "第二杯半價", PromotionKind.SECOND, PromotionScope.CATEGORY, setOf(drinks), 50))
        vm.promotions.save(owner, PromotionRule("", "下午茶八折", PromotionKind.TIMED, PromotionScope.ALL, emptySet(), 80, 62, "14:00", "17:00", active = false))
        val wang = vm.members.save(null, "0912345678", "王小姐", "少冰")
        vm.members.save(null, "0922333444", "陳先生", null)
        val clerk = vm.staff.add(owner, "小美", Role.STAFF, "5678")
        val tea = items.getValue("紅茶").id
        val pudding = items.getValue("布丁").id
        fun order(vararg lines: CartLine, member: String? = null, type: OrderType = OrderType.TAKEOUT) =
            vm.orders.checkout(owner, CheckoutInput(lines.toList(), type, tableNo = "5", memberId = member, payment = Payment.CASH, cashReceived = 500))
        val first = order(CartLine(tea, 2, "少冰"), CartLine(pudding, 1), member = wang.id)
        vm.orders.advance(first.id)
        order(CartLine(items.getValue("綠茶").id, 1), type = OrderType.DINE_IN)
        val voided = order(CartLine(pudding, 2))
        vm.orders.void(owner, voided.id)
        vm.staff.saveShift(owner, null, owner.id, "2026-12-15", "09:00", "17:00", null)
        vm.staff.saveShift(owner, null, clerk.id, "2026-12-16", "12:00", "20:00", "晚班")
        vm.staff.clockToggle("2", "5678")
        vm.refresh()
        return vm
    }

    private fun capture(vm: AppViewModel, name: String) {
        compose.setContent { DandoriApp(vm) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/snapshots/$name.png")
    }

    @Test
    fun setup() = capture(newVm(), "01_setup")

    @Test
    fun login() = capture(seeded().also { it.switchUser() }, "02_login")

    @Test
    fun pos() {
        val vm = seeded()
        val items = vm.menu.items().associateBy { it.name }
        vm.cartLines = listOf(CartLine(items.getValue("紅茶").id, 2, "少冰"), CartLine(items.getValue("布丁").id, 1))
        vm.memberId = vm.members.find("0912345678")!!.id
        capture(vm, "03_pos")
    }

    @Test
    fun board() = capture(seeded().also { it.tab = Tab.BOARD }, "04_board")

    @Test
    fun menu() = capture(seeded().also { it.tab = Tab.MENU }, "05_menu")

    @Test
    fun members() = capture(seeded().also { it.tab = Tab.MEMBERS }, "06_members")

    @Test
    fun stock() = capture(seeded().also { it.tab = Tab.STOCK }, "07_stock")

    @Test
    fun schedule() = capture(seeded().also { it.tab = Tab.SCHEDULE }, "08_schedule")

    @Test
    fun promotions() = capture(seeded().also { it.tab = Tab.MANAGE; it.manageTab = ManageTab.PROMOTIONS }, "09_promotions")

    @Test
    fun staff() = capture(seeded().also { it.tab = Tab.MANAGE; it.manageTab = ManageTab.STAFF }, "10_staff")

    @Test
    fun reports() = capture(seeded().also { it.tab = Tab.MANAGE; it.manageTab = ManageTab.REPORTS }, "11_reports")

    @Test
    fun settings() = capture(seeded().also { it.tab = Tab.MANAGE; it.manageTab = ManageTab.SETTINGS }, "12_settings")

    /** 有品項圖片時，每格上面都有圖片區；沒圖片的顯示品名第一個字 */
    @Test
    fun posWithImages() {
        val vm = seeded()
        val items = vm.menu.items().associateBy { it.name }
        listOf("紅茶" to Color.rgb(176, 92, 40), "布丁" to Color.rgb(236, 196, 92)).forEach { (name, color) ->
            val item = items.getValue(name)
            vm.menu.saveItem(item.id, item.category_id, item.name, item.price, true, item.track_stock == 1L, item.sort_order, ImageUpdate.Set(sampleImage(color)))
        }
        vm.refresh()
        // 先把圖解碼進快取，截圖時才不用等背景執行緒
        vm.menu.imageStamps().forEach { (id, stamp) -> vm.loadImage(id, stamp) }
        capture(vm, "13_pos_images")
    }

    @Test
    fun posDark() {
        val vm = seeded()
        vm.changeTheme(ThemeMode.DARK)
        val items = vm.menu.items().associateBy { it.name }
        vm.cartLines = listOf(CartLine(items.getValue("紅茶").id, 2, "少冰"), CartLine(items.getValue("布丁").id, 1))
        capture(vm, "14_pos_dark")
    }

    @Test
    @Config(qualifiers = "en-w1280dp-h800dp-land-mdpi")
    fun settingsEnglish() = capture(seeded().also { it.tab = Tab.MANAGE; it.manageTab = ManageTab.SETTINGS }, "15_settings_en")

    @Test
    fun loginPin() {
        val vm = seeded().also { it.switchUser() }
        compose.setContent { DandoriApp(vm) }
        compose.onNodeWithTag("key_2").performClick()
        compose.onNodeWithTag("login_next").performClick()
        compose.onNodeWithTag("key_5").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/snapshots/16_login_pin.png")
    }

    /** 對話框裡的分段選項要完整顯示（實測時曾被截成「第二」「指定」「指定」） */
    @Test
    fun promotionDialog() {
        val vm = seeded().also { it.tab = Tab.MANAGE; it.manageTab = ManageTab.PROMOTIONS }
        compose.setContent { DandoriApp(vm) }
        compose.onNodeWithTag("promo_add").performClick()
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/17_promotion_dialog.png")
    }

    private fun sampleImage(color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(color)
        canvas.drawCircle(200f, 150f, 110f, Paint().apply { this.color = Color.WHITE; isAntiAlias = true })
        return ImageShrinker.encode(bitmap)
    }
}
