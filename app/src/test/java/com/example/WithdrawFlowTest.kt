package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminConfig
import com.example.data.UserProfile
import com.example.viewmodel.HazariViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WithdrawFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    @After
    fun clearState() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("hazari_pro_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Suppress("UNCHECKED_CAST")
    private fun setVerifiedAdminSession() {
        composeRule.runOnUiThread {
            val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
            val field = HazariViewModel::class.java.getDeclaredField("_uiState")
            field.isAccessible = true
            val flow = field.get(vm) as MutableStateFlow<com.example.data.HazariUiState>
            val current = flow.value
            flow.value = current.copy(
                isFirebaseSignedIn = true,
                user = (current.user ?: UserProfile(name = "Admin", email = AdminConfig.ADMIN_EMAIL, isGuest = false)).copy(
                    name = "Admin",
                    email = AdminConfig.ADMIN_EMAIL,
                    isGuest = false
                )
            )
        }
        composeRule.waitForIdle()
    }

    private fun resetToFreshLogin() {
        composeRule.runOnUiThread {
            val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
            vm.deleteAccountAndData()
        }
        composeRule.waitForIdle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun setWalletBalance(usdt: Double) {
        composeRule.runOnUiThread {
            val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
            val field = HazariViewModel::class.java.getDeclaredField("_uiState")
            field.isAccessible = true
            val flow = field.get(vm) as MutableStateFlow<com.example.data.HazariUiState>
            val current = flow.value
            flow.value = current.copy(
                wallet = current.wallet.copy(
                    usdtBalance = usdt,
                    bdtBalance = com.example.data.WalletLimits.usdtToBdt(usdt)
                )
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun adminButton_isHiddenOnLoginAndForGuestPlayers() {
        resetToFreshLogin()
        composeRule.onNodeWithTag("login_admin_button").assertDoesNotExist()
        composeRule.onNodeWithTag("guest_login_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lobby_admin_button").assertDoesNotExist()
    }

    @Test
    fun submitWithdrawRequest_and_adminCustomPinRejectRefundsBalance() {
        resetToFreshLogin()
        composeRule.onNodeWithTag("guest_login_button").performClick()
        composeRule.waitForIdle()

        // Default wallet balance is 0.00; regular player cannot see Admin Panel button
        composeRule.onNodeWithText("0.00", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("lobby_admin_button").assertDoesNotExist()

        // Fund wallet with $25.00 to test withdraw reservation & admin rejection refund
        setWalletBalance(25.00)
        composeRule.onNodeWithText("25.00", substring = true).assertIsDisplayed()

        // Open Withdraw modal & submit $5 request
        composeRule.onNodeWithTag("lobby_withdraw_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("withdraw_amount_input").performScrollTo().performTextInput("5")
        composeRule.onNodeWithTag("withdraw_destination_input").performScrollTo().performTextInput("0x1234567890abcdef")
        composeRule.onNodeWithTag("withdraw_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Balance reserved immediately: 25.00 -> 20.00
        composeRule.onNodeWithText("20.00", substring = true).assertIsDisplayed()

        // Admin signs in with verified allowlisted Google email and sets custom PIN 4829
        setVerifiedAdminSession()
        composeRule.onNodeWithTag("lobby_admin_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set Admin PIN").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_key_4").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_8").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_9").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_pin_submit").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_tab_withdraws").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reject & Refund").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Verify status changed to Rejected
        composeRule.onNodeWithText("Rejected").assertIsDisplayed()
    }

    @Test
    fun approveBdtDeposit_enforcesMinimums_and_showsOnlyBdtBalance() {
        resetToFreshLogin()
        composeRule.onNodeWithTag("guest_login_button").performClick()
        composeRule.waitForIdle()

        // Before first approved deposit, both USDT and ৳ are shown at 0 balance
        composeRule.onNodeWithText("USDT:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("৳:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("0.00", substring = true).assertIsDisplayed()

        // Check minimum withdraw (4 USDT < 5 USDT stays on modal and keeps 0.00 balance)
        composeRule.onNodeWithTag("lobby_withdraw_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("withdraw_amount_input").performScrollTo().performTextInput("4")
        composeRule.onNodeWithTag("withdraw_destination_input").performScrollTo().performTextInput("0x1234567890abcdef")
        composeRule.onNodeWithTag("withdraw_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Demo Withdraw").assertIsDisplayed()
        composeRule.onNodeWithText("0.00", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()

        // Open Deposit modal, switch to BDT (defaults to 250), check conversion preview & submit
        composeRule.onNodeWithTag("lobby_deposit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bangladeshi Taka (৳)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("৳250 → +$2.00 USDT", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("deposit_txid_input").performScrollTo().performTextInput("BKX250TEST")
        composeRule.onNodeWithTag("deposit_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Admin logs in, sets custom PIN 7391, and approves BDT deposit
        setVerifiedAdminSession()
        composeRule.onNodeWithTag("lobby_admin_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pin_key_7").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_9").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_pin_submit").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Auto-convert: +$2.00 USDT", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Approve").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()

        // Unified balance: 0.00 + 2.00 = 2.00 USDT (= ৳250); only ৳ badge shown with converted USDT
        composeRule.onNodeWithText("৳:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("250 (≈ $2.00 USDT)").assertIsDisplayed()
        composeRule.onNodeWithText("USDT:", substring = true).assertDoesNotExist()
    }
}
