package com.ruru.dandori.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException
import java.time.temporal.TemporalAdjusters

/** 和畫面、資料庫無關的小規則 */
object Rules {
    private val PIN = Regex("^\\d{4}$")
    private val TIME = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    fun isPin(pin: String): Boolean = PIN.matches(pin)

    /** 員工編號：只打數字也行，`2` 補成 `002` */
    fun normalizeCode(input: String): String {
        val digits = input.filter { it.isDigit() }
        return if (digits.isEmpty()) "" else digits.padStart(3, '0')
    }

    fun nextCode(maxCode: String): String = ((maxCode.toIntOrNull() ?: 0) + 1).toString().padStart(3, '0')

    /** 會員電話：只留數字，8～15 碼才算有效 */
    fun normalizePhone(input: String): String = input.filter { it.isDigit() }

    fun isPhone(phone: String): Boolean = phone.length in 8..15 && phone.all { it.isDigit() }

    fun isTime(text: String): Boolean = TIME.matches(text)

    fun isDate(text: String): Boolean = try {
        LocalDate.parse(text)
        true
    } catch (e: DateTimeParseException) {
        false
    }

    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekDates(date: LocalDate): List<LocalDate> = weekStart(date).let { start -> (0L..6L).map { start.plusDays(it) } }

    fun monthStart(date: LocalDate): LocalDate = date.withDayOfMonth(1)

    /** 打卡工時：分鐘，無條件捨去 */
    fun workMinutes(inAt: Long, outAt: Long): Long = (outAt - inAt) / 60_000

    fun parseTime(text: String): LocalTime = LocalTime.parse(text)
}
