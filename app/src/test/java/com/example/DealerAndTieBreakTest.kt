package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppScreen
import com.example.data.GamePhase
import com.example.data.HazariUiState
import com.example.data.ProRoom
import com.example.game.HazariEngine
import com.example.game.PlayerSeat
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
import com.example.viewmodel.HazariViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DealerAndTieBreakTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun c(suit: Suit, rank: Rank, idSuffix: String = "") =
        PlayingCard(id = "${suit.name}_${rank.name}$idSuffix", suit = suit, rank = rank)

    private fun makeHandWithRun(runCards: List<PlayingCard>, prefix: String): List<PlayingCard> =
        runCards + List(10) { i -> c(Suit.CLUBS, Rank.TWO, "_${prefix}_$i") }

    @Test
    fun exactTie_goesToOtherPlayerAfterLead_andAlternatesBack() {
        val runA = listOf(c(Suit.SPADES, Rank.SEVEN, "a"), c(Suit.HEARTS, Rank.EIGHT, "a"), c(Suit.CLUBS, Rank.NINE, "a"))
        val runB = listOf(c(Suit.DIAMONDS, Rank.SEVEN, "b"), c(Suit.CLUBS, Rank.EIGHT, "b"), c(Suit.HEARTS, Rank.NINE, "b"))
        val weak1 = listOf(c(Suit.SPADES, Rank.TWO, "w1"), c(Suit.HEARTS, Rank.THREE, "w1"), c(Suit.DIAMONDS, Rank.FIVE, "w1"))
        val weak3 = listOf(c(Suit.CLUBS, Rank.TWO, "w3"), c(Suit.DIAMONDS, Rank.THREE, "w3"), c(Suit.SPADES, Rank.FIVE, "w3"))

        val seats = listOf(
            PlayerSeat(index = 0, name = "You", isHuman = true, cards = makeHandWithRun(runA, "s0"), avatarInitial = "Y"),
            PlayerSeat(index = 1, name = "Safi", isHuman = false, cards = makeHandWithRun(weak1, "s1"), avatarInitial = "S"),
            PlayerSeat(index = 2, name = "Nisha", isHuman = false, cards = makeHandWithRun(runB, "s2"), avatarInitial = "N"),
            PlayerSeat(index = 3, name = "Rakib", isHuman = false, cards = makeHandWithRun(weak3, "s3"), avatarInitial = "R")
        )

        // When Seat 0 led (won previous throw), exact tie 7-8-9 vs 7-8-9 MUST go to Seat 2 (NOT Seat 0)
        val whenSeat0Led = HazariEngine.resolveGroupShowdown(groupIndex = 0, seats = seats, leadSeatIndex = 0)
        assertNotEquals("Previous winner / leader (Seat 0) must not keep winning an exact tie", 0, whenSeat0Led.winnerSeatIndex)
        assertEquals(2, whenSeat0Led.winnerSeatIndex)

        // Next throw: now Seat 2 leads; if Seat 2 and Seat 0 tie again, Seat 0 MUST win it back
        val whenSeat2Led = HazariEngine.resolveGroupShowdown(groupIndex = 0, seats = seats, leadSeatIndex = 2)
        assertEquals(0, whenSeat2Led.winnerSeatIndex)
    }

    @Test
    fun dealerBadge_isDisplayed_andRotatesAcrossLocalAndOnlineRounds() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        composeRule.runOnUiThread { vm.startFreeGame() }
        composeRule.waitForIdle()

        assertEquals(AppScreen.GAME, vm.uiState.value.screen)
        assertEquals(0, vm.uiState.value.dealerSeatIndex)
        composeRule.onNodeWithTag("dealer_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("D", useUnmergedTree = true).assertIsDisplayed()

        // Advance to round 2 -> dealer rotates to Seat 1
        val dealMethod = HazariViewModel::class.java.getDeclaredMethod(
            "dealNewRound",
            Int::class.javaPrimitiveType,
            List::class.java
        )
        dealMethod.isAccessible = true
        composeRule.runOnUiThread {
            dealMethod.invoke(vm, 2, vm.uiState.value.seats)
        }
        composeRule.waitForIdle()
        assertEquals(1, vm.uiState.value.dealerSeatIndex)
        assertEquals(GamePhase.ARRANGING, vm.uiState.value.phase)
        composeRule.onNodeWithTag("dealer_badge", useUnmergedTree = true).assertIsDisplayed()

        // Online canonical dealer check: for Round 2 with playerUids=[u0, u1, u2, u3], u1 is dealer
        // On u2's phone, orderedUids=[u2, u3, u0, u1], so u1 is local seat 3!
        val snapshotMethod = HazariViewModel::class.java.getDeclaredMethod(
            "handleProRoomSnapshot",
            ProRoom::class.java,
            String::class.java
        )
        snapshotMethod.isAccessible = true
        val fullDeck = (0 until 52).map { "SPADES_TWO" }
        val roomRound2 = ProRoom(
            id = "online_d_test",
            hostUid = "u0",
            status = "playing",
            roundNumber = 2L,
            playerUids = listOf("u0", "u1", "u2", "u3"),
            playerNames = mapOf("u0" to "P0", "u1" to "P1", "u2" to "P2", "u3" to "P3"),
            playerInitials = mapOf("u0" to "0", "u1" to "1", "u2" to "2", "u3" to "3"),
            dealtDeck = fullDeck
        )
        composeRule.runOnUiThread {
            snapshotMethod.invoke(vm, roomRound2, "u2")
        }
        composeRule.waitForIdle()
        assertEquals("Dealer u1 must map to local seat 3 on u2's phone", 3, vm.uiState.value.dealerSeatIndex)
    }
}
