package com.ruru.dandori.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ruru.dandori.R
import com.ruru.dandori.data.AppError
import com.ruru.dandori.data.BackupProblem
import com.ruru.dandori.data.Problem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 金額：$1,234；負數顯示 −$15 */
fun money(amount: Long): String = (if (amount < 0) "−$" else "$") + "%,d".format(kotlin.math.abs(amount))

fun serialText(serial: Long): String = "#" + serial.toString().padStart(3, '0')

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val MD = DateTimeFormatter.ofPattern("MM/dd")
private val MDHM = DateTimeFormatter.ofPattern("MM/dd HH:mm")

private fun local(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())

fun hm(millis: Long): String = HM.format(local(millis))

fun md(millis: Long): String = MD.format(local(millis))

fun mdhm(millis: Long): String = MDHM.format(local(millis))

/** 一則要顯示的訊息：字串資源＋參數 */
data class UiMessage(@StringRes val res: Int, val args: List<Any> = emptyList())

@Composable
fun UiMessage.text(): String = stringResource(res, *args.toTypedArray())

@StringRes
fun problemRes(problem: Problem): Int = when (problem) {
    Problem.OWNER_ONLY -> R.string.problem_owner_only
    Problem.NAME_REQUIRED -> R.string.problem_name_required
    Problem.PIN_FORMAT -> R.string.problem_pin_format
    Problem.PIN_MISMATCH -> R.string.problem_pin_mismatch
    Problem.LOGIN_FAILED -> R.string.problem_login_failed
    Problem.LOCKED -> R.string.problem_locked
    Problem.LAST_OWNER -> R.string.problem_last_owner
    Problem.STAFF_NOT_FOUND -> R.string.problem_staff_not_found
    Problem.CATEGORY_NOT_EMPTY -> R.string.problem_category_not_empty
    Problem.CATEGORY_REQUIRED -> R.string.problem_category_required
    Problem.PRICE_INVALID -> R.string.problem_price_invalid
    Problem.PHONE_INVALID -> R.string.problem_phone_invalid
    Problem.PHONE_TAKEN -> R.string.problem_phone_taken
    Problem.MEMBER_REQUIRED -> R.string.problem_member_required
    Problem.CART_EMPTY -> R.string.problem_cart_empty
    Problem.ITEM_GONE -> R.string.problem_item_gone
    Problem.SOLD_OUT -> R.string.problem_sold_out
    Problem.OUT_OF_STOCK -> R.string.problem_out_of_stock
    Problem.POINTS_SHORT -> R.string.problem_points_short
    Problem.NOT_EARNABLE -> R.string.problem_not_earnable
    Problem.CASH_SHORT -> R.string.problem_cash_short
    Problem.ORDER_NOT_FOUND -> R.string.problem_order_not_found
    Problem.ORDER_ALREADY_VOID -> R.string.problem_order_already_void
    Problem.QTY_INVALID -> R.string.problem_qty_invalid
    Problem.PERCENT_INVALID -> R.string.problem_percent_invalid
    Problem.TARGETS_REQUIRED -> R.string.problem_targets_required
    Problem.TIME_INVALID -> R.string.problem_time_invalid
    Problem.DATE_INVALID -> R.string.problem_date_invalid
    Problem.THRESHOLD_INVALID -> R.string.problem_threshold_invalid
    Problem.CLOCK_OUT_INVALID -> R.string.problem_clock_out_invalid
    Problem.IMAGE_INVALID -> R.string.problem_image_invalid
}

fun AppError.message(): UiMessage = UiMessage(problemRes(problem), listOfNotNull(arg))

@StringRes
fun backupProblemRes(problem: BackupProblem): Int = when (problem) {
    BackupProblem.NOT_DANDORI -> R.string.backup_not_dandori
    BackupProblem.CORRUPTED -> R.string.backup_corrupted
    BackupProblem.TOO_NEW -> R.string.backup_too_new
}

@StringRes
fun orderTypeRes(code: String): Int = when (code) {
    "dine_in" -> R.string.type_dine_in
    "delivery" -> R.string.type_delivery
    else -> R.string.type_takeout
}

@StringRes
fun paymentRes(code: String): Int = if (code == "mobile") R.string.payment_mobile else R.string.payment_cash

@StringRes
fun statusRes(code: String): Int = when (code) {
    "ready" -> R.string.status_ready
    "done" -> R.string.status_done
    "void" -> R.string.status_void
    else -> R.string.status_making
}

@StringRes
fun roleRes(code: String): Int = if (code == "owner") R.string.role_owner else R.string.role_staff

@StringRes
fun reasonRes(code: String): Int = when (code) {
    "restock" -> R.string.reason_restock
    "sale" -> R.string.reason_sale
    "void" -> R.string.reason_void
    else -> R.string.reason_count
}

/** 0 是週日 */
@StringRes
fun weekdayRes(bit: Int): Int = when (bit) {
    0 -> R.string.weekday_0
    1 -> R.string.weekday_1
    2 -> R.string.weekday_2
    3 -> R.string.weekday_3
    4 -> R.string.weekday_4
    5 -> R.string.weekday_5
    else -> R.string.weekday_6
}

@Composable
fun duration(minutes: Long): String = stringResource(R.string.duration_hm, minutes / 60, minutes % 60)
