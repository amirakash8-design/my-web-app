package com.example.game

import kotlin.random.Random

object HazariEngine {

    val GROUP_RANGES = listOf(0..2, 3..5, 6..8, 9..12)

    fun createShuffledDeck(random: Random = Random.Default): List<PlayingCard> {
        val deck = mutableListOf<PlayingCard>()
        for (suit in Suit.entries) {
            for (rank in Rank.entries) {
                deck.add(
                    PlayingCard(
                        id = "${suit.name}_${rank.name}",
                        suit = suit,
                        rank = rank
                    )
                )
            }
        }
        deck.shuffle(random)
        return deck
    }

    fun dealHands(random: Random = Random.Default): List<List<PlayingCard>> {
        val deck = createShuffledDeck(random)
        return listOf(
            deck.subList(0, 13).toList(),
            deck.subList(13, 26).toList(),
            deck.subList(26, 39).toList(),
            deck.subList(39, 52).toList()
        )
    }

    /**
     * Evaluate a 3-card or 4-card Hazari hand.
     * For 4 cards, evaluates the best 3-card combo and appends the 4th card rank as kicker tie-breaker.
     */
    fun evaluateGroup(cards: List<PlayingCard>): EvaluatedHand {
        val totalPts = cards.sumOf { it.points }
        return when {
            cards.size == 3 -> evaluateThreeCards(cards, totalPts)
            cards.size == 4 -> evaluateFourCards(cards, totalPts)
            cards.isEmpty() -> EvaluatedHand(HandType.INDI, listOf(0), 0)
            else -> {
                val sorted = cards.map { it.rank.value }.sortedDescending()
                EvaluatedHand(HandType.INDI, sorted, totalPts)
            }
        }
    }

    private fun evaluateThreeCards(cards: List<PlayingCard>, totalPoints: Int): EvaluatedHand {
        val sortedVals = cards.map { it.rank.value }.sortedDescending()
        val isSameSuit = cards[0].suit == cards[1].suit && cards[1].suit == cards[2].suit
        val isTroy = sortedVals[0] == sortedVals[1] && sortedVals[1] == sortedVals[2]

        if (isTroy) {
            return EvaluatedHand(HandType.TROY, listOf(sortedVals[0]), totalPoints)
        }

        // Check Run (Straight): A-K-Q highest (14), K-Q-J (13)..4-3-2 (4), A-2-3 lowest (3)
        val runScore = getRunScore(sortedVals)
        if (runScore != null) {
            return if (isSameSuit) {
                EvaluatedHand(HandType.COLOR_RUN, listOf(runScore), totalPoints)
            } else {
                EvaluatedHand(HandType.RUN, listOf(runScore), totalPoints)
            }
        }

        if (isSameSuit) {
            return EvaluatedHand(HandType.COLOR, sortedVals, totalPoints)
        }

        // Pair
        if (sortedVals[0] == sortedVals[1]) {
            return EvaluatedHand(HandType.PAIR, listOf(sortedVals[0], sortedVals[2]), totalPoints)
        }
        if (sortedVals[1] == sortedVals[2]) {
            return EvaluatedHand(HandType.PAIR, listOf(sortedVals[1], sortedVals[0]), totalPoints)
        }

        // Indi (High Card)
        return EvaluatedHand(HandType.INDI, sortedVals, totalPoints)
    }

    private fun evaluateFourCards(cards: List<PlayingCard>, totalPoints: Int): EvaluatedHand {
        // Evaluate best 3-card subset + remaining 4th card as kicker
        var bestHand: EvaluatedHand? = null
        for (exclude in 0 until 4) {
            val three = cards.filterIndexed { i, _ -> i != exclude }
            val kicker = cards[exclude].rank.value
            val threeEval = evaluateThreeCards(three, totalPoints)
            val combined = EvaluatedHand(
                type = threeEval.type,
                tieBreakers = threeEval.tieBreakers + kicker,
                points = totalPoints
            )
            if (bestHand == null || combined > bestHand) {
                bestHand = combined
            }
        }
        return bestHand ?: EvaluatedHand(HandType.INDI, listOf(0), totalPoints)
    }

