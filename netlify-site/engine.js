/* Hazari Pro — Pure JS port of HazariEngine.kt */
(function (global) {
  'use strict';

  const SUITS = [
    { id: 'SPADES', symbol: '♠', bn: 'Spades', red: false, order: 0 },
    { id: 'HEARTS', symbol: '♥', bn: 'Hearts', red: true, order: 1 },
    { id: 'CLUBS', symbol: '♣', bn: 'Clubs', red: false, order: 2 },
    { id: 'DIAMONDS', symbol: '♦', bn: 'Diamonds', red: true, order: 3 },
  ];

  const RANKS = [
    { id: 'TWO', label: '2', value: 2, points: 5 },
    { id: 'THREE', label: '3', value: 3, points: 5 },
    { id: 'FOUR', label: '4', value: 4, points: 5 },
    { id: 'FIVE', label: '5', value: 5, points: 5 },
    { id: 'SIX', label: '6', value: 6, points: 5 },
    { id: 'SEVEN', label: '7', value: 7, points: 5 },
    { id: 'EIGHT', label: '8', value: 8, points: 5 },
    { id: 'NINE', label: '9', value: 9, points: 5 },
    { id: 'TEN', label: '10', value: 10, points: 10 },
    { id: 'JACK', label: 'J', value: 11, points: 10 },
    { id: 'QUEEN', label: 'Q', value: 12, points: 10 },
    { id: 'KING', label: 'K', value: 13, points: 10 },
    { id: 'ACE', label: 'A', value: 14, points: 10 },
  ];

  const HAND_TYPES = {
    INDI: { name: 'INDI', priority: 1, bn: 'Indi' },
    PAIR: { name: 'PAIR', priority: 2, bn: 'Pair' },
    COLOR: { name: 'COLOR', priority: 3, bn: 'Color' },
    RUN: { name: 'RUN', priority: 4, bn: 'Run' },
    COLOR_RUN: { name: 'COLOR_RUN', priority: 5, bn: 'Color Run' },
    TROY: { name: 'TROY', priority: 6, bn: 'Troy' },
  };

  const GROUP_RANGES = [
    [0, 2],
    [3, 5],
    [6, 8],
    [9, 12],
  ];

  function toBengaliDigits(value) {
    return String(value);
  }

  function createShuffledDeck() {
    const deck = [];
    for (const suit of SUITS) {
      for (const rank of RANKS) {
        deck.push({
          id: `${suit.id}_${rank.id}`,
          suit: suit.id,
          suitSymbol: suit.symbol,
          suitOrder: suit.order,
          isRed: suit.red,
          rankId: rank.id,
          label: rank.label,
          value: rank.value,
          points: rank.points,
        });
      }
    }
    for (let i = deck.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [deck[i], deck[j]] = [deck[j], deck[i]];
    }
    return deck;
  }

  function dealHands() {
    const deck = createShuffledDeck();
    return [
      deck.slice(0, 13),
      deck.slice(13, 26),
      deck.slice(26, 39),
      deck.slice(39, 52),
    ];
  }

  function compareHands(a, b) {
    if (a.type.priority !== b.type.priority) {
      return a.type.priority - b.type.priority;
    }
    const maxLen = Math.max(a.tieBreakers.length, b.tieBreakers.length);
    for (let i = 0; i < maxLen; i++) {
      const va = a.tieBreakers[i] ?? 0;
      const vb = b.tieBreakers[i] ?? 0;
      if (va !== vb) return va - vb;
    }
    return 0;
  }

  function getRunScore(desc) {
    if (desc.length !== 3) return null;
    const [a, b, c] = desc;
    if (a === 14 && b === 13 && c === 12) return 14; // A-K-Q highest
    if (a === 14 && b === 3 && c === 2) return 3;    // A-2-3 lowest (below 2-3-4)
    if (a - b === 1 && b - c === 1) return a;
    return null;
  }

  function sumPoints(cards) {
    return cards.reduce((acc, c) => acc + c.points, 0);
  }

  function evaluateThreeCards(cards, totalPoints) {
    const sortedVals = cards.map((c) => c.value).sort((a, b) => b - a);
    const sameSuit = cards[0].suit === cards[1].suit && cards[1].suit === cards[2].suit;
    const isTroy = sortedVals[0] === sortedVals[1] && sortedVals[1] === sortedVals[2];

    if (isTroy) {
      return { type: HAND_TYPES.TROY, tieBreakers: [sortedVals[0]], points: totalPoints };
    }
    const runScore = getRunScore(sortedVals);
    if (runScore !== null) {
      return {
        type: sameSuit ? HAND_TYPES.COLOR_RUN : HAND_TYPES.RUN,
        tieBreakers: [runScore],
        points: totalPoints,
      };
    }
    if (sameSuit) {
      return { type: HAND_TYPES.COLOR, tieBreakers: sortedVals, points: totalPoints };
    }
    if (sortedVals[0] === sortedVals[1]) {
      return { type: HAND_TYPES.PAIR, tieBreakers: [sortedVals[0], sortedVals[2]], points: totalPoints };
    }
    if (sortedVals[1] === sortedVals[2]) {
      return { type: HAND_TYPES.PAIR, tieBreakers: [sortedVals[1], sortedVals[0]], points: totalPoints };
    }
    return { type: HAND_TYPES.INDI, tieBreakers: sortedVals, points: totalPoints };
  }

  function evaluateFourCards(cards, totalPoints) {
    let best = null;
    for (let exclude = 0; exclude < 4; exclude++) {
      const three = cards.filter((_, idx) => idx !== exclude);
      const kicker = cards[exclude].value;
      const threeEval = evaluateThreeCards(three, totalPoints);
      const combined = {
        type: threeEval.type,
        tieBreakers: [...threeEval.tieBreakers, kicker],
        points: totalPoints,
      };
      if (!best || compareHands(combined, best) > 0) {
        best = combined;
      }
    }
    return best || { type: HAND_TYPES.INDI, tieBreakers: [0], points: totalPoints };
  }

  function evaluateGroup(cards) {
    const pts = sumPoints(cards);
    if (cards.length === 3) return evaluateThreeCards(cards, pts);
    if (cards.length === 4) return evaluateFourCards(cards, pts);
    if (cards.length === 0) return { type: HAND_TYPES.INDI, tieBreakers: [0], points: 0 };
    return {
      type: HAND_TYPES.INDI,
      tieBreakers: cards.map((c) => c.value).sort((a, b) => b - a),
      points: pts,
    };
  }

  function comboStrengthScore(ev, weight) {
    const base = ev.type.priority * 10000;
    const tb1 = (ev.tieBreakers[0] ?? 0) * 300;
    const tb2 = (ev.tieBreakers[1] ?? 0) * 20;
    const tb3 = (ev.tieBreakers[2] ?? 0) * 1;
    return Math.trunc(((base + tb1 + tb2 + tb3) * weight) / 1000);
  }

  function splitBestThreeAndSpare(fourCards) {
    let bestThree = fourCards.slice(0, 3);
    let bestSpare = fourCards[3];
    let bestEval = null;
    const pts = sumPoints(fourCards);
    for (let exclude = 0; exclude < 4; exclude++) {
      const three = fourCards.filter((_, i) => i !== exclude);
      const spare = fourCards[exclude];
      const threeEval = evaluateThreeCards(three, pts);
      const candidate = {
        type: threeEval.type,
        tieBreakers: [...threeEval.tieBreakers, spare.value],
        points: pts,
      };
      if (!bestEval || compareHands(candidate, bestEval) > 0) {
        bestEval = candidate;
        bestThree = [...three].sort((a, b) => b.value - a.value);
        bestSpare = spare;
      }
    }
    return { bestThree, spareCard: bestSpare };
  }

  function orderFourCardsForDisplay(fourCards) {
    if (fourCards.length !== 4) return fourCards;
    const { bestThree, spareCard } = splitBestThreeAndSpare(fourCards);
    return [...bestThree, spareCard];
  }

  function sortContiguousGroupsByStrength(cards) {
    if (cards.length !== 13) return cards;

    const standardPartitions = [
      { three: [[0, 2], [3, 5], [6, 8]], four: [9, 10, 11, 12] },
      { three: [[4, 6], [7, 9], [10, 12]], four: [0, 1, 2, 3] },
      { three: [[0, 2], [3, 5], [10, 12]], four: [6, 7, 8, 9] },
      { three: [[0, 2], [7, 9], [10, 12]], four: [3, 4, 5, 6] },
    ];

    let bestThree = standardPartitions[0].three;
    let bestFour = standardPartitions[0].four;
    let foundFullStandard = false;
    let bestStdScore = -Infinity;

    for (const part of standardPartitions) {
      const threeEvals = part.three.map(([s, e]) => {
        const g = cards.slice(s, e + 1);
        return evaluateThreeCards(g, sumPoints(g));
      });
      const fourSlice = part.four.map((i) => cards[i]);
      const { bestThree: bestFourThree } = splitBestThreeAndSpare(fourSlice);
      const fourEval = evaluateThreeCards(bestFourThree, sumPoints(bestFourThree));
      const allFourColors =
        threeEvals.every((ev) => ev.type.priority === HAND_TYPES.COLOR.priority) &&
        fourEval.type.priority === HAND_TYPES.COLOR.priority;

      if (allFourColors) {
        const allSorted = [...threeEvals, fourEval].sort((x, y) => compareHands(y, x));
        const alreadyWeakestBonus = compareHands(fourEval, allSorted[3]) === 0 ? 1 : 0;
        const score =
          comboStrengthScore(allSorted[0], 2000) +
          comboStrengthScore(allSorted[1], 1000) +
          comboStrengthScore(allSorted[2], 500) +
          comboStrengthScore(allSorted[3], 250) +
          alreadyWeakestBonus;
        if (!foundFullStandard || score > bestStdScore) {
          foundFullStandard = true;
          bestStdScore = score;
          bestThree = part.three;
          bestFour = part.four;
        }
      }
    }

    if (!foundFullStandard) {
      let bestScore = -Infinity;
      for (let a = 0; a <= 4; a++) {
        for (let b = a + 3; b <= 7; b++) {
          for (let c = b + 3; c <= 10; c++) {
            const three = [[a, a + 2], [b, b + 2], [c, c + 2]];
            const used = new Array(13).fill(false);
            for (const [s, e] of three) {
              for (let i = s; i <= e; i++) used[i] = true;
            }
            const four = [];
            for (let i = 0; i < 13; i++) {
              if (!used[i]) four.push(i);
            }

            const threeEvals = three.map(([s, e]) => {
              const g = cards.slice(s, e + 1);
              return evaluateThreeCards(g, sumPoints(g));
            });
            const fourSlice = four.map((i) => cards[i]);
            const { bestThree: bestFourThree } = splitBestThreeAndSpare(fourSlice);
            const fourEval = evaluateThreeCards(bestFourThree, sumPoints(bestFourThree));

            const allSorted = [...threeEvals, fourEval].sort((x, y) => compareHands(y, x));
            const isStandardContiguous = four[3] - four[0] === 3 ? 2 : 0;
            const alreadyWeakestBonus = compareHands(fourEval, allSorted[3]) === 0 ? 1 : 0;
            const score =
              comboStrengthScore(allSorted[0], 2000) +
              comboStrengthScore(allSorted[1], 1000) +
              comboStrengthScore(allSorted[2], 500) +
              comboStrengthScore(allSorted[3], 250) +
              isStandardContiguous +
              alreadyWeakestBonus;

            if (score > bestScore) {
              bestScore = score;
              bestThree = three;
              bestFour = four;
            }
          }
        }
      }
    }

    let threeGroups = bestThree
      .map(([s, e]) => {
        const g = cards.slice(s, e + 1);
        return {
          cards: [...g].sort((a, b) => b.value - a.value),
          eval: evaluateThreeCards(g, sumPoints(g)),
        };
      })
      .sort((a, b) => compareHands(b.eval, a.eval));

    let fourGroup = orderFourCardsForDisplay(bestFour.map((i) => cards[i]));
    const seen = new Set();

    while (true) {
      const key = fourGroup.map((c) => c.id).sort().join('|');
      if (seen.has(key)) break;
      seen.add(key);

      const { bestThree: bestFourThree, spareCard } = splitBestThreeAndSpare(fourGroup);
      const bestFourEval = evaluateThreeCards(bestFourThree, sumPoints(bestFourThree));
      if (compareHands(bestFourEval, threeGroups[2].eval) > 0) {
        const updatedFour = orderFourCardsForDisplay([...threeGroups[2].cards, spareCard]);
        threeGroups[2] = { cards: bestFourThree, eval: bestFourEval };
        threeGroups.sort((a, b) => compareHands(b.eval, a.eval));
        fourGroup = updatedFour;
      } else {
        break;
      }
    }

    return [...threeGroups.flatMap((g) => g.cards), ...orderFourCardsForDisplay(fourGroup)];
  }

  function findTopThreeCombos(pool, limit) {
    const out = [];
    const n = pool.length;
    for (let i = 0; i < n - 2; i++) {
      for (let j = i + 1; j < n - 1; j++) {
        for (let k = j + 1; k < n; k++) {
          const trio = [pool[i], pool[j], pool[k]];
          out.push({ cards: trio, eval: evaluateThreeCards(trio, sumPoints(trio)) });
        }
      }
    }
    out.sort((a, b) => compareHands(b.eval, a.eval));
    return out.slice(0, limit);
  }

  function autoArrange(cards, slightVariation = false) {
    if (cards.length !== 13) return cards;
    const topG1 = findTopThreeCombos(cards, slightVariation ? 6 : 8);
    let bestScore = -Infinity;
    let bestArrangement = cards;

    for (const g1 of topG1) {
      const g1Ids = new Set(g1.cards.map((c) => c.id));
      const rem10 = cards.filter((c) => !g1Ids.has(c.id));
      const topG2 = findTopThreeCombos(rem10, slightVariation ? 5 : 6);

      for (const g2 of topG2) {
        const g2Ids = new Set(g2.cards.map((c) => c.id));
        const rem7 = rem10.filter((c) => !g2Ids.has(c.id));
        const topG3 = findTopThreeCombos(rem7, slightVariation ? 3 : 4);

        for (const g3 of topG3) {
          const g3Ids = new Set(g3.cards.map((c) => c.id));
          const g4Cards = rem7.filter((c) => !g3Ids.has(c.id));
          const g4Eval = evaluateGroup(g4Cards);

          const sortedThree = [
            { cards: [...g1.cards].sort((a, b) => b.value - a.value), eval: g1.eval },
            { cards: [...g2.cards].sort((a, b) => b.value - a.value), eval: g2.eval },
            { cards: [...g3.cards].sort((a, b) => b.value - a.value), eval: g3.eval },
          ].sort((a, b) => compareHands(b.eval, a.eval));

          const orderedG4 = orderFourCardsForDisplay(g4Cards);
          let score =
            comboStrengthScore(sortedThree[0].eval, 1200) +
            comboStrengthScore(sortedThree[1].eval, 900) +
            comboStrengthScore(sortedThree[2].eval, 600) +
            comboStrengthScore(g4Eval, 350);

          if (slightVariation) {
            score += Math.floor(Math.random() * 161) - 80;
          }
          if (score > bestScore) {
            bestScore = score;
            bestArrangement = [
              ...sortedThree[0].cards,
              ...sortedThree[1].cards,
              ...sortedThree[2].cards,
              ...orderedG4,
            ];
          }
        }
      }
    }
    return bestArrangement;
  }

  function getOrderWarnings(cards) {
    const warnings = new Set();
    if (cards.length < 13) return warnings;
    const g1 = evaluateGroup(cards.slice(0, 3));
    const g2 = evaluateGroup(cards.slice(3, 6));
    const g3 = evaluateGroup(cards.slice(6, 9));
    if (compareHands(g2, g1) > 0) warnings.add(1);
    if (compareHands(g3, g2) > 0) warnings.add(2);
    return warnings;
  }

  function sortBySuit(cards) {
    return [...cards].sort((a, b) => {
      if (a.suitOrder !== b.suitOrder) return a.suitOrder - b.suitOrder;
      return b.value - a.value;
    });
  }

  function resolveGroupShowdown(groupIndex, seats, leadSeatIndex = 0) {
    const [start, end] = GROUP_RANGES[groupIndex];
    const handsBySeat = {};
    const evalsBySeat = {};
    let totalTrickPoints = 0;

    for (const seat of seats) {
      const rawGroupCards = seat.cards.slice(start, end + 1);
      const groupCards = rawGroupCards.length === 4 ? orderFourCardsForDisplay(rawGroupCards) : rawGroupCards;
      handsBySeat[seat.index] = groupCards;
      const ev = evaluateGroup(groupCards);
      evalsBySeat[seat.index] = ev;
      totalTrickPoints += ev.points;
    }

    const normLead = ((leadSeatIndex % 4) + 4) % 4;
    let winner = seats[0];
    let winnerOffset = (winner.index - normLead + 4) % 4;
    for (let i = 1; i < seats.length; i++) {
      const cand = seats[i];
      const candOffset = (cand.index - normLead + 4) % 4;
      const cmp = compareHands(evalsBySeat[cand.index], evalsBySeat[winner.index]);
      if (cmp > 0 || (cmp === 0 && candOffset > winnerOffset)) {
        winner = cand;
        winnerOffset = candOffset;
      }
    }

    return {
      groupIndex,
      handsBySeat,
      evalsBySeat,
      winnerSeatIndex: winner.index,
      winningHand: evalsBySeat[winner.index],
      totalTrickPoints,
    };
  }

  global.HazariEngine = {
    GROUP_RANGES,
    HAND_TYPES,
    toBengaliDigits,
    createShuffledDeck,
    dealHands,
    evaluateGroup,
    compareHands,
    getOrderWarnings,
    sortContiguousGroupsByStrength,
    autoArrange,
    sortBySuit,
    resolveGroupShowdown,
  };
})(typeof window !== 'undefined' ? window : globalThis);
