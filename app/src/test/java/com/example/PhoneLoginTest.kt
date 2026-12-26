package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminConfig
import com.example.data.AppScreen
import com.example.viewmodel.HazariViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhoneLoginTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    @After
    fun clearPrefs() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("hazari_pro_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun resetToFreshLogin(): HazariViewModel {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread { vm.deleteAccountAndData() }
        composeRule.waitForIdle()
        return vm
    }

    @Test
    fun phoneNormalization_matchesBangladeshAndInternationalFormats() {
        assertEquals("01786735988", AdminConfig.normalizePhone("01786735988"))
        assertEquals("01786735988", AdminConfig.normalizePhone("+8801786735988"))
        assertEquals("01786735988", AdminConfig.normalizePhone("8801786-735 988"))
        assertEquals("01786735988", AdminConfig.combineWithDialCode("+880", "1786735988"))
        assertEquals("01786735988", AdminConfig.combineWithDialCode("+880", "01786735988"))
        assertEquals("+919876543210", AdminConfig.combineWithDialCode("+91", "9876543210"))
        assertEquals("+919876543210", AdminConfig.combineWithDialCode("+91", "09876543210"))
        assertEquals("+966512345678", AdminConfig.combineWithDialCode("+966", "512345678"))
        assertEquals("+15551234567", AdminConfig.combineWithDialCode("+880", "+1 555 123 4567"))
        assertTrue(AdminConfig.isValidPhone("01786735988"))
        assertTrue(AdminConfig.isValidPhone("+919876543210"))
        assertTrue(AdminConfig.isValidPhone("+966512345678"))
        assertFalse(AdminConfig.isValidPhone("12345"))
    }

    @Test
    fun countryCodeSelector_allowsInternationalPlayerLogin() {
        val vm = resetToFreshLogin()

        composeRule.onNodeWithTag("login_country_code_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_code_item_+91").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("login_name_input").performTextInput("Arjun")
        composeRule.onNodeWithTag("login_phone_input").performTextInput("9876543210")
        composeRule.onNodeWithTag("phone_login_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("+919876543210", vm.uiState.value.user?.phone)
        assertEquals("India", vm.uiState.value.user?.country)
        assertEquals("\uD83C\uDDEE\uD83C\uDDF3", vm.uiState.value.user?.countryFlag)
        assertFalse(vm.uiState.value.isAdminUser)
    }

    @Test
    fun nameAndPhoneLogin_enforcesOneRegistrationPerPhone_andGrantsDailyBonus() {
        val vm = resetToFreshLogin()

        // Invalid phone shows error
        composeRule.onNodeWithTag("login_name_input").performTextInput("Rafi")
        composeRule.onNodeWithTag("login_phone_input").performTextInput("123")
        composeRule.onNodeWithTag("phone_login_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("login_error_text").performScrollTo().assertIsDisplayed()
        assertEquals(AppScreen.LOGIN, vm.uiState.value.screen)

        // Fresh valid registration succeeds and grants +৳1 daily bonus
        composeRule.runOnUiThread {
            vm.loginWithPhone("Rafi Ahmed", "01712345678")
        }
        composeRule.waitForIdle()
        assertEquals(AppScreen.LOBBY, vm.uiState.value.screen)
        assertEquals("Rafi Ahmed", vm.uiState.value.user?.name)
        assertEquals("01712345678", vm.uiState.value.user?.phone)
        assertFalse(vm.uiState.value.isAdminUser)
        assertEquals(1, vm.uiState.value.dailyBonus.bonusBalance)
        assertEquals(0.008, vm.uiState.value.wallet.usdtBalance, 0.0001)
        composeRule.onNodeWithTag("lobby_admin_button").assertDoesNotExist()

        // Log out and try registering the SAME phone (+880 prefix) with a DIFFERENT name -> blocked!
        composeRule.runOnUiThread {
            vm.logout()
            vm.loginWithPhone("Other Person", "+8801712345678")
        }
        composeRule.waitForIdle()
        assertEquals(AppScreen.LOGIN, vm.uiState.value.screen)
        assertNotNull(vm.uiState.value.phoneLoginError)
        composeRule.onNodeWithTag("login_error_text").performScrollTo().assertIsDisplayed()

        // Logging back in with SAME phone & SAME name succeeds
        composeRule.runOnUiThread {
            vm.loginWithPhone("rafi ahmed", "+8801712345678")
        }
        composeRule.waitForIdle()
        assertEquals(AppScreen.LOBBY, vm.uiState.value.screen)
        assertEquals("Rafi Ahmed", vm.uiState.value.user?.name)
        // Still only 1 daily bonus for today (no double credit)
        assertEquals(1, vm.uiState.value.dailyBonus.bonusBalance)
    }

    @Test
    fun fixedAdminPhone_enablesAdminButton_andRequiresPinModal() {
        val vm = resetToFreshLogin()

        composeRule.runOnUiThread {
            vm.loginWithPhone("Admin", "01786735988")
        }
        composeRule.waitForIdle()
        assertEquals(AppScreen.LOBBY, vm.uiState.value.screen)
        assertTrue(vm.uiState.value.isAdminUser)
        composeRule.onNodeWithTag("lobby_admin_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.showAdminPinModal)
        assertFalse(vm.uiState.value.showAdminPanelModal)
        composeRule.onNodeWithText("Set Admin PIN").assertIsDisplayed()
    }
}
