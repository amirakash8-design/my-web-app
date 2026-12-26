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
class AdminNoticeTest {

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
    fun adminCanPublishAndClearLobbyNotice_andNonAdminCannotModify() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread { vm.deleteAccountAndData() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guest_login_button").performClick()
        composeRule.waitForIdle()

        // No notice initially
        composeRule.onNodeWithTag("lobby_notice_banner").assertDoesNotExist()

        // Regular player cannot publish a notice
        composeRule.runOnUiThread { vm.publishLobbyNotice("Fake notice") }
        composeRule.waitForIdle()
        assertEquals("", vm.uiState.value.adminSettings.lobbyNotice)
        composeRule.onNodeWithTag("lobby_notice_banner").assertDoesNotExist()

        // Verified admin publishes a Bengali notice -> immediately displayed in Lobby
        composeRule.runOnUiThread {
            setAdminSession(vm, true)
            vm.publishLobbyNotice("আজ রাত ৯টায় টুর্নামেন্ট!")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lobby_notice_banner").assertIsDisplayed()
        composeRule.onNodeWithText("আজ রাত ৯টায় টুর্নামেন্ট!").assertIsDisplayed()
        val bannerTop = composeRule.onNodeWithTag("lobby_notice_banner").fetchSemanticsNode().boundsInRoot.top
        val rulesTop = composeRule.onNodeWithTag("lobby_rules_button").fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("Admin notice must be pinned at the very top above profile/wallet bar", bannerTop < rulesTop)

        // Clearing notice hides the banner again
        composeRule.runOnUiThread { vm.publishLobbyNotice("") }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lobby_notice_banner").assertDoesNotExist()

        // Even inside Betting tab, published notice remains visible
        composeRule.runOnUiThread { vm.publishLobbyNotice("Server maintenance at 11 PM") }
        composeRule.onNodeWithTag("lobby_tab_betting").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lobby_notice_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Server maintenance at 11 PM").assertIsDisplayed()
    }
}
