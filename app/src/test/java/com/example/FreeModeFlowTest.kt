package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreeModeFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestLogin_and_startFreeMode_rendersTableAndCards() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gmail_login_button").assertIsDisplayed()
        composeRule.onNodeWithTag("guest_login_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("start_free_game_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hand_card_0").assertIsDisplayed()
        composeRule.onNodeWithTag("score_note_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("score_note_popup").assertIsDisplayed()

        composeRule.waitUntil(timeoutMillis = 3500L) {
            composeRule.onAllNodesWithTag("score_note_popup").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("score_note_popup").assertDoesNotExist()

        composeRule.onNodeWithTag("auto_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("game_ready_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("game_back_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lobby_tab_betting").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_online_game_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hand_card_0").assertIsDisplayed()
        composeRule.onNodeWithTag("hand_card_12").assertIsDisplayed()

        composeRule.onNodeWithTag("game_back_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lobby_tab_account").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_name_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_country_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("lobby_tab_free").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_online_pro_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("online_google_signin_button").assertIsDisplayed()
    }
}
