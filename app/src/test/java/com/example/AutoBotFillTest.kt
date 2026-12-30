package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppScreen
import com.example.data.GameMode
import com.example.data.HazariUiState
import com.example.data.ProRoom
import com.example.viewmodel.HazariViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AutoBotFillTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Suppress("UNCHECKED_CAST")
    private fun setWaitingRoomState(
        vm: HazariViewModel,
        roomType: String,
        betUsdt: Double,
        reserved: Double,
        countdown: Int
    ) {
        val field = HazariViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        val flow = field.get(vm) as MutableStateFlow<HazariUiState>
        val room = ProRoom(
            id = "room_test_1",
            hostUid = "uid_me",
            status = "waiting",
            playerUids = listOf("uid_me"),
            playerNames = mapOf("uid_me" to "Akash"),
            playerInitials = mapOf("uid_me" to "A"),
            roomType = roomType,
            betUsdt = betUsdt
        )
        flow.value = flow.value.copy(
            screen = AppScreen.LOBBY,
            showMatchmakingModal = true,
            isMatchmakingLoading = false,
            matchmakingError = null,
            matchmakingRoom = room,
            activeRoomId = null, // avoid Firestore call in unit test
            activeBetStakeReserved = reserved,
            botFillCountdownSeconds = countdown
        )
    }

    @Test
    fun matchmakingModal_showsCountdownAndStartsFreeBotMatchOnClick() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            setWaitingRoomState(vm, roomType = "free", betUsdt = 0.0, reserved = 0.0, countdown = 10)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bot_fill_countdown_text").assertIsDisplayed()
        composeRule.onNodeWithText("Auto-starting with bots in 10s").assertIsDisplayed()
        composeRule.onNodeWithTag("play_with_bots_now_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val state = vm.uiState.value
        assertFalse(state.showMatchmakingModal)
        assertEquals(AppScreen.GAME, state.screen)
        assertEquals(GameMode.FREE, state.gameMode)
        assertEquals(0, state.botFillCountdownSeconds)
        assertEquals(4, state.seats.size)
        assertEquals(1, state.seats.count { it.isHuman })
        assertEquals(3, state.seats.count { !it.isHuman })
        assertNull(state.activeRoomId)
    }

    @Test
    fun betWaitingRoom_transitionsToLocalBetBotMatchAndKeepsStakeCommitted() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            setWaitingRoomState(vm, roomType = "bet", betUsdt = 1.0, reserved = 1.0, countdown = 4)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bot_fill_countdown_text").assertIsDisplayed()
        composeRule.onNodeWithText("Auto-starting with bots in 4s").assertIsDisplayed()
        composeRule.onNodeWithTag("play_with_bots_now_button").performClick()
        composeRule.waitForIdle()

        val state = vm.uiState.value
        assertFalse(state.showMatchmakingModal)
        assertEquals(AppScreen.GAME, state.screen)
        assertEquals(GameMode.ONLINE_BET, state.gameMode)
        assertEquals(1.0, state.tableBetUsdt, 1e-6)
        assertEquals(0.0, state.activeBetStakeReserved, 1e-6)
        assertEquals(0, state.botFillCountdownSeconds)
        assertEquals(3, state.seats.count { !it.isHuman })
        assertTrue(state.toastMessage?.contains("bots", ignoreCase = true) == true)
    }

    @Test
    fun handleProRoomSnapshot_waitingStartsCountdown_andPlayingFourCancelsIt() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        val method = HazariViewModel::class.java.getDeclaredMethod(
            "handleProRoomSnapshot",
            ProRoom::class.java,
            String::class.java
        )
        method.isAccessible = true

        composeRule.runOnUiThread {
            setWaitingRoomState(vm, roomType = "free", betUsdt = 0.0, reserved = 0.0, countdown = 0)
            val waitingRoom = ProRoom(
                id = "room_wait",
                hostUid = "uid_me",
                status = "waiting",
                playerUids = listOf("uid_me"),
                playerNames = mapOf("uid_me" to "Akash"),
                playerInitials = mapOf("uid_me" to "A"),
                roomType = "free"
            )
            method.invoke(vm, waitingRoom, "uid_me")
        }
        composeRule.waitForIdle()
        assertEquals(HazariViewModel.BOT_FILL_WAIT_SECONDS, vm.uiState.value.botFillCountdownSeconds)

        composeRule.runOnUiThread {
            val fullDeck = (0 until 52).map { "SPADES_TWO" } // dummy 52-card list for snapshot check
            val playingRoom = ProRoom(
                id = "room_wait",
                hostUid = "uid_me",
                status = "playing",
                playerUids = listOf("uid_me", "u2", "u3", "u4"),
                playerNames = mapOf("uid_me" to "Akash", "u2" to "P2", "u3" to "P3", "u4" to "P4"),
                playerInitials = mapOf("uid_me" to "A", "u2" to "P", "u3" to "P", "u4" to "P"),
                roomType = "free",
                dealtDeck = fullDeck
            )
            method.invoke(vm, playingRoom, "uid_me")
        }
        composeRule.waitForIdle()
        assertEquals(0, vm.uiState.value.botFillCountdownSeconds)
        assertFalse(vm.uiState.value.showMatchmakingModal)
        assertEquals(GameMode.ONLINE_PRO, vm.uiState.value.gameMode)
    }
}
