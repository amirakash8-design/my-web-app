package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h360dp-land")
class GameTableSeatVisibilityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun enterFreeGameTable() {
        composeRule.waitForIdle()
        val hasGuestLogin = runCatching {
            composeRule.onNodeWithTag("guest_login_button").fetchSemanticsNode()
        }.isSuccess
        if (hasGuestLogin) {
            composeRule.onNodeWithTag("guest_login_button").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("start_free_game_button").performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun landscapeTable_arrangingTimer_doesNotOverlapAnyOpponentBadge() {
        enterFreeGameTable()

        val topBounds = composeRule.onNodeWithTag("seat_badge_top").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val leftBounds = composeRule.onNodeWithTag("seat_badge_left").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val rightBounds = composeRule.onNodeWithTag("seat_badge_right").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val timerBounds = composeRule.onNodeWithTag("arranging_timer").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Expected seat_badge_top (${topBounds.bottom}) to be above arranging_timer (${timerBounds.top})",
            topBounds.bottom <= timerBounds.top
        )
        assertTrue(
            "Expected seat_badge_left (${leftBounds.right}) to be left of arranging_timer (${timerBounds.left})",
            leftBounds.right <= timerBounds.left
        )
        assertTrue(
            "Expected arranging_timer (${timerBounds.right}) to be left of seat_badge_right (${rightBounds.left})",
            timerBounds.right <= rightBounds.left
        )
    }

    @Test
    fun landscapeTable_showdownTopCards_areElevatedAndDoNotOverlap() {
        enterFreeGameTable()

        composeRule.onNodeWithTag("game_ready_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3000L) {
            runCatching {
                composeRule.onNodeWithTag("showdown_hand_top").fetchSemanticsNode()
            }.isSuccess
        }
        composeRule.waitForIdle()

        val topBadge = composeRule.onNodeWithTag("seat_badge_top").fetchSemanticsNode().boundsInRoot
        val topHand = composeRule.onNodeWithTag("showdown_hand_top").fetchSemanticsNode().boundsInRoot
        val centerPill = composeRule.onNodeWithTag("showdown_center_pill").fetchSemanticsNode().boundsInRoot
        val bottomHand = composeRule.onNodeWithTag("showdown_hand_bottom").fetchSemanticsNode().boundsInRoot
        val leftHand = composeRule.onNodeWithTag("showdown_hand_left").fetchSemanticsNode().boundsInRoot
        val rightHand = composeRule.onNodeWithTag("showdown_hand_right").fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithTag("seat_badge_top").assertIsDisplayed()
        composeRule.onNodeWithTag("showdown_hand_top").assertIsDisplayed()
        composeRule.onNodeWithTag("showdown_center_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("showdown_hand_bottom").assertIsDisplayed()

        assertTrue(
            "Expected seat_badge_top (${topBadge.right}) to sit left of showdown_hand_top (${topHand.left})",
            topBadge.right <= topHand.left + 1f
        )
        assertTrue(
            "Expected showdown_hand_top (${topHand.bottom}) to be above showdown_center_pill (${centerPill.top})",
            topHand.bottom <= centerPill.top + 1f
        )
        assertTrue(
            "Expected showdown_center_pill (${centerPill.bottom}) to be above showdown_hand_bottom (${bottomHand.top})",
            centerPill.bottom <= bottomHand.top + 1f
        )
        assertTrue(
            "Expected showdown_hand_left (${leftHand.right}) to sit left of showdown_center_pill (${centerPill.left})",
            leftHand.right <= centerPill.left + 1f
        )
        assertTrue(
            "Expected showdown_center_pill (${centerPill.right}) to sit left of showdown_hand_right (${rightHand.left})",
            centerPill.right <= rightHand.left + 1f
        )
    }
}
