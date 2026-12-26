package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.example.data.GameMode
import com.example.data.GamePhase
import com.example.data.HazariUiState
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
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

    @Test
    fun readyButton_preservesExactCardOrder_inFreeAndBettingModes() {
        val vm = ViewModelProvider(composeRule.activity)[HazariViewModel::class.java]
        // Deliberately place weak cards first and a strong Trio (A-A-A) in the last group
        // so auto-sorting by strength would definitely reorder them.
        val intentionalOrder = listOf(
            card(Suit.SPADES, Rank.TWO),
            card(Suit.HEARTS, Rank.THREE),
            card(Suit.CLUBS, Rank.FIVE),
            card(Suit.DIAMONDS, Rank.FOUR),
            card(Suit.SPADES, Rank.SIX),
            card(Suit.HEARTS, Rank.EIGHT),
            card(Suit.CLUBS, Rank.SEVEN),
            card(Suit.DIAMONDS, Rank.NINE),
            card(Suit.SPADES, Rank.TEN),
            card(Suit.SPADES, Rank.ACE),
            card(Suit.HEARTS, Rank.ACE),
            card(Suit.CLUBS, Rank.ACE),
            card(Suit.DIAMONDS, Rank.KING)
        )
        val expectedIds = intentionalOrder.map { it.id }

        for (mode in listOf(GameMode.FREE, GameMode.ONLINE_BET)) {
            composeRule.runOnUiThread {
                vm.startFreeGame()
                setUnarrangedHumanHand(vm, mode, intentionalOrder)
                vm.onPlayerReady(autoTriggered = false)
            }
            composeRule.waitForIdle()
            val afterIds = vm.uiState.value.humanSeat!!.cards.map { it.id }
            assertEquals("Card order must NOT be auto-sorted on READY in $mode", expectedIds, afterIds)
            assertEquals(GamePhase.SHOWDOWN, vm.uiState.value.phase)
            composeRule.runOnUiThread { vm.leaveGame() }
            composeRule.waitForIdle()
        }
    }
}
