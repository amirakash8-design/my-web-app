package com.example.game

enum class Suit(val symbol: String, val isRed: Boolean, val bnName: String) {
    SPADES("♠", false, "ইস্কাপন"),
    HEARTS("♥", true, "হরতন"),
    DIAMONDS("♦", true, "রুইতন"),
    CLUBS("♣", false, "চিড়িতন")
}

enum class Rank(val value: Int, val label: String, val points: Int) {
    TWO(2, "2", 5),
    THREE(3, "3", 5),
    FOUR(4, "4", 5),
    FIVE(5, "5", 5),
    SIX(6, "6", 5),
    SEVEN(7, "7", 5),
    EIGHT(8, "8", 5),
    NINE(9, "9", 5),
    TEN(10, "10", 10),
    JACK(11, "J", 10),
    QUEEN(12, "Q", 10),
    KING(13, "K", 10),
    ACE(14, "A", 10)
}

data class PlayingCard(
    val id: String,
    val suit: Suit,
    val rank: Rank
) {
    val points: Int get() = rank.points
    val isRed: Boolean get() = suit.isRed
}

enum class HandType(val priority: Int, val bnLabel: String, val enLabel: String) {
    TROY(6, "ত্রয়ী", "Troy"),
    COLOR_RUN(5, "কালার রান", "Color Run"),
    RUN(4, "রান", "Run"),
    COLOR(3, "কালার", "Color"),
    PAIR(2, "পেয়ার", "Pair"),
    INDI(1, "ইন্ডি", "Indi")
}

data class EvaluatedHand(
    val type: HandType,
    val tieBreakers: List<Int>,
    val points: Int
) : Comparable<EvaluatedHand> {
    override fun compareTo(other: EvaluatedHand): Int {
        if (this.type.priority != other.type.priority) {
            return this.type.priority.compareTo(other.type.priority)
        }
        val len = minOf(this.tieBreakers.size, other.tieBreakers.size)
        for (i in 0 until len) {
            val cmp = this.tieBreakers[i].compareTo(other.tieBreakers[i])
            if (cmp != 0) return cmp
        }
        return this.tieBreakers.size.compareTo(other.tieBreakers.size)
    }
}

data class PlayerSeat(
    val index: Int,
    val name: String,
    val isHuman: Boolean,
    val cards: List<PlayingCard> = emptyList(),
    val isReady: Boolean = false,
    val totalScore: Int = 0,
    val roundPoints: Int = 0,
    val avatarInitial: String = "P"
) {
    /**
     * Hazari 4-group split:
     * Group 0 -> indices 0..2 (3 cards)
     * Group 1 -> indices 3..5 (3 cards)
     * Group 2 -> indices 6..8 (3 cards)
     * Group 3 -> indices 9..12 (4 cards)
     */
    fun getGroup(groupIndex: Int): List<PlayingCard> {
        if (cards.size < 13) return emptyList()
        return when (groupIndex) {
            0 -> cards.subList(0, 3)
            1 -> cards.subList(3, 6)
            2 -> cards.subList(6, 9)
            3 -> cards.subList(9, 13)
            else -> emptyList()
        }
    }
}

data class ShowdownResult(
    val groupIndex: Int,
    val handsBySeat: Map<Int, List<PlayingCard>>,
    val evalsBySeat: Map<Int, EvaluatedHand>,
    val winnerSeatIndex: Int,
    val winningHand: EvaluatedHand,
    val totalTrickPoints: Int
)
