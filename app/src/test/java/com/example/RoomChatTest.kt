package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppScreen
import com.example.data.GameMode
import com.example.data.HazariUiState
import com.example.data.RoomChatMessage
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
class RoomChatTest {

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
    private fun stateFlowOf(vm: HazariViewModel): MutableStateFlow<HazariUiState> {
        val field = HazariViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        return field.get(vm) as MutableStateFlow<HazariUiState>
    }

    @Test
    fun chatButtonHiddenInFreeMode_shownInOnlineAndBetting_andOpensModalWithMessages() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            vm.deleteAccountAndData()
            vm.startFreeGame()
        }
        composeRule.waitForIdle()

        // Free mode must NOT show the online table chat button
        composeRule.onNodeWithTag("game_chat_button").assertDoesNotExist()

        // Switch to ONLINE_PRO with sample messages & unread badge
        composeRule.runOnUiThread {
            val flow = stateFlowOf(vm)
            flow.value = flow.value.copy(
                screen = AppScreen.GAME,
                gameMode = GameMode.ONLINE_PRO,
                localChatUid = "uid_me",
                unreadChatCount = 2,
                roomChatMessages = listOf(
                    RoomChatMessage(id = "m1", senderUid = "uid_other", senderName = "Rafi", text = "Hello everyone!"),
                    RoomChatMessage(id = "m2", senderUid = "uid_me", senderName = "Me", text = "Thanks!")
                )
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("game_chat_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(0, vm.uiState.value.unreadChatCount)
        composeRule.onNodeWithTag("room_chat_modal").assertIsDisplayed()
        composeRule.onNodeWithText("Table Chat").assertIsDisplayed()
        composeRule.onNodeWithText("Online").assertIsDisplayed()
        composeRule.onNodeWithText("Rafi").assertIsDisplayed()
        composeRule.onNodeWithText("Hello everyone!").assertIsDisplayed()
        composeRule.onNodeWithText("Thanks!").assertIsDisplayed()

        composeRule.onNodeWithTag("room_chat_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("room_chat_modal").assertDoesNotExist()

        // Verify ONLINE_BET mode also shows chat button and Betting badge
        composeRule.runOnUiThread {
            val flow = stateFlowOf(vm)
            flow.value = flow.value.copy(gameMode = GameMode.ONLINE_BET)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_chat_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Betting").assertIsDisplayed()
    }
}
