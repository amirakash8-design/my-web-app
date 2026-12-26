package com.example

import com.example.game.HandType
import com.example.game.HazariEngine
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HazariEngineTest {

    private fun c(suit: Suit, rank: Rank) = PlayingCard("${suit.name}_${rank.name}", suit, rank)

    @Test
    fun deckAlwaysTotals360Points() {
        val hands = HazariEngine.dealHands()
        assertEquals(4, hands.size)
        hands.forEach { assertEquals(13, it.size) }
        val totalPoints = hands.flatten().sumOf { it.points }
        assertEquals(360, totalPoints)
    }

    @Test
    fun handRankingOrderIsAuthenticHazari() {
        val troy = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.ACE), c(Suit.CLUBS, Rank.ACE)))
        val colorRunAKQ = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.SPADES, Rank.KING), c(Suit.SPADES, Rank.QUEEN)))
        val colorRunA23 = HazariEngine.evaluateGroup(listOf(c(Suit.HEARTS, Rank.ACE), c(Suit.HEARTS, Rank.TWO), c(Suit.HEARTS, Rank.THREE)))
        val colorRunKQJ = HazariEngine.evaluateGroup(listOf(c(Suit.DIAMONDS, Rank.KING), c(Suit.DIAMONDS, Rank.QUEEN), c(Suit.DIAMONDS, Rank.JACK)))
        val run = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.TWO), c(Suit.CLUBS, Rank.THREE)))
        val color = HazariEngine.evaluateGroup(listOf(c(Suit.CLUBS, Rank.ACE), c(Suit.CLUBS, Rank.JACK), c(Suit.CLUBS, Rank.FIVE)))
        val pair = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.KING), c(Suit.HEARTS, Rank.KING), c(Suit.DIAMONDS, Rank.FOUR)))
        val indi = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.QUEEN), c(Suit.DIAMONDS, Rank.NINE)))

        assertEquals(HandType.TROY, troy.type)
        assertEquals(HandType.COLOR_RUN, colorRunAKQ.type)
        assertEquals(HandType.COLOR_RUN, colorRunA23.type)
        assertEquals(HandType.RUN, run.type)
        assertEquals(HandType.COLOR, color.type)
        assertEquals(HandType.PAIR, pair.type)
        assertEquals(HandType.INDI, indi.type)

        assertTrue(troy > colorRunAKQ)
        assertTrue(colorRunAKQ > colorRunKQJ)
        assertTrue(colorRunKQJ > colorRunA23)
        assertTrue(colorRunA23 > run)
        assertTrue(run > color)
        assertTrue(color > pair)
        assertTrue(pair > indi)
    }

    @Test
    fun runAndColorRunTreatA23AsLowest() {
        val colorRunAKQ = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.SPADES, Rank.KING), c(Suit.SPADES, Rank.QUEEN)))
        val colorRunKQJ = HazariEngine.evaluateGroup(listOf(c(Suit.HEARTS, Rank.KING), c(Suit.HEARTS, Rank.QUEEN), c(Suit.HEARTS, Rank.JACK)))
        val colorRun789 = HazariEngine.evaluateGroup(listOf(c(Suit.CLUBS, Rank.SEVEN), c(Suit.CLUBS, Rank.EIGHT), c(Suit.CLUBS, Rank.NINE)))
        val colorRun234 = HazariEngine.evaluateGroup(listOf(c(Suit.DIAMONDS, Rank.TWO), c(Suit.DIAMONDS, Rank.THREE), c(Suit.DIAMONDS, Rank.FOUR)))
        val colorRunA23 = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.SPADES, Rank.TWO), c(Suit.SPADES, Rank.THREE)))

        assertTrue(colorRunAKQ > colorRunKQJ)
        assertTrue(colorRunKQJ > colorRun789)
        assertTrue(colorRun789 > colorRun234)
        assertTrue(colorRun234 > colorRunA23)

        val runAKQ = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.KING), c(Suit.CLUBS, Rank.QUEEN)))
        val runKQJ = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.KING), c(Suit.HEARTS, Rank.QUEEN), c(Suit.DIAMONDS, Rank.JACK)))
        val run789 = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.SEVEN), c(Suit.HEARTS, Rank.EIGHT), c(Suit.CLUBS, Rank.NINE)))
        val run234 = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.TWO), c(Suit.HEARTS, Rank.THREE), c(Suit.DIAMONDS, Rank.FOUR)))
        val runA23 = HazariEngine.evaluateGroup(listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.TWO), c(Suit.CLUBS, Rank.THREE)))

        assertTrue(runAKQ > runKQJ)
        assertTrue(runKQJ > run789)
        assertTrue(run789 > run234)
        assertTrue(run234 > runA23)
        // Color Run A-2-3 still beats any mixed-suit Run
        assertTrue(colorRunA23 > runAKQ)
    }

    @Test
    fun autoArrangeProduces13UniqueCardsInDescendingOrder() {
        val hands = HazariEngine.dealHands()
        hands.forEach { hand ->
            val arranged = HazariEngine.autoArrange(hand)
            assertEquals(13, arranged.size)
            assertEquals(hand.map { it.id }.toSet(), arranged.map { it.id }.toSet())
            assertTrue(HazariEngine.isValidGroupOrder(arranged))
        }
    }

    @Test
    fun sortGroupsByStrengthDescendingOrdersTopThreeAndKeepsFourthLast() {
        // Group 1 (weak indi), Group 2 (pair), Group 3 (troy), Group 4 (4 cards)
        val g1Indi = listOf(c(Suit.SPADES, Rank.TWO), c(Suit.HEARTS, Rank.FIVE), c(Suit.CLUBS, Rank.EIGHT))
        val g2Pair = listOf(c(Suit.SPADES, Rank.KING), c(Suit.HEARTS, Rank.KING), c(Suit.DIAMONDS, Rank.FOUR))
        val g3Troy = listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.ACE), c(Suit.CLUBS, Rank.ACE))
        val g4Four = listOf(
            c(Suit.DIAMONDS, Rank.THREE),
            c(Suit.CLUBS, Rank.SIX),
            c(Suit.HEARTS, Rank.NINE),
            c(Suit.SPADES, Rank.JACK)
        )

        val sorted = HazariEngine.sortGroupsByStrengthDescending(g1Indi + g2Pair + g3Troy + g4Four)
        assertEquals(13, sorted.size)
        // Strongest (troy) shown 1st, 2nd (pair) shown 2nd, weakest (indi) shown 3rd, 4-card group shown 4th
        assertEquals(HandType.TROY, HazariEngine.evaluateGroup(sorted.subList(0, 3)).type)
        assertEquals(HandType.PAIR, HazariEngine.evaluateGroup(sorted.subList(3, 6)).type)
        assertEquals(HandType.INDI, HazariEngine.evaluateGroup(sorted.subList(6, 9)).type)
        assertEquals(g4Four.map { it.id }, sorted.subList(9, 13).map { it.id })
    }

    @Test
    fun autoOrderForShowdownFindsTroyRunAndPairEvenWhenSortedBySuit() {
        // Contains Troy (A-A-A), Color Run (Q-J-10 of Hearts), Run (7-6-5 mixed), Pair (K-K) + 2 low cards
        val ungrouped = listOf(
            c(Suit.SPADES, Rank.ACE),
            c(Suit.SPADES, Rank.KING),
            c(Suit.SPADES, Rank.SEVEN),
            c(Suit.HEARTS, Rank.ACE),
            c(Suit.HEARTS, Rank.QUEEN),
            c(Suit.HEARTS, Rank.JACK),
            c(Suit.HEARTS, Rank.TEN),
            c(Suit.CLUBS, Rank.ACE),
            c(Suit.CLUBS, Rank.SIX),
            c(Suit.CLUBS, Rank.TWO),
            c(Suit.DIAMONDS, Rank.KING),
            c(Suit.DIAMONDS, Rank.FIVE),
            c(Suit.DIAMONDS, Rank.THREE)
        )

        val ordered = HazariEngine.autoOrderForShowdown(ungrouped)
        assertEquals(13, ordered.size)
        assertEquals(HandType.TROY, HazariEngine.evaluateGroup(ordered.subList(0, 3)).type)
        assertEquals(HandType.COLOR_RUN, HazariEngine.evaluateGroup(ordered.subList(3, 6)).type)
        assertEquals(HandType.RUN, HazariEngine.evaluateGroup(ordered.subList(6, 9)).type)
        assertEquals(HandType.PAIR, HazariEngine.evaluateGroup(ordered.subList(9, 13)).type)
    }

    @Test
    fun sortContiguousGroupsByStrengthRespectsRightSideArrangement() {
        // Player arranged from the RIGHT: [4 loose cards] [Pair] [Run] [Troy]
        val fourLeft = listOf(
            c(Suit.CLUBS, Rank.TWO),
            c(Suit.DIAMONDS, Rank.FOUR),
            c(Suit.SPADES, Rank.SEVEN),
            c(Suit.HEARTS, Rank.NINE)
        )
        val pair = listOf(c(Suit.SPADES, Rank.KING), c(Suit.HEARTS, Rank.KING), c(Suit.DIAMONDS, Rank.THREE))
        val run = listOf(c(Suit.CLUBS, Rank.FIVE), c(Suit.DIAMONDS, Rank.SIX), c(Suit.SPADES, Rank.SEVEN))
        val troy = listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.ACE), c(Suit.CLUBS, Rank.ACE))

        val ordered = HazariEngine.sortContiguousGroupsByStrength(fourLeft + pair + run + troy)
        assertEquals(HandType.TROY, HazariEngine.evaluateGroup(ordered.subList(0, 3)).type)
        assertEquals(HandType.RUN, HazariEngine.evaluateGroup(ordered.subList(3, 6)).type)
        assertEquals(HandType.PAIR, HazariEngine.evaluateGroup(ordered.subList(6, 9)).type)
        assertEquals(fourLeft.map { it.id }, ordered.subList(9, 13).map { it.id })
    }

    @Test
    fun sortContiguousGroupsByStrengthRespectsMiddleFourCardGroup() {
        // Player put 4-card set in the middle: [Pair] [4 loose] [Troy] [Run]
        val pair = listOf(c(Suit.SPADES, Rank.QUEEN), c(Suit.HEARTS, Rank.QUEEN), c(Suit.DIAMONDS, Rank.TWO))
        val fourMid = listOf(
            c(Suit.CLUBS, Rank.TWO),
            c(Suit.DIAMONDS, Rank.FOUR),
            c(Suit.SPADES, Rank.EIGHT),
            c(Suit.HEARTS, Rank.TEN)
        )
        val troy = listOf(c(Suit.SPADES, Rank.JACK), c(Suit.HEARTS, Rank.JACK), c(Suit.CLUBS, Rank.JACK))
        val run = listOf(c(Suit.CLUBS, Rank.FIVE), c(Suit.DIAMONDS, Rank.SIX), c(Suit.HEARTS, Rank.SEVEN))

        val ordered = HazariEngine.sortContiguousGroupsByStrength(pair + fourMid + troy + run)
        assertEquals(HandType.TROY, HazariEngine.evaluateGroup(ordered.subList(0, 3)).type)
        assertEquals(HandType.RUN, HazariEngine.evaluateGroup(ordered.subList(3, 6)).type)
        assertEquals(HandType.PAIR, HazariEngine.evaluateGroup(ordered.subList(6, 9)).type)
        assertEquals(fourMid.map { it.id }, ordered.subList(9, 13).map { it.id })
    }

    @Test
    fun sortContiguousGroupsByStrengthPlaysBiggerFourCardColorBeforeSmallerThreeCardColor() {
        val troy = listOf(c(Suit.SPADES, Rank.QUEEN), c(Suit.HEARTS, Rank.QUEEN), c(Suit.CLUBS, Rank.QUEEN))
        val run = listOf(c(Suit.SPADES, Rank.FIVE), c(Suit.HEARTS, Rank.SIX), c(Suit.DIAMONDS, Rank.SEVEN))
        val smallColor = listOf(c(Suit.HEARTS, Rank.JACK), c(Suit.HEARTS, Rank.EIGHT), c(Suit.HEARTS, Rank.FOUR))
        val bigColorFour = listOf(
            c(Suit.CLUBS, Rank.ACE),
            c(Suit.CLUBS, Rank.KING),
            c(Suit.CLUBS, Rank.NINE),
            c(Suit.CLUBS, Rank.TWO)
        )

        val ordered = HazariEngine.sortContiguousGroupsByStrength(troy + run + smallColor + bigColorFour)
        val g3Eval = HazariEngine.evaluateGroup(ordered.subList(6, 9))
        val g4Eval = HazariEngine.evaluateGroup(ordered.subList(9, 13))

        assertEquals(HandType.TROY, HazariEngine.evaluateGroup(ordered.subList(0, 3)).type)
        assertEquals(HandType.RUN, HazariEngine.evaluateGroup(ordered.subList(3, 6)).type)
        assertEquals(HandType.COLOR, g3Eval.type)
        assertEquals(HandType.COLOR, g4Eval.type)
        assertEquals(listOf(Rank.ACE.value, Rank.KING.value, Rank.NINE.value), g3Eval.tieBreakers)
        assertEquals(listOf(Rank.JACK.value, Rank.EIGHT.value, Rank.FOUR.value), g4Eval.tieBreakers.take(3))
        assertEquals(13, ordered.map { it.id }.toSet().size)
    }

    @Test
    fun sortContiguousGroupsByStrengthHandlesSameTopTwoRanksColorTieBreak() {
        val troy = listOf(c(Suit.SPADES, Rank.TEN), c(Suit.HEARTS, Rank.TEN), c(Suit.CLUBS, Rank.TEN))
        val run = listOf(c(Suit.DIAMONDS, Rank.THREE), c(Suit.SPADES, Rank.FOUR), c(Suit.CLUBS, Rank.FIVE))
        val colorAK5 = listOf(c(Suit.HEARTS, Rank.ACE), c(Suit.HEARTS, Rank.KING), c(Suit.HEARTS, Rank.FIVE))
        val colorAK9WithLoose = listOf(
            c(Suit.SPADES, Rank.ACE),
            c(Suit.SPADES, Rank.KING),
            c(Suit.SPADES, Rank.NINE),
            c(Suit.CLUBS, Rank.TWO)
        )

        val ordered = HazariEngine.sortContiguousGroupsByStrength(troy + run + colorAK5 + colorAK9WithLoose)
        val g3Eval = HazariEngine.evaluateGroup(ordered.subList(6, 9))
        val g4Eval = HazariEngine.evaluateGroup(ordered.subList(9, 13))

        assertEquals(HandType.COLOR, g3Eval.type)
        assertEquals(HandType.COLOR, g4Eval.type)
        assertEquals(listOf(14, 13, 9), g3Eval.tieBreakers)
        assertEquals(listOf(14, 13, 5), g4Eval.tieBreakers.take(3))
        assertEquals(13, ordered.map { it.id }.toSet().size)
    }

    @Test
    fun sortContiguousGroupsByStrengthPromotesBigFourCardColorFromLeft() {
        val bigColorFour = listOf(
            c(Suit.SPADES, Rank.ACE),
            c(Suit.SPADES, Rank.KING),
            c(Suit.SPADES, Rank.NINE),
            c(Suit.SPADES, Rank.TWO)
        )
        val smallColor = listOf(c(Suit.DIAMONDS, Rank.TEN), c(Suit.DIAMONDS, Rank.SEVEN), c(Suit.DIAMONDS, Rank.THREE))
        val pair = listOf(c(Suit.CLUBS, Rank.JACK), c(Suit.HEARTS, Rank.JACK), c(Suit.SPADES, Rank.FOUR))
        val indi = listOf(c(Suit.CLUBS, Rank.QUEEN), c(Suit.HEARTS, Rank.EIGHT), c(Suit.DIAMONDS, Rank.FIVE))

        val ordered = HazariEngine.sortContiguousGroupsByStrength(bigColorFour + smallColor + pair + indi)
        val g1Eval = HazariEngine.evaluateGroup(ordered.subList(0, 3))
        val g2Eval = HazariEngine.evaluateGroup(ordered.subList(3, 6))
        val g3Eval = HazariEngine.evaluateGroup(ordered.subList(6, 9))
        val g4Eval = HazariEngine.evaluateGroup(ordered.subList(9, 13))

        assertEquals(HandType.COLOR, g1Eval.type)
        assertEquals(listOf(14, 13, 9), g1Eval.tieBreakers)
        assertEquals(HandType.COLOR, g2Eval.type)
        assertEquals(listOf(10, 7, 3), g2Eval.tieBreakers)
        assertEquals(HandType.PAIR, g3Eval.type)
        assertEquals(HandType.INDI, g4Eval.type)
        assertEquals(13, ordered.map { it.id }.toSet().size)
    }

    @Test
    fun sortContiguousGroupsByStrengthOrdersTwoColorsWithLooseCardBetweenThem() {
        val troy = listOf(c(Suit.SPADES, Rank.EIGHT), c(Suit.HEARTS, Rank.EIGHT), c(Suit.CLUBS, Rank.EIGHT))
        val run = listOf(c(Suit.DIAMONDS, Rank.THREE), c(Suit.CLUBS, Rank.FOUR), c(Suit.SPADES, Rank.FIVE))
        val smallColor = listOf(c(Suit.HEARTS, Rank.JACK), c(Suit.HEARTS, Rank.NINE), c(Suit.HEARTS, Rank.TWO))
        val loose = listOf(c(Suit.DIAMONDS, Rank.SIX))
        val bigColor = listOf(c(Suit.CLUBS, Rank.ACE), c(Suit.CLUBS, Rank.QUEEN), c(Suit.CLUBS, Rank.TEN))

        val ordered = HazariEngine.sortContiguousGroupsByStrength(troy + run + smallColor + loose + bigColor)
        val g3Eval = HazariEngine.evaluateGroup(ordered.subList(6, 9))
        val g4Eval = HazariEngine.evaluateGroup(ordered.subList(9, 13))

        assertEquals(HandType.COLOR, g3Eval.type)
        assertEquals(listOf(14, 12, 10), g3Eval.tieBreakers)
        assertEquals(HandType.COLOR, g4Eval.type)
        assertEquals(listOf(11, 9, 2), g4Eval.tieBreakers.take(3))
        assertEquals(13, ordered.map { it.id }.toSet().size)
    }
}