    /**
     * Returns sequence rank for descending 3 distinct card values, or null if not sequential.
     * A-K-Q = 14 (highest), K-Q-J = 13, ..., 4-3-2 = 4, A-2-3 = 3 (lowest).
     */
    private fun getRunScore(desc: List<Int>): Int? {
        if (desc.size != 3) return null
        val a = desc[0]
        val b = desc[1]
        val c = desc[2]
        // A-K-Q (highest)
        if (a == 14 && b == 13 && c == 12) return 14
        // A-2-3 (lowest, below 2-3-4)
        if (a == 14 && b == 3 && c == 2) return 3
        // Normal consecutive sequence
        if (a - b == 1 && b - c == 1) return a
        return null
    }

    /**
     * Checks whether the 3 primary groups follow descending Hazari order (G1 >= G2 >= G3).
     */
    fun isValidGroupOrder(cards: List<PlayingCard>): Boolean {
        if (cards.size < 13) return true
        val g1 = evaluateGroup(cards.subList(0, 3))
        val g2 = evaluateGroup(cards.subList(3, 6))
        val g3 = evaluateGroup(cards.subList(6, 9))
        return g1 >= g2 && g2 >= g3
    }

    /**
     * Returns which groups violate descending order (index 1 if G2 > G1, index 2 if G3 > G2).
     */
    fun getOrderWarnings(cards: List<PlayingCard>): Set<Int> {
        if (cards.size < 13) return emptySet()
        val warnings = mutableSetOf<Int>()
        val g1 = evaluateGroup(cards.subList(0, 3))
        val g2 = evaluateGroup(cards.subList(3, 6))
        val g3 = evaluateGroup(cards.subList(6, 9))
        if (g2 > g1) warnings.add(1)
        if (g3 > g2) warnings.add(2)
        return warnings
    }

    /**
     * Preserves the exact 4 groups the player arranged ([0..2], [3..5], [6..8], [9..12]),
     * automatically sorting the three 3-card groups from highest to lowest strength,
     * keeping the 4-card group as the 4th showdown group.
     */
    fun sortGroupsByStrengthDescending(cards: List<PlayingCard>): List<PlayingCard> {
        if (cards.size != 13) return cards
        val g1 = cards.subList(0, 3).toList()
        val g2 = cards.subList(3, 6).toList()
        val g3 = cards.subList(6, 9).toList()
        val g4 = cards.subList(9, 13).toList()

        val sortedThree = listOf(g1, g2, g3)
            .map { group -> group.sortedByDescending { it.rank.value } to evaluateGroup(group) }
            .sortedByDescending { it.second }
            .flatMap { it.first }

        return sortedThree + g4
    }

