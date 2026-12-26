package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class LobbyTouchDiagnosticTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun lobby_everyButtonRespondsToTouchInput() {
        composeRule.waitForIdle()
        // Guest login -> Lobby (or already in Lobby if SharedPreferences persisted from prior test)
        val guestNodes = composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("guest_login_button")).fetchSemanticsNodes()
        if (guestNodes.isNotEmpty()) {
            composeRule.onNodeWithTag("guest_login_button").assertIsDisplayed().performTouchInput { click() }
            composeRule.waitForIdle()
        }

        // 0. Rules modal opens and closes cleanly
        composeRule.onNodeWithTag("lobby_rules_button").performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Got it!").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        // 1. Free mode button works directly
        composeRule.onNodeWithTag("start_free_game_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hand_card_0").assertIsDisplayed()
        composeRule.onNodeWithTag("hand_card_12").assertIsDisplayed()

        // Back to lobby
        composeRule.onNodeWithTag("game_back_button").performTouchInput { click() }
        composeRule.waitForIdle()

        // 2. Betting tab -> Bet pill + Online Betting mode
        composeRule.onNodeWithTag("lobby_tab_betting").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bet_option_1").performScrollTo().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_online_game_button").performScrollTo().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hand_card_0").assertIsDisplayed()

        // Back to lobby
        composeRule.onNodeWithTag("game_back_button").performTouchInput { click() }
        composeRule.waitForIdle()

        // 3. Logout button
        composeRule.onNodeWithTag("lobby_logout_button").performScrollTo().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guest_login_button").assertIsDisplayed()
    }
}
