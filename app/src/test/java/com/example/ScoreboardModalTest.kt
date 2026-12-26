package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.RoundScoreRecord
import com.example.game.PlayerSeat
import com.example.ui.components.ScoreboardModal
import com.example.ui.theme.HazariTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h360dp-land-hdpi")
class ScoreboardModalTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSeats() = listOf(
        PlayerSeat(index = 0, name = "Player", isHuman = true, avatarInitial = "P", totalScore = 80, roundPoints = 80),
        PlayerSeat(index = 1, name = "Guest-bb", isHuman = false, avatarInitial = "G", totalScore = 280, roundPoints = 280),
        PlayerSeat(index = 2, name = "Rakib", isHuman = false, avatarInitial = "R", totalScore = 0, roundPoints = 0),
        PlayerSeat(index = 3, name = "Guest-37", isHuman = false, avatarInitial = "G", totalScore = 0, roundPoints = 0)
    )

    private fun sampleHistory() = listOf(
        RoundScoreRecord(
            roundNumber = 1,
            pointsBySeat = mapOf(0 to 80, 1 to 280, 2 to 0, 3 to 0),
            totalsAfterBySeat = mapOf(0 to 80, 1 to 280, 2 to 0, 3 to 0)
        )
    )

    @Test
    fun allFourPlayers_visibleSimultaneouslyInLandscape_andCloseButtonWorks() {
        var dismissed = false
        composeRule.setContent {
            HazariTheme {
                ScoreboardModal(
                    roundNumber = 1,
                    seats = sampleSeats(),
                    history = sampleHistory(),
                    isRoundTransition = false,
                    onContinueNextRound = {},
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scoreboard_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Score - Second Place").assertIsDisplayed()
        composeRule.onNodeWithText("You").assertIsDisplayed()
        composeRule.onNodeWithText("Guest-bb").assertIsDisplayed()
        composeRule.onNodeWithText("Rakib").assertIsDisplayed()
        composeRule.onNodeWithText("Guest-37").assertIsDisplayed()
        composeRule.onNodeWithText("Game Length : 1000").assertIsDisplayed()

        // Both round row and totals row show 80, 280, 0, 0
        assertEquals(2, composeRule.onAllNodesWithText("80").fetchSemanticsNodes().size)
        assertEquals(2, composeRule.onAllNodesWithText("280").fetchSemanticsNodes().size)
        assertEquals(4, composeRule.onAllNodesWithText("0").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("scoreboard_close_button").assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun roundTransition_showsAllFourPlayersAndNextRoundControlsInLandscape() {
        var continued = false
        composeRule.setContent {
            HazariTheme {
                ScoreboardModal(
                    roundNumber = 2,
                    seats = sampleSeats(),
                    history = sampleHistory(),
                    isRoundTransition = true,
                    autoAdvanceSeconds = 3,
                    onContinueNextRound = { continued = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scoreboard_panel").assertIsDisplayed()
        composeRule.onNodeWithText("You").assertIsDisplayed()
        composeRule.onNodeWithText("Guest-bb").assertIsDisplayed()
        composeRule.onNodeWithText("Rakib").assertIsDisplayed()
        composeRule.onNodeWithText("Guest-37").assertIsDisplayed()
        composeRule.onNodeWithTag("round_summary_countdown").assertIsDisplayed()
        composeRule.onNodeWithTag("next_round_button").assertIsDisplayed().performClick()
        assertTrue(continued)
    }
}