    /**
     * Preserves the player's matched groups whether arranged in a standard 4-set partition
     * ([3,3,3,4], [4,3,3,3], [3,3,4,3], [3,4,3,3]) or at offset positions in the 13-card row.
     * - When all 4 groups in a standard partition are already matched sets (Pair/Color/Run/Trio),
     *   uses that exact partition directly without running cross-boundary window searches.
     * - Otherwise evaluates all 35 disjoint placements of three contiguous 3-card windows.
     * - Orders the 4 sets strongest -> 2nd -> 3rd -> weakest (4-card set last) and ALWAYS puts
     *   the 4th group's 3 matching cards side-by-side first with the spare 4th card at the end.
     */
    fun sortContiguousGroupsByStrength(cards: List<PlayingCard>): List<PlayingCard> {
        if (cards.size != 13) return cards

        val standardPartitions = listOf(
            listOf(0..2, 3..5, 6..8) to listOf(9, 10, 11, 12),
            listOf(4..6, 7..9, 10..12) to listOf(0, 1, 2, 3),
            listOf(0..2, 3..5, 10..12) to listOf(6, 7, 8, 9),
            listOf(0..2, 7..9, 10..12) to listOf(3, 4, 5, 6)
        )

        var bestThreeRanges = standardPartitions[0].first
        var bestFourIndices = standardPartitions[0].second
        var foundFullStandard = false
        var bestStdScore = Long.MIN_VALUE

        for ((threeRanges, fourIndices) in standardPartitions) {
            val threeEvals = threeRanges.map { r ->
                val g = cards.subList(r.first, r.last + 1)
                evaluateThreeCards(g, g.sumOf { it.points })
            }
            val fourCards = fourIndices.map { cards[it] }
            val (bestFourThree, _) = splitBestThreeAndSpare(fourCards)
            val fourEval = evaluateThreeCards(bestFourThree, bestFourThree.sumOf { it.points })

            val allFourColors = threeEvals.all { it.type == HandType.COLOR } && fourEval.type == HandType.COLOR
            if (allFourColors) {
                val allFourSorted = (threeEvals + fourEval).sortedDescending()
                val alreadyWeakestBonus = if (fourEval == allFourSorted[3]) 1L else 0L
                val score = comboStrengthScore(allFourSorted[0], 1200L) +
                    comboStrengthScore(allFourSorted[1], 900L) +
                    comboStrengthScore(allFourSorted[2], 600L) +
                    comboStrengthScore(allFourSorted[3], 350L) +
                    alreadyWeakestBonus
                if (!foundFullStandard || score > bestStdScore) {
                    foundFullStandard = true
                    bestStdScore = score
                    bestThreeRanges = threeRanges
                    bestFourIndices = fourIndices
                }
            }
        }

        if (!foundFullStandard) {
            var bestScore = Long.MIN_VALUE
            for (a in 0..4) {
                for (b in (a + 3)..7) {
                    for (c in (b + 3)..10) {
                        val threeRanges = listOf(a..(a + 2), b..(b + 2), c..(c + 2))
                        val used = BooleanArray(13)
                        for (r in threeRanges) {
                            for (i in r) used[i] = true
                        }
                        val fourIndices = (0..12).filter { !used[it] }
                        val fourCards = fourIndices.map { cards[it] }

                        val threeEvals = threeRanges.map { r ->
                            val g = cards.subList(r.first, r.last + 1)
                            evaluateThreeCards(g, g.sumOf { it.points })
                        }
                        val (bestFourThree, _) = splitBestThreeAndSpare(fourCards)
                        val fourAsThreeEval = evaluateThreeCards(bestFourThree, bestFourThree.sumOf { it.points })

                        val allFourSorted = (threeEvals + fourAsThreeEval).sortedDescending()
                        val isStandardContiguous = if (fourIndices[3] - fourIndices[0] == 3) 2L else 0L
                        val alreadyWeakestBonus = if (fourAsThreeEval == allFourSorted[3]) 1L else 0L
                        val score = comboStrengthScore(allFourSorted[0], 1200L) +
                            comboStrengthScore(allFourSorted[1], 900L) +
                            comboStrengthScore(allFourSorted[2], 600L) +
                            comboStrengthScore(allFourSorted[3], 350L) +
                            isStandardContiguous +
                            alreadyWeakestBonus

                        if (score > bestScore) {
                            bestScore = score
                            bestThreeRanges = threeRanges
                            bestFourIndices = fourIndices
                        }
                    }
                }
            }
        }

        var threeGroups = bestThreeRanges
            .map { r ->
                val group = cards.subList(r.first, r.last + 1).toList()
                group.sortedByDescending { it.rank.value } to evaluateThreeCards(group, group.sumOf { it.points })
            }
            .sortedByDescending { it.second }
            .toMutableList()

        var fourGroup = orderFourCardsForDisplay(bestFourIndices.map { cards[it] })
        val seenFourKeys = mutableSetOf<Set<String>>()

        // Ensure showdown order is strictly strongest -> weakest (if the 4-card set's best
        // 3 cards beat the weakest 3-card set, swap its spare 4th card onto the weakest set,
        // keeping the 3 matching cards side-by-side first and the spare card 4th).
        while (seenFourKeys.add(fourGroup.map { it.id }.toSet())) {
            val (bestThreeFromFour, spareCard) = splitBestThreeAndSpare(fourGroup)
            val bestFourAsThreeEval = evaluateThreeCards(bestThreeFromFour, bestThreeFromFour.sumOf { it.points })
            val weakestEntry = threeGroups[2]
            if (bestFourAsThreeEval > weakestEntry.second) {
                val updatedFour = orderFourCardsForDisplay(weakestEntry.first + spareCard)
                threeGroups[2] = bestThreeFromFour to bestFourAsThreeEval
                threeGroups = threeGroups.sortedByDescending { it.second }.toMutableList()
                fourGroup = updatedFour
            } else {
                break
            }
        }

        return threeGroups.flatMap { it.first } + orderFourCardsForDisplay(fourGroup)
    }

