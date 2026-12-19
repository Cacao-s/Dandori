package com.ruru.dandori.data

import com.ruru.dandori.TestShop
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StaffRepositoryTest {

    private lateinit var t: TestShop

    @Before
    fun setUp() {
        t = TestShop()
    }

    @Test
    fun setupCreatesOwnerAndNotes() {
        assertEquals("001", t.ownerStaff.code)
        assertEquals("owner", t.ownerStaff.role)
        assertTrue(t.ownerStaff.pin_hash.startsWith("\$argon2id\$v=19\$m=19456,t=2,p=1\$"))
        assertEquals(listOf("少冰", "去冰"), t.shop.quickNotes())
        assertEquals(10, t.shop.shop()!!.redeem_threshold)
    }

    @Test
    fun codesIncrementAndLoginAcceptsShortCode() {
        val clerk = t.staff.add(t.owner, "小美", Role.STAFF, "5678")
        assertEquals("002", clerk.code)
        assertEquals(clerk.id, t.staff.verify("2", "5678").id)
        t.staff.update(t.owner, clerk.id, "小美", Role.STAFF, active = false)
        assertEquals("003", t.staff.add(t.owner, "阿華", Role.STAFF, "0000").code)
        assertEquals(Problem.LOGIN_FAILED, assertThrows(AppError::class.java) { t.staff.verify("002", "5678") }.problem)
    }

    @Test
    fun fiveFailuresLockThirtySeconds() {
        repeat(4) { assertEquals(Problem.LOGIN_FAILED, assertThrows(AppError::class.java) { t.staff.verify("001", "0000") }.problem) }
        val locked = assertThrows(AppError::class.java) { t.staff.verify("001", "0000") }
        assertEquals(Problem.LOCKED, locked.problem)
        assertEquals("30", locked.arg)
        assertEquals(Problem.LOCKED, assertThrows(AppError::class.java) { t.staff.verify("001", "1234") }.problem)
        t.clock.advanceMinutes(1)
        assertEquals(t.owner.id, t.staff.verify("001", "1234").id)
    }

    @Test
    fun lastActiveOwnerStays() {
        assertEquals(Problem.LAST_OWNER, assertThrows(AppError::class.java) { t.staff.update(t.owner, t.owner.id, "阿明", Role.STAFF, true) }.problem)
        assertEquals(Problem.LAST_OWNER, assertThrows(AppError::class.java) { t.staff.update(t.owner, t.owner.id, "阿明", Role.OWNER, false) }.problem)
        t.staff.add(t.owner, "老闆娘", Role.OWNER, "2222")
        t.staff.update(t.owner, t.owner.id, "阿明", Role.STAFF, true)
        assertEquals("staff", t.staff.byId(t.owner.id)!!.role)
    }

    @Test
    fun staffCannotManageStaff() {
        val clerk = t.staff.add(t.owner, "小美", Role.STAFF, "5678")
        val actor = Actor(clerk.id, Role.STAFF)
        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.staff.add(actor, "x", Role.STAFF, "1111") }.problem)
        assertEquals(Problem.OWNER_ONLY, assertThrows(AppError::class.java) { t.staff.resetPin(actor, t.owner.id, "1111") }.problem)
        assertEquals(Problem.PIN_FORMAT, assertThrows(AppError::class.java) { t.staff.resetPin(t.owner, clerk.id, "12") }.problem)
        t.staff.resetPin(t.owner, clerk.id, "9999")
        assertEquals(clerk.id, t.staff.verify("002", "9999").id)
    }

    @Test
    fun clockToggleAndWorkRecords() {
        val clerk = t.staff.add(t.owner, "小美", Role.STAFF, "5678")
        assertTrue(t.staff.clockToggle("2", "5678").clockedIn)
        t.clock.advanceMinutes(8 * 60 + 28)
        assertFalse(t.staff.clockToggle("2", "5678").clockedIn)
        assertTrue(t.staff.clockToggle("1", "1234").clockedIn)
        val records = t.staff.clockRecords(LocalDate.parse("2026-12-15"), LocalDate.parse("2026-12-15"))
        assertEquals(2, records.size)
        val worked = records.first { it.staff_id == clerk.id }
        assertEquals(508, (worked.out_at!! - worked.in_at) / 60_000)

        val open = records.first { it.staff_id == t.owner.id }
        t.clock.advanceMinutes(5)
        assertEquals(Problem.CLOCK_OUT_INVALID, assertThrows(AppError::class.java) { t.staff.fixClockOut(t.owner, open.id, open.in_at + 10 * 60_000) }.problem)
        assertEquals(Problem.CLOCK_OUT_INVALID, assertThrows(AppError::class.java) { t.staff.fixClockOut(t.owner, open.id, open.in_at - 1) }.problem)
        t.staff.fixClockOut(t.owner, open.id, open.in_at + 60_000)
        assertNotNull(t.staff.clockRecords(LocalDate.parse("2026-12-15"), LocalDate.parse("2026-12-15")).first { it.id == open.id }.out_at)
        assertTrue(t.staff.clockRecords(LocalDate.parse("2026-12-16"), LocalDate.parse("2026-12-16")).isEmpty())
    }

    @Test
    fun shiftsValidateAndSoftDelete() {
        assertEquals(Problem.TIME_INVALID, assertThrows(AppError::class.java) { t.staff.saveShift(t.owner, null, t.owner.id, "2026-12-15", "17:00", "09:00", null) }.problem)
        t.staff.saveShift(t.owner, null, t.owner.id, "2026-12-15", "09:00", "17:00", "早班")
        val shift = t.staff.shifts(LocalDate.parse("2026-12-14"), LocalDate.parse("2026-12-20")).single()
        assertEquals("早班", shift.note)
        t.staff.deleteShift(t.owner, shift.id)
        assertTrue(t.staff.shifts(LocalDate.parse("2026-12-14"), LocalDate.parse("2026-12-20")).isEmpty())
    }
}
