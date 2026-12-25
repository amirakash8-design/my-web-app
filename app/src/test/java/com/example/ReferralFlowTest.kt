package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ReferralStatus
import com.example.data.WalletLimits
import com.example.viewmodel.HazariViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReferralFlowTest {

    private lateinit var app: Application

    @Before
    @After
    fun clearPrefs() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("hazari_pro_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun referralBonus_isNotPaidOnSignup_onlyOnceOnFirstApprovedDeposit_andCreditedToInviter() {
        val vm = HazariViewModel(app)

        // 1. Alice signs up and gets her unique invite code
        vm.submitGmailLogin("alice@gmail.com", "Alice")
        val aliceCode = vm.uiState.value.user?.referralCode.orEmpty()
        assertTrue("Alice should have an HZ- referral code", aliceCode.startsWith("HZ-"))
        val startBalance = vm.uiState.value.wallet.usdtBalance

        // Self-referral must be rejected
        vm.applyReferralCode(aliceCode)
        assertNull("Self-referral must not be saved", vm.uiState.value.user?.referredByCode)

        // 2. Bob signs up using Alice's referral code
        vm.logout()
        vm.submitGmailLogin("bob@gmail.com", "Bob", aliceCode)
        val bobCode = vm.uiState.value.user?.referralCode.orEmpty()
        assertNotEquals(aliceCode, bobCode)
        assertEquals(aliceCode, vm.uiState.value.user?.referredByCode)

        // Signup alone must NOT pay the ৳5 bonus
        val pendingRec = vm.uiState.value.referralRecords.firstOrNull { it.referredUserName == "Bob" }
        assertNotNull(pendingRec)
        assertEquals(ReferralStatus.PENDING_DEPOSIT, pendingRec?.status)
        assertEquals(startBalance, vm.uiState.value.wallet.usdtBalance, 0.0001)
        assertEquals(0.0, vm.uiState.value.pendingReferralCreditsBdt[aliceCode] ?: 0.0, 0.0001)

        // 3. Bob submits his first deposit (2 USDT); non-admin cannot approve it
        vm.submitDepositRequest("USDT", "2", "TXN_BOB_01")
        val dep1 = vm.uiState.value.depositRequests.first()
        vm.approveDeposit(dep1.id)
        assertEquals(com.example.data.DepositStatus.PENDING, vm.uiState.value.depositRequests.first().status)

        // Admin verifies session & approves Bob's first deposit
        setAdminFlag(vm, true)
        vm.approveDeposit(dep1.id)

        // Bob only gets his 2 USDT deposit — NOT Alice's ৳5 bonus!
        assertEquals(startBalance + 2.0, vm.uiState.value.wallet.usdtBalance, 0.0001)
        // Referral is now REWARDED and Alice has ৳5 pending credit
        val rewardedRec = vm.uiState.value.referralRecords.first { it.referredUserName == "Bob" }
        assertEquals(ReferralStatus.REWARDED, rewardedRec.status)
        assertEquals(5.0, vm.uiState.value.pendingReferralCreditsBdt[aliceCode] ?: 0.0, 0.0001)

        // 4. Bob's SECOND deposit must NOT award another ৳5
        setAdminFlag(vm, false)
        vm.submitDepositRequest("USDT", "2", "TXN_BOB_02")
        val dep2 = vm.uiState.value.depositRequests.first { it.txId == "TXN_BOB_02" }
        setAdminFlag(vm, true)
        vm.approveDeposit(dep2.id)
        setAdminFlag(vm, false)
        assertEquals(5.0, vm.uiState.value.pendingReferralCreditsBdt[aliceCode] ?: 0.0, 0.0001)

        // 5. Alice logs back in and automatically claims her ৳5 (≈ $0.04 USDT) bonus!
        val beforeAliceClaim = vm.uiState.value.wallet.usdtBalance
        vm.logout()
        vm.submitGmailLogin("alice@gmail.com", "Alice")
        assertEquals(
            beforeAliceClaim + WalletLimits.bdtToUsdt(5.0),
            vm.uiState.value.wallet.usdtBalance,
            0.0001
        )
        assertEquals(5.0, vm.uiState.value.myReferralEarnedBdt, 0.0001)
        assertEquals(1, vm.uiState.value.myReferralRewardedCount)
        assertNull(vm.uiState.value.pendingReferralCreditsBdt[aliceCode])
    }

    private var savedUserBeforeAdmin: com.example.data.UserProfile? = null

    @Suppress("UNCHECKED_CAST")
    private fun setAdminFlag(vm: HazariViewModel, enable: Boolean) {
        val field = HazariViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        val flow = field.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<com.example.data.HazariUiState>
        val cur = flow.value
        if (enable) {
            savedUserBeforeAdmin = cur.user
            flow.value = cur.copy(
                isFirebaseSignedIn = true,
                user = com.example.data.UserProfile(
                    name = "Admin",
                    email = com.example.data.AdminConfig.ADMIN_EMAIL,
                    isGuest = false
                )
            )
        } else {
            flow.value = cur.copy(
                isFirebaseSignedIn = false,
                user = savedUserBeforeAdmin
            )
        }
    }
}
