package com.ruru.dandori.data

import com.ruru.dandori.db.DandoriDatabase
import com.ruru.dandori.db.Shop
import com.ruru.dandori.db.Staff
import com.ruru.dandori.domain.Rules
import com.ruru.dandori.security.PinHasher
import java.time.Clock

/** 開店設定、店家設定、常用備註、備份時間（F1、F10、F11） */
class ShopRepository(private val db: DandoriDatabase, private val clock: Clock = Clock.systemDefaultZone()) {

    fun shop(): Shop? = db.shopQueries.shop().executeAsOneOrNull()

    fun quickNotes(): List<String> = db.shopQueries.quickNotes().executeAsList().map { it.text }

    /** 第一次開啟：店名＋第一位老闆（編號 001）＋預設常用備註 */
    fun setup(shopName: String, ownerName: String, pin: String, pinAgain: String, defaultNotes: List<String>): Staff {
        val name = shopName.trim()
        val owner = ownerName.trim()
        if (name.isEmpty() || owner.isEmpty()) fail(Problem.NAME_REQUIRED)
        if (!Rules.isPin(pin)) fail(Problem.PIN_FORMAT)
        if (pin != pinAgain) fail(Problem.PIN_MISMATCH)
        val now = clock.millis()
        val id = newId()
        val hash = PinHasher.hash(pin)
        db.transaction {
            db.shopQueries.insertShop(name, 10, now, now)
            db.peopleQueries.insertStaff(id, "001", owner, Role.OWNER.code, hash, now, now)
            defaultNotes.forEachIndexed { index, note -> db.shopQueries.insertQuickNote(newId(), note, index.toLong()) }
        }
        return db.peopleQueries.staffById(id).executeAsOne()
    }

    fun updateSettings(actor: Actor, shopName: String, threshold: Long, notes: List<String>) {
        requireOwner(actor)
        val name = shopName.trim()
        if (name.isEmpty()) fail(Problem.NAME_REQUIRED)
        if (threshold < 1) fail(Problem.THRESHOLD_INVALID)
        val cleaned = notes.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        db.transaction {
            db.shopQueries.updateShop(name, threshold, clock.millis())
            db.shopQueries.deleteQuickNotes()
            cleaned.forEachIndexed { index, note -> db.shopQueries.insertQuickNote(newId(), note, index.toLong()) }
        }
    }

    fun markBackedUp(actor: Actor, at: Long = clock.millis()) {
        requireOwner(actor)
        db.shopQueries.setLastBackup(at)
    }

    /** 超過 7 天沒備份；從沒備份過就從開店那天算起，剛開店不會馬上提醒 */
    fun backupDue(now: Long = clock.millis()): Boolean {
        val shop = shop() ?: return false
        val since = shop.last_backup_at ?: shop.created_at
        return now - since > 7L * 24 * 60 * 60 * 1000
    }
}
