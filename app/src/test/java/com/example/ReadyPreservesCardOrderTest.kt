package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.example.data.GameMode
import com.example.data.GamePhase
import com.example.data.HazariUiState
import com.example.game.HazariEngine
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
import com.example.viewmodel.HazariViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReadyPreservesCardOrderTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Suppress("UNCHECKED_CAST")
    private fun setUnarrangedHumanHand(vm: HazariViewModel, mode: GameMode, cards: List<PlayingCard>) {
        val field = HazariViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        val flow = field.get(vm) as MutableStateFlow<HazariUiState>
        val seats = flow.value.seats.map { seat ->
            if (seat.isHuman) seat.copy(cards = cards, isReady = false) else seat
        }
        flow.value = flow.value.copy(gameMode = mode, phase = GamePhase.ARRANGING, seats = seats)
    }

    private fun card(suit: Suit, rank: Rank) =
        PlayingCard(id = "${suit.name}_${rank.name}", suit = suit, rank = rank)

    private fun assertGroupsDescendingAndIntact(original: List<PlayingCard>, ordered: List<PlayingCard>, label: String) {
        assertEquals("$label: card count must remain 13", 13, ordered.size)
        assertEquals("$label: exact same 13 cards must remain", original.map { it.id }.toSet(), ordered.map { it.id }.toSet())
        val g1 = HazariEngine.evaluateGroup(ordered.subList(0, 3))
        val g2 = HazariEngine.evaluateGroup(ordered.subList(3, 6))
        val g3 = HazariEngine.evaluateGroup(ordered.subList(6, 9))
        val g4 = HazariEngine.evaluateGroup(ordered.subList(9, 13))
        assertTrue("$label: G1 ($g1) must be >= G2 ($g2)", g1 >= g2)
        assertTrue("$label: G2 ($g2) must be >= G3 ($g3)", g2 >= g3)
        assertTrue("$label: G3 ($g3) must be >= G4 ($g4)", g3 >= g4)
    }

    @Test
    fun readyButton_autoOrdersMatchedGroupsStrongestFirst_fromRightAndMiddle_inFreeAndBettingModes() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]

        // Case 1: Strongest Trio (A-A-A) placed on the RIGHT (indices 9..11), Color Run at 6..8, weak cards left
        val trioOnRight = listOf(
            card(Suit.SPADES, Rank.TWO),
            card(Suit.HEARTS, Rank.THREE),
            card(Suit.CLUBS, Rank.FIVE),
            card(Suit.DIAMONDS, Rank.FOUR),
            card(Suit.SPADES, Rank.SIX),
            card(Suit.HEARTS, Rank.EIGHT),
            card(Suit.SPADES, Rank.SEVEN),
            card(Suit.SPADES, Rank.EIGHT),
            card(Suit.SPADES, Rank.NINE),
            card(Suit.SPADES, Rank.ACE),
            card(Suit.HEARTS, Rank.ACE),
            card(Suit.CLUBS, Rank.ACE),
            card(Suit.DIAMONDS, Rank.KING)
        )

        // Case 2: Matched sets placed in the OFFSET MIDDLE with loose cards on BOTH ends
        val offsetMiddle = listOf(
            card(Suit.CLUBS, Rank.TWO),    // loose left
            card(Suit.DIAMONDS, Rank.FOUR), // loose left
            card(Suit.HEARTS, Rank.SIX),   // Color Run (6-7-8 Hearts) at 2..4
            card(Suit.HEARTS, Rank.SEVEN),
            card(Suit.HEARTS, Rank.EIGHT),
            card(Suit.SPADES, Rank.JACK),  // Pair of Jacks at 5..7
            card(Suit.CLUBS, Rank.JACK),
            card(Suit.DIAMONDS, Rank.THREE),
            card(Suit.SPADES, Rank.KING),  // Trio of Kings at 8..10
            card(Suit.HEARTS, Rank.KING),
            card(Suit.DIAMONDS, Rank.KING),
            card(Suit.SPADES, Rank.FIVE),  // loose right
            card(Suit.CLUBS, Rank.NINE)    // loose right
        )

        val expectedAces = setOf("SPADES_ACE", "HEARTS_ACE", "CLUBS_ACE")
        val expectedKings = setOf("SPADES_KING", "HEARTS_KING", "DIAMONDS_KING")
        val expectedSpadeRun = setOf("SPADES_SEVEN", "SPADES_EIGHT", "SPADES_NINE")
        val expectedHeartRun = setOf("HEARTS_SIX", "HEARTS_SEVEN", "HEARTS_EIGHT")

        for (mode in listOf(GameMode.FREE, GameMode.ONLINE_BET)) {
            composeRule.runOnUiThread {
                vm.startFreeGame()
                setUnarrangedHumanHand(vm, mode, trioOnRight)
                vm.onPlayerReady(autoTriggered = false)
            }
            composeRule.waitForIdle()
            val afterRight = vm.uiState.value.humanSeat!!.cards
            assertGroupsDescendingAndIntact(trioOnRight, afterRight, "Right-$mode")
            assertEquals("A-A-A trio on right must become Group 1", expectedAces, afterRight.subList(0, 3).map { it.id }.toSet())
            assertEquals("Spade Color Run must become Group 2", expectedSpadeRun, afterRight.subList(3, 6).map { it.id }.toSet())
            assertEquals(GamePhase.SHOWDOWN, vm.uiState.value.phase)
            composeRule.runOnUiThread { vm.leaveGame() }
            composeRule.waitForIdle()

            composeRule.runOnUiThread {
                vm.startFreeGame()
                setUnarrangedHumanHand(vm, mode, offsetMiddle)
                vm.onPlayerReady(autoTriggered = false)
            }
            composeRule.waitForIdle()
            val afterMiddle = vm.uiState.value.humanSeat!!.cards
            assertGroupsDescendingAndIntact(offsetMiddle, afterMiddle, "OffsetMiddle-$mode")
            assertEquals("K-K-K trio in offset middle must become Group 1", expectedKings, afterMiddle.subList(0, 3).map { it.id }.toSet())
            assertEquals("Heart Color Run in offset middle must become Group 2", expectedHeartRun, afterMiddle.subList(3, 6).map { it.id }.toSet())
            assertEquals(GamePhase.SHOWDOWN, vm.uiState.value.phase)
            composeRule.runOnUiThread { vm.leaveGame() }
            composeRule.waitForIdle()
        }
    }

    @Test
    fun fourColorSets_stayIntact_andFourthGroupShowsSameSuitCardsTogetherFirst() {
        // Arrange 4 Color sets in standard [3,3,3,4] even with matching ranks across boundaries (9♠, 9♥, 9♣!)
        val fourColors = listOf(
            card(Suit.SPADES, Rank.ACE),
            card(Suit.SPADES, Rank.TEN),
            card(Suit.SPADES, Rank.NINE),
            card(Suit.HEARTS, Rank.NINE),
            card(Suit.HEARTS, Rank.EIGHT),
            card(Suit.HEARTS, Rank.FIVE),
            card(Suit.CLUBS, Rank.NINE),
            card(Suit.CLUBS, Rank.SEVEN),
            card(Suit.CLUBS, Rank.THREE),
            card(Suit.DIAMONDS, Rank.JACK),
            card(Suit.DIAMONDS, Rank.SIX),
            card(Suit.DIAMONDS, Rank.FOUR),
            card(Suit.DIAMONDS, Rank.TWO)
        )

        val ordered = HazariEngine.sortContiguousGroupsByStrength(fourColors)
        assertEquals(13, ordered.size)
        // Group 1, 2, 3 must each remain pure single-suit Colors (boundary 9s must NOT be ripped into a Trio!)
        assertEquals(1, ordered.subList(0, 3).map { it.suit }.toSet().size)
        assertEquals(1, ordered.subList(3, 6).map { it.suit }.toSet().size)
        assertEquals(1, ordered.subList(6, 9).map { it.suit }.toSet().size)
        // Group 4 must have its 3 matching Clubs together FIRST, odd Diamond LAST
        val g4 = ordered.subList(9, 13)
        assertEquals(
            "First 3 cards of Group 4 must all share the same suit",
            1,
            g4.subList(0, 3).map { it.suit }.toSet().size
        )

        // Direct test: 2 Clubs, odd Diamond in MIDDLE, 1 Club at END -> must reorder to 3 Clubs FIRST, Diamond LAST
        val mixedFour = listOf(
            card(Suit.CLUBS, Rank.JACK),
            card(Suit.DIAMONDS, Rank.NINE),
            card(Suit.CLUBS, Rank.SEVEN),
            card(Suit.CLUBS, Rank.THREE)
        )
        val displayFour = HazariEngine.orderFourCardsForDisplay(mixedFour)
        assertEquals(listOf(Suit.CLUBS, Suit.CLUBS, Suit.CLUBS, Suit.DIAMONDS), displayFour.map { it.suit })
        assertEquals(listOf("CLUBS_JACK", "CLUBS_SEVEN", "CLUBS_THREE", "DIAMONDS_NINE"), displayFour.map { it.id })

        // Verify resolveGroupShowdown also returns Group 4 ordered with 3 matching cards FIRST, odd card LAST
        val seat = com.example.game.PlayerSeat(
            index = 0,
            name = "You",
            isHuman = true,
            cards = List(9) { i -> card(Suit.SPADES, Rank.TWO) .copy(id = "pad_$i") } + mixedFour,
            avatarInitial = "Y"
        )
        val res = HazariEngine.resolveGroupShowdown(groupIndex = 3, seats = listOf(seat), leadSeatIndex = 0)
        assertEquals(
            listOf(Suit.CLUBS, Suit.CLUBS, Suit.CLUBS, Suit.DIAMONDS),
            res.handsBySeat.getValue(0).map { it.suit }
        )
    }
}