    /**
     * Orders a 4-card group so its best 3 matching cards (Color, Run, Pair, Trio) ALWAYS sit
     * side-by-side first (descending by rank), with the odd/spare 4th card cleanly at the end.
     */
    fun orderFourCardsForDisplay(fourCards: List<PlayingCard>): List<PlayingCard> {
        if (fourCards.size != 4) return fourCards
        val (bestThree, spareCard) = splitBestThreeAndSpare(fourCards)
        return bestThree + spareCard
    }

    private fun splitBestThreeAndSpare(fourCards: List<PlayingCard>): Pair<List<PlayingCard>, PlayingCard> {
        var bestThree: List<PlayingCard> = fourCards.subList(0, 3)
        var bestSpare: PlayingCard = fourCards[3]
        var bestEval: EvaluatedHand? = null
        val totalPts = fourCards.sumOf { it.points }
        for (exclude in 0 until 4) {
            val three = fourCards.filterIndexed { i, _ -> i != exclude }
            val spare = fourCards[exclude]
            val threeEval = evaluateThreeCards(three, totalPts)
            val candidate = EvaluatedHand(
                type = threeEval.type,
                tieBreakers = threeEval.tieBreakers + spare.rank.value,
                points = totalPts
            )
            if (bestEval == null || candidate > bestEval) {
                bestEval = candidate
                bestThree = three.sortedByDescending { it.rank.value }
                bestSpare = spare
            }
        }
        return bestThree to bestSpare
    }

    /**
     * Evaluates a 13-card hand for showdown:
     * - If the player's manual [3][3][3][4] grouping already achieves optimal (or equal) strength,
     *   keeps those exact groups sorted strongest -> weakest (4-card set last).
     * - If stronger sets (Troy, Color Run, Run, Color, Pair) are split across invisible boundaries
     *   (e.g., after pressing Sort by suit, or placing a Troy inside the last 4 cards),
     *   automatically discovers and orders them strictly: TROY > COLOR_RUN > RUN > COLOR > PAIR > INDI.
     */
    fun autoOrderForShowdown(cards: List<PlayingCard>): List<PlayingCard> {
        if (cards.size != 13) return cards
        val manualSorted = sortGroupsByStrengthDescending(cards)
        val autoBest = autoArrange(cards, slightVariation = false)
        return if (arrangementScore(manualSorted) >= arrangementScore(autoBest)) {
            manualSorted
        } else {
            autoBest
        }
    }

    private fun arrangementScore(arranged: List<PlayingCard>): Long {
        if (arranged.size != 13) return Long.MIN_VALUE
        val g1 = evaluateGroup(arranged.subList(0, 3))
        val g2 = evaluateGroup(arranged.subList(3, 6))
        val g3 = evaluateGroup(arranged.subList(6, 9))
        val g4 = evaluateGroup(arranged.subList(9, 13))
        return comboStrengthScore(g1, 1200L) +
            comboStrengthScore(g2, 900L) +
            comboStrengthScore(g3, 600L) +
            comboStrengthScore(g4, 350L)
    }

    /**
     * Smart auto-arrange algorithm:
     * Finds the strongest balanced 3-3-3-4 layout (G1 >= G2 >= G3).
     */
    fun autoArrange(cards: List<PlayingCard>, slightVariation: Boolean = false): List<PlayingCard> {
        if (cards.size != 13) return cards

        // Generate all 3-card combos from 13 (286) and pick top candidates
        val topG1 = findTopThreeCombos(cards, limit = if (slightVariation) 6 else 8)

        var bestScore = Long.MIN_VALUE
        var bestArrangement = cards

        for ((g1Cards, g1Eval) in topG1) {
            val g1Ids = g1Cards.map { it.id }.toSet()
            val rem10 = cards.filter { it.id !in g1Ids }
            val topG2 = findTopThreeCombos(rem10, limit = if (slightVariation) 5 else 6)

            for ((g2Cards, g2Eval) in topG2) {
                val g2Ids = g2Cards.map { it.id }.toSet()
                val rem7 = rem10.filter { it.id !in g2Ids }
                val topG3 = findTopThreeCombos(rem7, limit = if (slightVariation) 3 else 4)

                for ((g3Cards, g3Eval) in topG3) {
                    val g3Ids = g3Cards.map { it.id }.toSet()
                    val g4Cards = rem7.filter { it.id !in g3Ids }
                    val g4Eval = evaluateGroup(g4Cards)

                    // Order top 3 groups descending by strength
                    val sortedThree = listOf(
                        g1Cards.sortedByDescending { it.rank.value } to g1Eval,
                        g2Cards.sortedByDescending { it.rank.value } to g2Eval,
                        g3Cards.sortedByDescending { it.rank.value } to g3Eval
                    ).sortedByDescending { it.second }

                    val orderedG4 = orderFourCardsForDisplay(g4Cards)

                    val score = comboStrengthScore(sortedThree[0].second, 1200L) +
                        comboStrengthScore(sortedThree[1].second, 900L) +
                        comboStrengthScore(sortedThree[2].second, 600L) +
                        comboStrengthScore(g4Eval, 350L)

                    val adjustedScore = if (slightVariation) score + Random.nextInt(-80, 81) else score
                    if (adjustedScore > bestScore) {
                        bestScore = adjustedScore
                        bestArrangement = sortedThree[0].first +
                            sortedThree[1].first +
                            sortedThree[2].first +
                            orderedG4
                    }
                }
            }
        }
        return bestArrangement
    }

