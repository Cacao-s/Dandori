package com.ruru.dandori.data

import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

enum class Role(val code: String) {
    OWNER("owner"),
    STAFF("staff");

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

/** 正在操作的人；老闆才能做的事由資料層再檢查一次（auth-design〈角色權限〉） */
data class Actor(val id: String, val role: Role)

/** 資料層拒絕的原因；畫面依代碼顯示中文（D-14） */
enum class Problem {
    OWNER_ONLY,
    NAME_REQUIRED,
    PIN_FORMAT,
    PIN_MISMATCH,
    LOGIN_FAILED,
    LOCKED,
    LAST_OWNER,
    STAFF_NOT_FOUND,
    CATEGORY_NOT_EMPTY,
    CATEGORY_REQUIRED,
    PRICE_INVALID,
    PHONE_INVALID,
    PHONE_TAKEN,
    MEMBER_REQUIRED,
    CART_EMPTY,
    ITEM_GONE,
    SOLD_OUT,
    OUT_OF_STOCK,
    POINTS_SHORT,
    NOT_EARNABLE,
    CASH_SHORT,
    ORDER_NOT_FOUND,
    ORDER_ALREADY_VOID,
    QTY_INVALID,
    PERCENT_INVALID,
    TARGETS_REQUIRED,
    TIME_INVALID,
    DATE_INVALID,
    THRESHOLD_INVALID,
    CLOCK_OUT_INVALID,
    IMAGE_INVALID,
}

/** arg：要帶進訊息的值，例如賣完的品名、要等的秒數 */
class AppError(val problem: Problem, val arg: String? = null) : Exception(problem.name + (arg?.let { ": $it" } ?: ""))

fun fail(problem: Problem, arg: String? = null): Nothing = throw AppError(problem, arg)

fun requireOwner(actor: Actor) {
    if (actor.role != Role.OWNER) fail(Problem.OWNER_ONLY)
}

fun newId(): String = UUID.randomUUID().toString()

fun Boolean.toDb(): Long = if (this) 1L else 0L

fun Long.fromDb(): Boolean = this != 0L

fun Clock.today(): LocalDate = LocalDate.now(this)

fun Clock.localNow(): LocalDateTime = LocalDateTime.now(this)

fun String?.blankToNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
