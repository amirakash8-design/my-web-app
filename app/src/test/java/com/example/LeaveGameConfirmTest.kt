package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppScreen
import com.example.data.GameMode
import com.example.data.GamePhase
import com.example.data.HazariUiState
import com.example.game.HazariEngine
import com.example.game.PlayerSeat
import com.example.viewmodel.HazariViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LeaveGameConfirmTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Suppress("UNCHECKED_CAST")
    private fun setGameState(
        vm: HazariViewModel,
        mode: GameMode,
        phase: GamePhase,
        betUsdt: Double = 0.0
    ) {
        val deck = HazariEngine.createShuffledDeck(kotlin.random.Random(42))
        val seats = listOf(
            PlayerSeat(index = 0, name = "You", isHuman = true, cards = deck.subList(0, 13), avatarInitial = "Y"),
            PlayerSeat(index = 1, name = "Bot 1", isHuman = false, cards = deck.subList(13, 26), avatarInitial = "B"),
            PlayerSeat(index = 2, name = "Bot 2", isHuman = false, cards = deck.subList(26, 39), avatarInitial = "B"),
            PlayerSeat(index = 3, name = "Bot 3", isHuman = false, cards = deck.subList(39, 52), avatarInitial = "B")
        )
        val field = HazariViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        val flow = field.get(vm) as MutableStateFlow<HazariUiState>
        flow.value = flow.value.copy(
            screen = AppScreen.GAME,
            gameMode = mode,
            phase = phase,
            tableBetUsdt = betUsdt,
            seats = seats,
            roundNumber = 1,
            activeRoomId = null
        )
    }

    @Test
    fun freeMatch_backButtonShowsConfirm_stayKeepsInGame_leaveExitsToLobby() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            setGameState(vm, mode = GameMode.FREE, phase = GamePhase.ARRANGING)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("game_back_button").performClick()
        composeRule.waitForIdle()

        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        composeRule.onNodeWithTag("leave_game_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Leave Game?").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Are you sure you want to leave this match? Your current game progress will be lost."
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("cancel_leave_game_button").performClick()
        composeRule.waitForIdle()

        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        composeRule.onNodeWithTag("leave_game_dialog").assertDoesNotExist()

        composeRule.onNodeWithTag("game_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_leave_game_button").performClick()
        composeRule.waitForIdle()

        assertEquals(AppScreen.LOBBY, vm.uiState.value.screen)
    }

    @Test
    fun systemBackPress_duringActiveMatch_showsConfirmDialog() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            setGameState(vm, mode = GameMode.FREE, phase = GamePhase.ARRANGING)
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        composeRule.onNodeWithTag("leave_game_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Leave Game?").assertIsDisplayed()
    }

    @Test
    fun bettingMatch_backButtonWarnsStakeNotRefunded_andCancelStays() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            setGameState(vm, mode = GameMode.ONLINE_BET, phase = GamePhase.ARRANGING, betUsdt = 1.0)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("game_back_button").performClick()
        composeRule.waitForIdle()

        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        composeRule.onNodeWithTag("leave_game_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Are you sure you want to leave this match? Your bet stake of \$1 USDT will not be refunded."
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("cancel_leave_game_button").performClick()
        composeRule.waitForIdle()

        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
    }

    @Test
    fun matchOver_backButtonExitsImmediatelyWithoutConfirmDialog() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread {
            setGameState(vm, mode = GameMode.FREE, phase = GamePhase.MATCH_OVER)
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("leave_game_dialog").assertDoesNotExist()
        assertEquals(AppScreen.LOBBY, vm.uiState.value.screen)
    }
}
