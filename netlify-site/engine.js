/* Hazari Pro (হাজারী - ১০০০ প্রো) — Pure JS port of HazariEngine.kt */
(function (global) {
  'use strict';

  const SUITS = [
    { id: 'SPADES', symbol: '♠', bn: 'ইস্কাপন', red: false, order: 0 },
    { id: 'HEARTS', symbol: '♥', bn: 'হরতন', red: true, order: 1 },
    { id: 'CLUBS', symbol: '♣', bn: 'চিরিতন', red: false, order: 2 },
    { id: 'DIAMONDS', symbol: '♦', bn: 'রুইতন', red: true, order: 3 },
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
    INDI: { name: 'INDI', priority: 1, bn: 'ইন্ডি' },
    PAIR: { name: 'PAIR', priority: 2, bn: 'পেয়ার' },
    COLOR: { name: 'COLOR', priority: 3, bn: 'কালার' },
    RUN: { name: 'RUN', priority: 4, bn: 'রান' },
    COLOR_RUN: { name: 'COLOR_RUN', priority: 5, bn: 'কালার রান' },
    TROY: { name: 'TROY', priority: 6, bn: 'ত্রয়ী' },
  };

  const GROUP_RANGES = [
    [0, 2],
    [3, 5],
    [6, 8],
    [9, 12],
  ];

  function toBengaliDigits(value) {
    const map = ['০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯'];
    return String(value).replace(/\d/g, (d) => map[Number(d)]);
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
    if (a === 14 && b === 13 && c === 12) return 15; // A-K-Q highest
    if (a === 14 && b === 3 && c === 2) return 14;   // A-2-3 2nd highest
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

  function sortContiguousGroupsByStrength(cards) {
    if (cards.length !== 13) return cards;
    const partitions = [
      { three: [[0, 2], [3, 5], [6, 8]], four: [9, 12] },
      { three: [[4, 6], [7, 9], [10, 12]], four: [0, 3] },
      { three: [[0, 2], [3, 5], [10, 12]], four: [6, 9] },
      { three: [[0, 2], [7, 9], [10, 12]], four: [3, 6] },
    ];

    let bestScore = -Infinity;
    let bestPart = partitions[0];

    for (const part of partitions) {
      const threeEvals = part.three.map(([s, e]) => {
        const g = cards.slice(s, e + 1);
        return evaluateThreeCards(g, sumPoints(g));
      });
      const fourSlice = cards.slice(part.four[0], part.four[1] + 1);
      const { bestThree } = splitBestThreeAndSpare(fourSlice);
      const fourEval = evaluateThreeCards(bestThree, sumPoints(bestThree));

      const allSorted = [...threeEvals, fourEval].sort((a, b) => compareHands(b, a));
      const alreadyWeakestBonus = compareHands(fourEval, allSorted[3]) === 0 ? 1 : 0;
      const score =
        comboStrengthScore(allSorted[0], 2000) +
        comboStrengthScore(allSorted[1], 1000) +
        comboStrengthScore(allSorted[2], 500) +
        comboStrengthScore(allSorted[3], 250) +
        alreadyWeakestBonus;

      if (score > bestScore) {
        bestScore = score;
        bestPart = part;
      }
    }

    let threeGroups = bestPart.three
      .map(([s, e]) => {
        const g = cards.slice(s, e + 1);
        return {
          cards: [...g].sort((a, b) => b.value - a.value),
          eval: evaluateThreeCards(g, sumPoints(g)),
        };
      })
      .sort((a, b) => compareHands(b.eval, a.eval));

    let fourGroup = cards.slice(bestPart.four[0], bestPart.four[1] + 1);
    const seen = new Set();

    while (true) {
      const key = fourGroup.map((c) => c.id).sort().join('|');
      if (seen.has(key)) break;
      seen.add(key);

      const { bestThree, spareCard } = splitBestThreeAndSpare(fourGroup);
      const bestFourEval = evaluateThreeCards(bestThree, sumPoints(bestThree));
      if (compareHands(bestFourEval, threeGroups[2].eval) > 0) {
        const updatedFour = [...threeGroups[2].cards, spareCard].sort((a, b) => b.value - a.value);
        threeGroups[2] = { cards: bestThree, eval: bestFourEval };
        threeGroups.sort((a, b) => compareHands(b.eval, a.eval));
        fourGroup = updatedFour;
      } else {
        break;
      }
    }

    return [...threeGroups.flatMap((g) => g.cards), ...fourGroup];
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

          const orderedG4 = [...g4Cards].sort((a, b) => b.value - a.value);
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

  function resolveGroupShowdown(groupIndex, seats) {
    const [start, end] = GROUP_RANGES[groupIndex];
    const handsBySeat = {};
    const evalsBySeat = {};
    let totalTrickPoints = 0;

    for (const seat of seats) {
      const groupCards = seat.cards.slice(start, end + 1);
      handsBySeat[seat.index] = groupCards;
      const ev = evaluateGroup(groupCards);
      evalsBySeat[seat.index] = ev;
      totalTrickPoints += ev.points;
    }

    let winner = seats[0];
    for (let i = 1; i < seats.length; i++) {
      const cand = seats[i];
      const cmp = compareHands(evalsBySeat[cand.index], evalsBySeat[winner.index]);
      if (cmp > 0 || (cmp === 0 && cand.index < winner.index)) {
        winner = cand;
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
