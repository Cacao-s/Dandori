package com.ruru.dandori.ui

import com.ruru.dandori.data.CartLine

/** 購物車規則（features.md F2）：同品項、同備註合併；兌換的那件單獨一行、數量固定 1 */
object Cart {

    fun add(lines: List<CartLine>, itemId: String): List<CartLine> = merge(lines + CartLine(itemId, 1))

    fun setQty(lines: List<CartLine>, index: Int, qty: Int): List<CartLine> {
        val line = lines.getOrNull(index) ?: return lines
        if (line.redeemed && qty > 0) return lines
        return if (qty <= 0) lines.filterIndexed { i, _ -> i != index } else lines.mapIndexed { i, l -> if (i == index) l.copy(qty = qty) else l }
    }

    fun setNote(lines: List<CartLine>, index: Int, note: String?): List<CartLine> =
        merge(lines.mapIndexed { i, l -> if (i == index) l.copy(note = note?.trim()?.takeIf { it.isNotEmpty() }) else l })

    /** 把這行的一件改成兌換 */
    fun redeem(lines: List<CartLine>, index: Int): List<CartLine> {
        val line = lines.getOrNull(index) ?: return lines
        if (line.redeemed) return lines
        if (line.qty == 1) return lines.mapIndexed { i, l -> if (i == index) l.copy(redeemed = true) else l }
        val result = lines.toMutableList()
        result[index] = line.copy(qty = line.qty - 1)
        result.add(index + 1, line.copy(qty = 1, redeemed = true))
        return result
    }

    fun unredeem(lines: List<CartLine>, index: Int): List<CartLine> =
        merge(lines.mapIndexed { i, l -> if (i == index) l.copy(redeemed = false) else l })

    fun qtyOf(lines: List<CartLine>, itemId: String): Int = lines.filter { it.itemId == itemId }.sumOf { it.qty }

    fun redeemedCount(lines: List<CartLine>): Int = lines.count { it.redeemed }

    private fun merge(lines: List<CartLine>): List<CartLine> {
        val result = mutableListOf<CartLine>()
        lines.forEach { line ->
            val same = result.indexOfFirst { !it.redeemed && !line.redeemed && it.itemId == line.itemId && it.note == line.note }
            if (same >= 0) result[same] = result[same].copy(qty = result[same].qty + line.qty) else result += line
        }
        return result
    }
}
