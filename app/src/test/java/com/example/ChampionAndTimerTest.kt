package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.GameMode
import com.example.data.HazariUiState
import com.example.game.PlayerSeat
import com.example.ui.components.ChampionModal
import com.example.ui.theme.HazariTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h360dp-land-mdpi")
class ChampionAndTimerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleSeats = listOf(
        PlayerSeat(index = 0, name = "You", isHuman = true, totalScore = 1040),
        PlayerSeat(index = 1, name = "Guest-bb", isHuman = false, totalScore = 820),
        PlayerSeat(index = 2, name = "Rakib", isHuman = false, totalScore = 710),
        PlayerSeat(index = 3, name = "Guest-37", isHuman = false, totalScore = 590)
    )

    @Test
    fun defaultTimer_isOneMinuteFortySeconds() {
        assertEquals(100, HazariUiState().timeRemainingSeconds)
    }

    @Test
    fun championModal_freeMode_showsBackToLobbyInLandscapeAndClicks() {
        var lobbyClicks = 0
        composeRule.setContent {
            HazariTheme {
                ChampionModal(
                    winner = sampleSeats.first(),
                    seats = sampleSeats,
                    gameMode = GameMode.FREE,
                    prizeWonUsdt = 0.0,
                    onRematch = {},
                    onLobby = { lobbyClicks += 1 }
                )
            }
        }
        composeRule.onNodeWithTag("back_to_lobby_button").assertIsDisplayed().performClick()
        assertEquals(1, lobbyClicks)
        composeRule.onNodeWithTag("champion_close_lobby_button").assertIsDisplayed().performClick()
        assertEquals(2, lobbyClicks)
    }

    @Test
    fun championModal_bettingMode_showsPrizeAndBackToLobbyInLandscape() {
        var backClicked = false
        composeRule.setContent {
            HazariTheme {
                ChampionModal(
                    winner = sampleSeats.first(),
                    seats = sampleSeats,
                    gameMode = GameMode.ONLINE_BET,
                    prizeWonUsdt = 3.92,
                    onRematch = {},
                    onLobby = { backClicked = true }
                )
            }
        }
        composeRule.onNodeWithTag("back_to_lobby_button").assertIsDisplayed().performClick()
        assertTrue(backClicked)
    }

    @Test
    fun championModal_onlineProMode_showsBackToLobbyAndRematchInLandscape() {
        var lobbyCalled = false
        composeRule.setContent {
            HazariTheme {
                ChampionModal(
                    winner = sampleSeats[1],
                    seats = sampleSeats,
                    gameMode = GameMode.ONLINE_PRO,
                    prizeWonUsdt = 0.0,
                    onRematch = {},
                    onLobby = { lobbyCalled = true }
                )
            }
        }
        composeRule.onNodeWithTag("rematch_button").assertIsDisplayed()
        composeRule.onNodeWithTag("back_to_lobby_button").assertIsDisplayed().performClick()
        assertTrue(lobbyCalled)
    }
}
