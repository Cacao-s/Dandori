package com.ruru.dandori

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ruru.dandori.data.Actor
import com.ruru.dandori.data.MemberRepository
import com.ruru.dandori.data.MenuRepository
import com.ruru.dandori.data.OrderRepository
import com.ruru.dandori.data.PromotionRepository
import com.ruru.dandori.data.Role
import com.ruru.dandori.data.ShopRepository
import com.ruru.dandori.data.StaffRepository
import com.ruru.dandori.db.DandoriDatabase
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** 可以撥動的時鐘：測試裡控制「現在」 */
class TestClock(var current: Instant, private val zone: ZoneId = ZoneId.of("Asia/Taipei")) : Clock() {
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): Clock = TestClock(current, zone)
    override fun instant(): Instant = current

    fun set(local: String) {
        current = LocalDateTime.parse(local).atZone(zone).toInstant()
    }

    fun advanceMinutes(minutes: Long) {
        current = current.plusSeconds(minutes * 60)
    }
}

fun sharedFile(path: String): File = File(System.getProperty("dandori.sharedDir") ?: "../../shared", path)

/** 記憶體資料庫＋全部 repository，已完成開店設定（老闆 001，PIN 1234） */
class TestShop(start: String = "2026-12-15T10:00") {
    val clock = TestClock(Instant.EPOCH).also { it.set(start) }
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also {
        it.execute(null, "PRAGMA foreign_keys = ON", 0)
        DandoriDatabase.Schema.create(it)
    }
    val db = DandoriDatabase(driver)
    val shop = ShopRepository(db, clock)
    val staff = StaffRepository(db, clock)
    val menu = MenuRepository(db, clock)
    val members = MemberRepository(db, clock)
    val promotions = PromotionRepository(db, clock)
    val orders = OrderRepository(db, promotions, clock)

    val ownerStaff = shop.setup("小茶屋", "阿明", "1234", "1234", listOf("少冰", "去冰"))
    val owner = Actor(ownerStaff.id, Role.OWNER)

    fun category(name: String): String {
        menu.saveCategory(null, name, menu.categories().size.toLong())
        return menu.categories().first { it.name == name }.id
    }

    fun item(categoryId: String, name: String, price: Long, trackStock: Boolean = false, earnsPoints: Boolean = true): String {
        menu.saveItem(null, categoryId, name, price, earnsPoints, trackStock, 0)
        return menu.items().first { it.name == name }.id
    }
}
