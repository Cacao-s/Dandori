package com.ruru.dandori.data

import com.ruru.dandori.db.Clock_record
import com.ruru.dandori.db.DandoriDatabase
import com.ruru.dandori.db.Shift
import com.ruru.dandori.db.Staff
import com.ruru.dandori.domain.Rules
import com.ruru.dandori.security.LoginLimiter
import com.ruru.dandori.security.PinHasher
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

data class ClockResult(val staff: Staff, val clockedIn: Boolean, val at: Long)

/** 員工、登入、打卡、班表（F1、F8） */
class StaffRepository(
    private val db: DandoriDatabase,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val limiter: LoginLimiter = LoginLimiter(),
) {
    private val q get() = db.peopleQueries

    fun all(): List<Staff> = q.allStaff().executeAsList()

    fun byId(id: String): Staff? = q.staffById(id).executeAsOneOrNull()

    fun add(actor: Actor, name: String, role: Role, pin: String): Staff {
        requireOwner(actor)
        val trimmed = name.trim()
        if (trimmed.isEmpty()) fail(Problem.NAME_REQUIRED)
        if (!Rules.isPin(pin)) fail(Problem.PIN_FORMAT)
        val hash = PinHasher.hash(pin)
        val id = newId()
        val now = clock.millis()
        db.transaction {
            val code = Rules.nextCode(q.maxStaffCode().executeAsOne())
            q.insertStaff(id, code, trimmed, role.code, hash, now, now)
        }
        return q.staffById(id).executeAsOne()
    }

    fun update(actor: Actor, id: String, name: String, role: Role, active: Boolean) {
        requireOwner(actor)
        val trimmed = name.trim()
        if (trimmed.isEmpty()) fail(Problem.NAME_REQUIRED)
        db.transaction {
            val current = q.staffById(id).executeAsOneOrNull() ?: fail(Problem.STAFF_NOT_FOUND)
            val wasActiveOwner = current.role == Role.OWNER.code && current.active.fromDb()
            val staysActiveOwner = role == Role.OWNER && active
            if (wasActiveOwner && !staysActiveOwner && q.activeOwnerCount().executeAsOne() <= 1) fail(Problem.LAST_OWNER)
            q.updateStaff(trimmed, role.code, active.toDb(), clock.millis(), id)
        }
    }

    fun resetPin(actor: Actor, id: String, pin: String) {
        requireOwner(actor)
        if (!Rules.isPin(pin)) fail(Problem.PIN_FORMAT)
        if (q.staffById(id).executeAsOneOrNull() == null) fail(Problem.STAFF_NOT_FOUND)
        q.updatePin(PinHasher.hash(pin), clock.millis(), id)
    }

    /** 驗證編號＋PIN；連錯 5 次鎖 30 秒（auth-design〈登入〉） */
    fun verify(codeInput: String, pin: String): Staff {
        val code = Rules.normalizeCode(codeInput)
        val now = clock.millis()
        val wait = limiter.remainingSeconds(code, now)
        if (wait > 0) fail(Problem.LOCKED, wait.toString())
        val staff = q.staffByCode(code).executeAsOneOrNull()
        if (staff == null || !staff.active.fromDb() || !PinHasher.verify(pin, staff.pin_hash)) {
            limiter.onFailure(code, now)
            val locked = limiter.remainingSeconds(code, now)
            if (locked > 0) fail(Problem.LOCKED, locked.toString())
            fail(Problem.LOGIN_FAILED)
        }
        limiter.onSuccess(code)
        return staff
    }

    /** 打卡：沒有上班中的紀錄就是上班，有就是下班；不登入 */
    fun clockToggle(codeInput: String, pin: String): ClockResult {
        val staff = verify(codeInput, pin)
        val now = clock.millis()
        val open = q.openClock(staff.id).executeAsOneOrNull()
        return if (open == null) {
            q.insertClock(newId(), staff.id, now)
            ClockResult(staff, clockedIn = true, at = now)
        } else {
            q.closeClock(now, open.id)
            ClockResult(staff, clockedIn = false, at = now)
        }
    }

    fun fixClockOut(actor: Actor, recordId: String, outAt: Long) {
        requireOwner(actor)
        val record = q.clockById(recordId).executeAsOneOrNull() ?: fail(Problem.CLOCK_OUT_INVALID)
        if (record.out_at != null || outAt < record.in_at || outAt > clock.millis()) fail(Problem.CLOCK_OUT_INVALID)
        q.closeClock(outAt, recordId)
    }

    /** 上班時間落在 from～to（含）這幾天的打卡 */
    fun clockRecords(from: LocalDate, to: LocalDate, zone: ZoneId = clock.zone): List<Clock_record> =
        q.clockRecordsBetween(
            from.atStartOfDay(zone).toInstant().toEpochMilli(),
            to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        ).executeAsList()

    fun shifts(from: LocalDate, to: LocalDate): List<Shift> = q.shiftsBetween(from.toString(), to.toString()).executeAsList()

    fun saveShift(actor: Actor, id: String?, staffId: String, date: String, start: String, end: String, note: String?) {
        requireOwner(actor)
        if (!Rules.isDate(date)) fail(Problem.DATE_INVALID)
        if (!Rules.isTime(start) || !Rules.isTime(end) || start >= end) fail(Problem.TIME_INVALID)
        if (q.staffById(staffId).executeAsOneOrNull() == null) fail(Problem.STAFF_NOT_FOUND)
        val now = clock.millis()
        if (id == null) {
            q.insertShift(newId(), staffId, date, start, end, note.blankToNull(), now, now)
        } else {
            q.updateShift(staffId, date, start, end, note.blankToNull(), now, id)
        }
    }

    fun deleteShift(actor: Actor, id: String) {
        requireOwner(actor)
        val now = clock.millis()
        q.deleteShift(now, now, id)
    }
}
