package com.ruru.dandori.data

import com.ruru.dandori.db.DandoriDatabase
import com.ruru.dandori.db.Member
import com.ruru.dandori.db.Orders
import com.ruru.dandori.db.SearchMembers
import com.ruru.dandori.domain.Rules
import java.time.Clock

data class TopEntry(val name: String, val qty: Long)

/** 會員（F6，全員） */
class MemberRepository(private val db: DandoriDatabase, private val clock: Clock = Clock.systemDefaultZone()) {
    private val q get() = db.memberQueries

    fun find(phoneInput: String): Member? {
        val phone = Rules.normalizePhone(phoneInput)
        if (!Rules.isPhone(phone)) fail(Problem.PHONE_INVALID)
        return q.memberByPhone(phone).executeAsOneOrNull()
    }

    fun byId(id: String): Member? = q.memberById(id).executeAsOneOrNull()

    fun search(query: String): List<SearchMembers> = q.searchMembers(query.trim()).executeAsList()

    fun save(id: String?, phoneInput: String, name: String?, note: String?): Member {
        val phone = Rules.normalizePhone(phoneInput)
        if (!Rules.isPhone(phone)) fail(Problem.PHONE_INVALID)
        val now = clock.millis()
        val memberId = id ?: newId()
        db.transaction {
            val holder = q.memberByPhone(phone).executeAsOneOrNull()
            if (holder != null && holder.id != memberId) fail(Problem.PHONE_TAKEN)
            if (id == null) {
                q.insertMember(memberId, phone, name.blankToNull(), note.blankToNull(), now, now)
            } else {
                q.updateMember(phone, name.blankToNull(), note.blankToNull(), now, id)
            }
        }
        return q.memberById(memberId).executeAsOne()
    }

    /** 刪除是停用：點餐帶不出來，電話可以給新會員用 */
    fun delete(id: String) {
        val now = clock.millis()
        q.deleteMember(now, now, id)
    }

    fun points(memberId: String): Long = q.pointsOf(memberId).executeAsOne()

    fun orders(memberId: String): List<Orders> = q.ordersForMember(memberId).executeAsList()

    fun topItems(memberId: String): List<TopEntry> =
        q.topItemsForMember(memberId).executeAsList().map { TopEntry(it.name ?: "", it.qty ?: 0) }
}
