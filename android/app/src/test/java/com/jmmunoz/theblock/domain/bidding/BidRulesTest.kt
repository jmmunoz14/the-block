package com.jmmunoz.theblock.domain.bidding

import org.junit.Assert.assertEquals
import org.junit.Test

class BidRulesTest {

    @Test
    fun `quick amounts are the minimum plus 0, 500, 1000 and 2500 when there is no Buy Now`() {
        assertEquals(listOf(21_000L, 21_500L, 22_000L, 23_500L), BidRules.quickBidAmounts(21_000, buyNowPrice = null))
    }

    @Test
    fun `quick amounts at or above Buy Now are left out`() {
        assertEquals(listOf(21_000L, 21_500L), BidRules.quickBidAmounts(21_000, buyNowPrice = 22_000))
    }

    @Test
    fun `no quick amounts when the minimum already equals Buy Now, as on D-0042`() {
        assertEquals(emptyList<Long>(), BidRules.quickBidAmounts(32_500, buyNowPrice = 32_500))
    }
}
