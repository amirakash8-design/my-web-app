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
import com.example.data.DailyBonusState
import com.example.data.HazariStorage
import com.example.viewmodel.HazariViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailyBonusTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    @After
    fun clearPrefs() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("hazari_pro_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun resetToFreshLogin() {
        composeRule.runOnUiThread {
            ViewModelProvider(composeRule.activity)[HazariViewModel::class.java].deleteAccountAndData()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun verifiedLogin_autoClaimsOneDailyBonus_andBlocksDuplicateSameDay() {
        resetToFreshLogin()
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]

        composeRule.runOnUiThread {
            vm.submitGmailLogin("player@example.com", "Test Player")
        }
        composeRule.waitForIdle()

        assertEquals(1, vm.uiState.value.dailyBonus.bonusBalance)
        assertEquals(1, vm.uiState.value.dailyBonus.streakDays)
        assertTrue(vm.uiState.value.dailyBonus.claimedToday)
        assertEquals(0.008, vm.uiState.value.wallet.usdtBalance, 0.0001)
        assertEquals(1.0, vm.uiState.value.wallet.bdtEquivalent, 0.01)
        composeRule.onNodeWithTag("daily_bonus_claimed_badge").assertIsDisplayed()
        composeRule.onNodeWithText("৳:").assertIsDisplayed()
        composeRule.onNodeWithText("1").assertIsDisplayed()
        composeRule.onNodeWithText("+৳1 added to balance today • Total: ৳1").assertIsDisplayed()

        // Logging in again or tapping claim same day does not double-grant
        composeRule.runOnUiThread {
            vm.claimDailyLoginBonus()
            vm.submitGmailLogin("player@example.com", "Test Player")
        }
        composeRule.waitForIdle()
        assertEquals(1, vm.uiState.value.dailyBonus.bonusBalance)
        assertEquals(0.008, vm.uiState.value.wallet.usdtBalance, 0.0001)
        assertEquals(1.0, vm.uiState.value.wallet.bdtEquivalent, 0.01)
    }

    @Test
    fun nextDayLogin_incrementsDailyBonusAndStreak() {
        resetToFreshLogin()
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            val storageField = HazariViewModel::class.java.getDeclaredField("storage")
            storageField.isAccessible = true
            val vmStorage = storageField.get(vm) as HazariStorage
            vmStorage.saveDailyBonus(
                "streak@example.com",
                DailyBonusState(bonusBalance = 1, lastClaimDate = yesterday, streakDays = 1)
            )
            val seededWallet = vm.uiState.value.wallet.copy(usdtBalance = 0.008, bdtBalance = 1.0)
            vmStorage.saveWallet(seededWallet)
            val stateField = HazariViewModel::class.java.getDeclaredField("_uiState")
            stateField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val stateFlow = stateField.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<com.example.data.HazariUiState>
            stateFlow.value = stateFlow.value.copy(wallet = seededWallet)
            vm.submitGmailLogin("streak@example.com", "Streak Player")
        }
        composeRule.waitForIdle()

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val actual = vm.uiState.value.dailyBonus
        assertEquals(2, actual.bonusBalance)
        assertEquals(2, actual.streakDays)
        assertEquals(today, actual.lastClaimDate)
        assertTrue(actual.claimedToday)
        assertEquals(0.016, vm.uiState.value.wallet.usdtBalance, 0.0001)
        assertEquals(2.0, vm.uiState.value.wallet.bdtEquivalent, 0.01)
    }

    @Test
    fun guestMode_doesNotReceiveDailyBonus_andShowsGmailOnlyBadge() {
        resetToFreshLogin()
        composeRule.onNodeWithTag("guest_login_button").performClick()
        composeRule.waitForIdle()

        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        assertEquals(0, vm.uiState.value.dailyBonus.bonusBalance)
        assertFalse(vm.uiState.value.dailyBonus.claimedToday)
        assertEquals(0.0, vm.uiState.value.wallet.usdtBalance, 0.0001)
        assertEquals(0.0, vm.uiState.value.wallet.bdtEquivalent, 0.01)

        composeRule.onNodeWithTag("daily_bonus_guest_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("daily_bonus_claim_button").assertDoesNotExist()
        composeRule.onNodeWithText("Sign in with Gmail to earn ৳1 daily").assertIsDisplayed()

        composeRule.runOnUiThread {
            vm.claimDailyLoginBonus()
        }
        composeRule.waitForIdle()

        assertEquals(0, vm.uiState.value.dailyBonus.bonusBalance)
        assertFalse(vm.uiState.value.dailyBonus.claimedToday)
        assertEquals(0.0, vm.uiState.value.wallet.usdtBalance, 0.0001)
        assertEquals(0.0, vm.uiState.value.wallet.bdtEquivalent, 0.01)
    }
}