    private fun comboStrengthScore(eval: EvaluatedHand, weight: Long): Long {
        val base = eval.type.priority.toLong() * 10000L
        val tb1 = eval.tieBreakers.getOrElse(0) { 0 }.toLong() * 300L
        val tb2 = eval.tieBreakers.getOrElse(1) { 0 }.toLong() * 20L
        val tb3 = eval.tieBreakers.getOrElse(2) { 0 }.toLong() * 1L
        return (base + tb1 + tb2 + tb3) * weight / 1000L
    }

    private fun findTopThreeCombos(
        pool: List<PlayingCard>,
        limit: Int
    ): List<Pair<List<PlayingCard>, EvaluatedHand>> {
        val results = mutableListOf<Pair<List<PlayingCard>, EvaluatedHand>>()
        val n = pool.size
        for (i in 0 until n - 2) {
            for (j in i + 1 until n - 1) {
                for (k in j + 1 until n) {
                    val trio = listOf(pool[i], pool[j], pool[k])
                    val eval = evaluateThreeCards(trio, trio.sumOf { it.points })
                    results.add(trio to eval)
                }
            }
        }
        results.sortByDescending { it.second }
        return results.take(limit)
    }

    /**
     * Resolves a single showdown group (0..3) across all 4 seats.
     * In Hazari, whoever led this throw plays first (offset 0). On an exact tie,
     * the player who plays later in clockwise turn order after the leader beats
     * the leader — so the same winner never keeps winning every tie automatically.
     */
    fun resolveGroupShowdown(
        groupIndex: Int,
        seats: List<PlayerSeat>,
        leadSeatIndex: Int = 0
    ): ShowdownResult {
        val hands = mutableMapOf<Int, List<PlayingCard>>()
        val evals = mutableMapOf<Int, EvaluatedHand>()
        var totalPoints = 0

        for (seat in seats) {
            val rawGroupCards = seat.getGroup(groupIndex)
            val displayCards = if (rawGroupCards.size == 4) orderFourCardsForDisplay(rawGroupCards) else rawGroupCards
            hands[seat.index] = displayCards
            val eval = evaluateGroup(displayCards)
            evals[seat.index] = eval
            totalPoints += eval.points
        }

        val normalizedLead = ((leadSeatIndex % 4) + 4) % 4
        val winner = seats.maxWith { a, b ->
            val ea = evals.getValue(a.index)
            val eb = evals.getValue(b.index)
            val cmp = ea.compareTo(eb)
            if (cmp != 0) {
                cmp
            } else {
                val offsetA = (a.index - normalizedLead + 4) % 4
                val offsetB = (b.index - normalizedLead + 4) % 4
                offsetA.compareTo(offsetB)
            }
        }

        return ShowdownResult(
            groupIndex = groupIndex,
            handsBySeat = hands,
            evalsBySeat = evals,
            winnerSeatIndex = winner.index,
            winningHand = evals.getValue(winner.index),
            totalTrickPoints = totalPoints
        )
    }

    /**
     * Format integer digits in standard English numerals (0-9)
     */
    fun toBengaliDigits(value: Int): String = value.toString()
}
