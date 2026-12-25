package com.example

import com.example.data.WalletLimits
import org.junit.Assert.assertEquals
import org.junit.Test

class BetPayoutFeeTest {

    @Test
    fun adminFee_isTenBdt_equivalentToEightCentsUsdt() {
        assertEquals(10.0, WalletLimits.ADMIN_FEE_BDT, 0.0001)
        assertEquals(0.08, WalletLimits.adminFeeUsdt, 0.0001)
    }

    @Test
    fun netBetPrizeUsdt_deductsTenBdtFeeFromGrossPot() {
        assertEquals(0.92, WalletLimits.netBetPrizeUsdt(0.25), 0.0001) // $1.00 - $0.08 (৳10)
        assertEquals(1.92, WalletLimits.netBetPrizeUsdt(0.50), 0.0001) // $2.00 - $0.08 (৳10)
        assertEquals(3.92, WalletLimits.netBetPrizeUsdt(1.00), 0.0001) // $4.00 - $0.08 (৳10)
        assertEquals(7.92, WalletLimits.netBetPrizeUsdt(2.00), 0.0001) // $8.00 - $0.08 (৳10)
        assertEquals(0.0, WalletLimits.netBetPrizeUsdt(0.0), 0.0001)
    }
}
