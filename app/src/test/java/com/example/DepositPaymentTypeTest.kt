package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminConfig
import com.example.data.BdtPaymentTypes
import com.example.data.HazariStorage
import com.example.data.HazariUiState
import com.example.data.UserProfile
import com.example.viewmodel.HazariViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DepositPaymentTypeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    @After
    fun clearPrefs() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("hazari_pro_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Suppress("UNCHECKED_CAST")
    private fun setAdminSession(vm: HazariViewModel, enable: Boolean) {
        val field = HazariViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        val flow = field.get(vm) as MutableStateFlow<HazariUiState>
        val cur = flow.value
        flow.value = cur.copy(
            isFirebaseSignedIn = enable,
            user = if (enable) {
                UserProfile(name = "Admin", email = AdminConfig.ADMIN_EMAIL, isGuest = false)
            } else {
                UserProfile(name = "Guest Player", email = null, isGuest = true)
            }
        )
    }

    @Test
    fun depositShowsSendMoneyByDefault_andAdminCanSwitchToCashOut() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread { vm.deleteAccountAndData() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guest_login_button").performClick()
        composeRule.waitForIdle()

        // Default is Send Money
        assertEquals(BdtPaymentTypes.SEND_MONEY, vm.uiState.value.adminSettings.bdtPaymentType)

        // Open Deposit and switch to Bangladeshi Taka (BDT)
        composeRule.runOnUiThread { vm.openDepositModal() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bangladeshi Taka (৳)").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deposit_bdt_payment_type_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Send Money").assertIsDisplayed()
        composeRule.onNodeWithText("Please use Send Money to this number").assertIsDisplayed()

        composeRule.runOnUiThread { vm.closeDepositModal() }
        composeRule.waitForIdle()

        // Non-admin cannot change payment type or Binance UID
        composeRule.runOnUiThread {
            vm.updateAdminWallets("0x123", "999888777", "01800-000000", "", BdtPaymentTypes.CASH_OUT)
        }
        composeRule.waitForIdle()
        assertEquals(BdtPaymentTypes.SEND_MONEY, vm.uiState.value.adminSettings.bdtPaymentType)
        assertEquals("", vm.uiState.value.adminSettings.binanceUid)

        // Verified admin opens Admin Panel -> Settings -> selects Cash Out -> Save Settings
        composeRule.runOnUiThread {
            setAdminSession(vm, true)
            val field = HazariViewModel::class.java.getDeclaredField("_uiState")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(vm) as MutableStateFlow<HazariUiState>
            flow.value = flow.value.copy(showAdminPanelModal = true)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_bdt_type_cash_out").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_save_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(BdtPaymentTypes.CASH_OUT, vm.uiState.value.adminSettings.bdtPaymentType)

        // Persisted in storage
        val storageField = HazariViewModel::class.java.getDeclaredField("storage")
        storageField.isAccessible = true
        val vmStorage = storageField.get(vm) as HazariStorage
        assertEquals(BdtPaymentTypes.CASH_OUT, vmStorage.loadAdminSettings().bdtPaymentType)

        // Deposit modal now shows Cash Out on the BDT number
        composeRule.runOnUiThread {
            vm.closeAdminPanel()
            vm.openDepositModal()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bangladeshi Taka (৳)").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deposit_bdt_payment_type_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Cash Out").assertIsDisplayed()
        composeRule.onNodeWithText("Please use Cash Out to this number").assertIsDisplayed()

        // Admin can switch back to Send Money
        composeRule.runOnUiThread {
            vm.closeDepositModal()
            vm.updateAdminWallets(
                vm.uiState.value.adminSettings.usdtWalletAddress,
                "",
                vm.uiState.value.adminSettings.bdtPaymentNumber,
                "",
                BdtPaymentTypes.SEND_MONEY
            )
            vm.openDepositModal()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bangladeshi Taka (৳)").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Send Money").assertIsDisplayed()
        composeRule.onNodeWithText("Please use Send Money to this number").assertIsDisplayed()
    }

    @Test
    fun usdtDeposit_showsOrAndBinanceUid_andAdminCanSaveUid() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread { vm.deleteAccountAndData() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guest_login_button").performClick()
        composeRule.waitForIdle()

        // Open USDT Deposit modal before admin sets UID
        composeRule.runOnUiThread { vm.openDepositModal() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("OR").assertIsDisplayed()
        composeRule.onNodeWithTag("deposit_binance_uid_box").assertIsDisplayed()
        composeRule.onNodeWithText("Binance UID (Demo):").assertIsDisplayed()
        composeRule.onNodeWithText("Not set by admin yet").assertIsDisplayed()
        composeRule.onNodeWithTag("deposit_copy_binance_uid_button").assertDoesNotExist()

        // Admin saves Binance UID
        composeRule.runOnUiThread {
            vm.closeDepositModal()
            setAdminSession(vm, true)
            vm.updateAdminWallets(
                vm.uiState.value.adminSettings.usdtWalletAddress,
                "482910375",
                vm.uiState.value.adminSettings.bdtPaymentNumber,
                "",
                BdtPaymentTypes.SEND_MONEY
            )
            vm.openDepositModal()
        }
        composeRule.waitForIdle()

        assertEquals("482910375", vm.uiState.value.adminSettings.binanceUid)
        val storageField = HazariViewModel::class.java.getDeclaredField("storage")
        storageField.isAccessible = true
        val vmStorage = storageField.get(vm) as HazariStorage
        assertEquals("482910375", vmStorage.loadAdminSettings().binanceUid)

        composeRule.onNodeWithText("OR").assertIsDisplayed()
        composeRule.onNodeWithText("482910375").assertIsDisplayed()
        composeRule.onNodeWithTag("deposit_copy_binance_uid_button").assertIsDisplayed()
    }
}
