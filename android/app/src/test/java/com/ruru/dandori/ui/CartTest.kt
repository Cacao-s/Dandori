package com.ruru.dandori.ui

import com.ruru.dandori.data.CartLine
import org.junit.Assert.assertEquals
import org.junit.Test

class CartTest {

    @Test
    fun sameItemAndNoteMerge() {
        var lines = Cart.add(emptyList(), "tea")
        lines = Cart.add(lines, "tea")
        assertEquals(listOf(CartLine("tea", 2)), lines)
        lines = Cart.setNote(lines, 0, " 少冰 ")
        lines = Cart.add(lines, "tea")
        assertEquals(listOf(CartLine("tea", 2, "少冰"), CartLine("tea", 1)), lines)
        lines = Cart.setNote(lines, 1, "少冰")
        assertEquals(listOf(CartLine("tea", 3, "少冰")), lines)
    }

    @Test
    fun qtyZeroRemovesLine() {
        val lines = Cart.setQty(listOf(CartLine("tea", 2), CartLine("milk", 1)), 0, 0)
        assertEquals(listOf(CartLine("milk", 1)), lines)
    }

    @Test
    fun redeemSplitsOneUnitAndUnredeemMergesBack() {
        var lines = Cart.redeem(listOf(CartLine("tea", 3, "少冰")), 0)
        assertEquals(listOf(CartLine("tea", 2, "少冰"), CartLine("tea", 1, "少冰", redeemed = true)), lines)
        assertEquals(1, Cart.redeemedCount(lines))
        assertEquals(3, Cart.qtyOf(lines, "tea"))
        assertEquals(lines, Cart.setQty(lines, 1, 2))
        lines = Cart.redeem(lines, 0)
        assertEquals(2, Cart.redeemedCount(lines))
        lines = Cart.unredeem(lines, 1)
        assertEquals(listOf(CartLine("tea", 2, "少冰"), CartLine("tea", 1, "少冰", redeemed = true)), lines)
    }

    @Test
    fun redeemingSingleLineKeepsPosition() {
        val lines = Cart.redeem(listOf(CartLine("tea", 1), CartLine("milk", 1)), 0)
        assertEquals(listOf(CartLine("tea", 1, redeemed = true), CartLine("milk", 1)), lines)
    }

    @Test
    fun cashSuggestionsAreAboveTheTotal() {
        assertEquals(listOf(200L, 500L, 1000L), com.ruru.dandori.ui.screens.cashSuggestions(160))
        assertEquals(listOf(500L, 1000L), com.ruru.dandori.ui.screens.cashSuggestions(100))
        assertEquals(listOf(100L, 500L, 1000L), com.ruru.dandori.ui.screens.cashSuggestions(90))
        assertEquals(listOf(600L, 1000L), com.ruru.dandori.ui.screens.cashSuggestions(520))
        assertEquals(listOf(1100L), com.ruru.dandori.ui.screens.cashSuggestions(1050))
    }
}
