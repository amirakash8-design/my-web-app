/* Hazari Pro (হাজারী - ১০০০ প্রো) — Browser UI & State Controller */
(function () {
  'use strict';

  const E = window.HazariEngine;
  const STORAGE_KEY = 'hazari_pro_web_v1';

  const DEFAULT_ADMIN = {
    usdtWalletAddress: '0x742d35Cc6634C0532925a3b844Bc454e4438f44e',
    bdtPaymentNumber: '01700-000000',
    adminPin: '1234',
  };

  function escapeHtml(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  // Web Audio API subtle game sounds
  const Sound = {
    ctx: null,
    enabled: true,
    tone(freq, dur, type = 'sine', vol = 0.08) {
      if (!this.enabled) return;
      try {
        if (!this.ctx) {
          const AC = window.AudioContext || window.webkitAudioContext;
          if (!AC) return;
          this.ctx = new AC();
        }
        const osc = this.ctx.createOscillator();
        const gain = this.ctx.createGain();
        osc.type = type;
        osc.frequency.value = freq;
        gain.gain.value = vol;
        osc.connect(gain);
        gain.connect(this.ctx.destination);
        osc.start();
        gain.gain.exponentialRampToValueAtTime(0.0001, this.ctx.currentTime + dur);
        osc.stop(this.ctx.currentTime + dur + 0.02);
      } catch (_) {}
    },
    tap() { this.tone(520, 0.05, 'triangle', 0.06); },
    swap() { this.tone(640, 0.06, 'sine', 0.07); },
    ready() { this.tone(720, 0.11, 'triangle', 0.09); setTimeout(() => this.tone(920, 0.14, 'triangle', 0.08), 80); },
    win() { this.tone(587, 0.12, 'triangle', 0.09); setTimeout(() => this.tone(880, 0.22, 'triangle', 0.09), 110); },
    champion() { [523, 659, 784, 1046].forEach((f, i) => setTimeout(() => this.tone(f, 0.24, 'triangle', 0.1), i * 110)); },
  };

  function loadStore() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) throw new Error('empty');
      const parsed = JSON.parse(raw);
      return {
        user: parsed.user || null,
        wallet: parsed.wallet || { usdt: 25.0, bdt: 500.0 },
        soundEnabled: parsed.soundEnabled !== false,
        adminSettings: { ...DEFAULT_ADMIN, ...(parsed.adminSettings || {}) },
        deposits: Array.isArray(parsed.deposits) ? parsed.deposits : [],
      };
    } catch (_) {
      return {
        user: null,
        wallet: { usdt: 25.0, bdt: 500.0 },
        soundEnabled: true,
        adminSettings: { ...DEFAULT_ADMIN },
        deposits: [],
      };
    }
  }

  function saveStore() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({
        user: state.user,
        wallet: state.wallet,
        soundEnabled: state.soundEnabled,
        adminSettings: state.adminSettings,
        deposits: state.deposits,
      }));
    } catch (_) {}
  }

  const saved = loadStore();
  Sound.enabled = saved.soundEnabled;

  const state = {
    user: saved.user,
    wallet: saved.wallet,
    soundEnabled: saved.soundEnabled,
    adminSettings: saved.adminSettings,
    deposits: saved.deposits,
    screen: saved.user ? 'LOBBY' : 'LOGIN',
    selectedBet: 1.0,
    gameMode: 'FREE', // FREE | ONLINE_BET
    tableBet: 0,
    roundNumber: 1,
    phase: 'ARRANGING', // ARRANGING | SHOWDOWN | ROUND_SUMMARY | MATCH_OVER
    seats: [],
    selectedCardIndex: null,
    timeLeft: 120,
    activeShowdown: null,
    showdownStep: -1,
    roundHistory: [],
    roundCountdown: 0,
    showScoreNote: false,
    championSeatIndex: null,
    prizeWon: 0,
    depositCurrency: 'USDT',
    adminTab: 0,
  };

  let timerId = null;
  let botTimerIds = [];
  let showdownTimerIds = [];
  let roundAdvanceId = null;
  let scoreNoteId = null;
  let toastId = null;

  function clearGameTimers() {
    if (timerId) clearInterval(timerId);
    timerId = null;
    botTimerIds.forEach(clearTimeout);
    botTimerIds = [];
    showdownTimerIds.forEach(clearTimeout);
    showdownTimerIds = [];
    if (roundAdvanceId) clearInterval(roundAdvanceId);
    roundAdvanceId = null;
    if (scoreNoteId) clearTimeout(scoreNoteId);
    scoreNoteId = null;
  }

  function $(id) { return document.getElementById(id); }

  function showToast(msg) {
    const el = $('toast');
    if (!el) return;
    el.textContent = msg;
    el.classList.remove('hidden');
    if (toastId) clearTimeout(toastId);
    toastId = setTimeout(() => el.classList.add('hidden'), 2600);
  }

  function showScreen(name) {
    state.screen = name;
    ['LOGIN', 'LOBBY', 'GAME'].forEach((s) => {
      const node = $(`screen-${s.toLowerCase()}`);
      if (node) node.classList.toggle('hidden', s !== name);
    });
    if (name === 'LOBBY') renderLobby();
    if (name === 'GAME') renderGame();
    if (name === 'LOGIN') renderLoginBadges();
  }

  function renderLoginBadges() {
    const pending = state.deposits.filter((d) => d.status === 'PENDING').length;
    const badge = $('login-admin-badge');
    if (badge) {
      badge.textContent = E.toBengaliDigits(pending);
      badge.classList.toggle('hidden', pending === 0);
    }
  }

  function renderLobby() {
    const name = state.user?.name || 'গেস্ট প্লেয়ার';
    $('lobby-user-name').textContent = name;
    $('lobby-user-sub').textContent = state.user?.isGuest ? 'গেস্ট মোড' : (state.user?.email || 'জিমেইল ইউজার');
    $('lobby-avatar').textContent = name.slice(0, 1);
    $('lobby-usdt').textContent = state.wallet.usdt.toFixed(2);
    $('lobby-bdt').textContent = Math.round(state.wallet.bdt).toString();
    $('lobby-sound-btn').textContent = state.soundEnabled ? '🔊' : '🔇';

    const pending = state.deposits.filter((d) => d.status === 'PENDING').length;
    const badge = $('lobby-admin-badge');
    badge.textContent = E.toBengaliDigits(pending);
    badge.classList.toggle('hidden', pending === 0);

    document.querySelectorAll('.bet-pill').forEach((btn) => {
      const amt = Number(btn.dataset.bet);
      btn.classList.toggle('active', amt === state.selectedBet);
    });
  }

  function createCardHtml(card, idx, mini = false, selected = false) {
    const cls = `card-ui ${card.isRed ? 'red' : ''} ${mini ? 'mini' : ''} ${selected ? 'selected' : ''}`;
    const attrs = mini ? '' : `data-card-index="${idx}" role="button" tabindex="0" aria-label="${card.label} ${card.suitSymbol}"`;
    return `
      <div class="${cls}" ${attrs}>
        <div class="card-corner">
          <span>${card.label}</span>
          <span>${card.suitSymbol}</span>
        </div>
        <div class="card-center">${card.suitSymbol}</div>
        <div class="card-corner bottom">
          <span>${card.label}</span>
          <span>${card.suitSymbol}</span>
        </div>
      </div>
    `;
  }

  function renderGame() {
    $('game-round-pill').textContent = `রাউন্ড ${E.toBengaliDigits(state.roundNumber)}`;
    $('game-mode-pill').textContent = state.gameMode === 'ONLINE_BET'
      ? `বাজি: $${state.tableBet.toFixed(2)} ডেমো`
      : 'ফ্রি মোড (বট)';
    $('game-sound-btn').textContent = state.soundEnabled ? '🔊' : '🔇';

    const top = state.seats[2];
    const left = state.seats[1];
    const right = state.seats[3];
    const human = state.seats[0];

    renderSeat('seat-top', top);
    renderSeat('seat-left', left);
    renderSeat('seat-right', right);

    // Score note popup
    const notePopup = $('score-note-popup');
    notePopup.classList.toggle('hidden', !state.showScoreNote);
    if (state.showScoreNote) {
      const ordered = [...state.seats].sort((a, b) => b.totalScore - a.totalScore);
      notePopup.innerHTML = ordered.map((s, i) => `
        <div class="score-note-row">
          <span>${E.toBengaliDigits(i + 1)}. ${escapeHtml(s.name)}${s.isHuman ? ' (আপনি)' : ''}</span>
          <strong style="color:var(--gold-light)">${E.toBengaliDigits(s.totalScore)}</strong>
        </div>
      `).join('');
    }

    // Center stage
    const stage = $('center-stage');
    if (state.phase === 'ARRANGING') {
      const urgent = state.timeLeft <= 15;
      stage.innerHTML = `
        <div class="stage-title">কার্ড সাজিয়ে রেডি চাপুন</div>
        <div class="stage-sub">৩ • ৩ • ৩ • ৪ গ্রুপে সবচেয়ে বড় সেট প্রথমে রাখুন।</div>
        <div class="timer-pill ${urgent ? 'urgent' : ''}">⏱ ${E.toBengaliDigits(state.timeLeft)} সেকেন্ড</div>
        <div class="stage-sub" style="font-size:12px;">একটি কার্ডে ট্যাপ করে অন্য কার্ডে ট্যাপ করলে অবস্থান বদলাবে।</div>
      `;
    } else if (state.phase === 'SHOWDOWN' && state.activeShowdown) {
      const sd = state.activeShowdown;
      const winSeat = state.seats.find((s) => s.index === sd.winnerSeatIndex);
      stage.innerHTML = `
        <div class="stage-title">
          গ্রুপ ${E.toBengaliDigits(sd.groupIndex + 1)}: ${winSeat ? escapeHtml(winSeat.name) : ''} জিতেছে (+${E.toBengaliDigits(sd.totalTrickPoints)} পয়েন্ট • ${sd.winningHand.type.bn})
        </div>
        <div class="showdown-grid">
          ${state.seats.map((s) => {
            const isWin = s.index === sd.winnerSeatIndex;
            const hand = sd.handsBySeat[s.index] || [];
            const ev = sd.evalsBySeat[s.index];
            return `
              <div class="showdown-slot ${isWin ? 'winner' : ''}">
                <div class="showdown-label">${escapeHtml(s.name)} • ${ev ? ev.type.bn : ''} ${isWin ? '🏆' : ''}</div>
                <div class="showdown-cards">
                  ${hand.map((c, i) => createCardHtml(c, i, true, false)).join('')}
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `;
    } else {
      stage.innerHTML = `<div class="stage-title">ফলাফল প্রস্তুত হচ্ছে...</div>`;
    }

    // Player hand & controls
    if (human) {
      $('human-score-label').textContent = `আপনি: ${E.toBengaliDigits(human.totalScore)} / ১০০০`;
      const warnings = state.phase === 'ARRANGING' ? E.getOrderWarnings(human.cards) : new Set();
      const warnEl = $('order-warning-chip');
      warnEl.classList.toggle('hidden', warnings.size === 0);

      const isEditable = state.phase === 'ARRANGING' && !human.isReady;
      $('btn-auto-sort').disabled = !isEditable;
      $('btn-ready').disabled = !isEditable;
      $('btn-ready').textContent = human.isReady ? '✓ রেডি হয়েছে' : 'রেডি (READY)';

      const groupsHtml = E.GROUP_RANGES.map(([s, e], gIdx) => {
        const slice = human.cards.slice(s, e + 1);
        const ev = E.evaluateGroup(slice);
        const isWarn = warnings.has(gIdx);
        return `
          <div class="group-box ${isWarn ? 'warn' : ''}">
            <div class="group-cards">
              ${slice.map((c, localIdx) => {
                const absIdx = s + localIdx;
                return createCardHtml(c, absIdx, false, state.selectedCardIndex === absIdx);
              }).join('')}
            </div>
            <div class="group-tag">${gIdx < 3 ? `সেট ${E.toBengaliDigits(gIdx + 1)}` : '৪ কার্ড'}: ${ev.type.bn}</div>
          </div>
        `;
      }).join('');

      $('hand-groups').innerHTML = groupsHtml;
      $('hand-groups').querySelectorAll('[data-card-index]').forEach((el) => {
        el.addEventListener('click', () => onCardTapped(Number(el.dataset.cardIndex)));
      });
    }
  }

  function renderSeat(elId, seat) {
    const el = $(elId);
    if (!el || !seat) return;
    const isWin = state.phase === 'SHOWDOWN' && state.activeShowdown?.winnerSeatIndex === seat.index;
    el.className = `seat-badge ${seat.isReady ? 'ready' : ''} ${isWin ? 'winner' : ''}`;
    el.innerHTML = `
      ${seat.isReady ? '<span class="seat-status">READY</span>' : ''}
      <div class="seat-avatar">${escapeHtml(seat.avatarInitial)}</div>
      <div class="seat-meta">
        <span class="seat-name">${escapeHtml(seat.name)}</span>
        <span class="seat-score">${E.toBengaliDigits(seat.totalScore)} প.</span>
      </div>
    `;
  }

  function startMatch(mode, bet) {
    clearGameTimers();
    state.gameMode = mode;
    state.tableBet = bet;
    state.roundNumber = 1;
    state.roundHistory = [];
    state.championSeatIndex = null;
    state.prizeWon = 0;

    const humanName = state.user?.name || 'আপনি';
    state.seats = [
      { index: 0, name: humanName, isHuman: true, avatarInitial: humanName.slice(0, 1), cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
      { index: 1, name: 'সাফি', isHuman: false, avatarInitial: 'সা', cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
      { index: 2, name: 'নিশা', isHuman: false, avatarInitial: 'নি', cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
      { index: 3, name: 'রাকিব', isHuman: false, avatarInitial: 'রা', cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
    ];

    closeModal();
    showScreen('GAME');
    dealRound();
  }

  function dealRound() {
    clearGameTimers();
    const hands = E.dealHands();
    state.seats = state.seats.map((seat, i) => ({
      ...seat,
      cards: seat.isHuman ? E.sortBySuit(hands[i]) : E.autoArrange(hands[i], true),
      isReady: false,
      roundPoints: 0,
    }));
    state.phase = 'ARRANGING';
    state.selectedCardIndex = null;
    state.timeLeft = 120;
    state.activeShowdown = null;
    state.showScoreNote = false;
    state.roundCountdown = 0;
    Sound.tap();
    closeModal();
    renderGame();

    timerId = setInterval(() => {
      if (state.phase !== 'ARRANGING' || state.screen !== 'GAME') return;
      state.timeLeft -= 1;
      if (state.timeLeft <= 0) {
        onReady();
      } else {
        renderGame();
      }
    }, 1000);

    // Bots ready up naturally
    [1, 2, 3].forEach((seatIdx, idx) => {
      const id = setTimeout(() => {
        if (state.phase !== 'ARRANGING') return;
        state.seats = state.seats.map((s) => (s.index === seatIdx ? { ...s, isReady: true } : s));
        renderGame();
      }, 1100 + idx * 900);
      botTimerIds.push(id);
    });
  }

  function onCardTapped(idx) {
    if (state.phase !== 'ARRANGING') return;
    const human = state.seats[0];
    if (!human || human.isReady) return;

    if (state.selectedCardIndex === null) {
      state.selectedCardIndex = idx;
      Sound.tap();
    } else if (state.selectedCardIndex === idx) {
      state.selectedCardIndex = null;
      Sound.tap();
    } else {
      const arr = [...human.cards];
      const [moved] = arr.splice(state.selectedCardIndex, 1);
      arr.splice(idx, 0, moved);
      human.cards = arr;
      state.selectedCardIndex = null;
      Sound.swap();
    }
    renderGame();
  }

  function onAutoSort() {
    if (state.phase !== 'ARRANGING') return;
    const human = state.seats[0];
    if (!human || human.isReady) return;
    human.cards = E.sortBySuit(human.cards);
    state.selectedCardIndex = null;
    Sound.swap();
    showToast('কালার অনুযায়ী সাজানো হয়েছে!');
    renderGame();
  }

  function onReady() {
    if (state.phase !== 'ARRANGING') return;
    clearGameTimers();
    state.seats = state.seats.map((s) => ({
      ...s,
      cards: E.sortContiguousGroupsByStrength(s.cards),
      isReady: true,
    }));
    state.selectedCardIndex = null;
    state.phase = 'SHOWDOWN';
    Sound.ready();
    renderGame();
    runShowdown(0);
  }

  function runShowdown(groupIdx) {
    if (state.screen !== 'GAME' || state.phase !== 'SHOWDOWN') return;
    if (groupIdx > 3) {
      finishRound();
      return;
    }

    const res = E.resolveGroupShowdown(groupIdx, state.seats);
    state.activeShowdown = res;
    state.showdownStep = groupIdx;
    Sound.win();
    renderGame();

    const t = setTimeout(() => {
      state.seats = state.seats.map((s) => (
        s.index === res.winnerSeatIndex
          ? { ...s, roundPoints: s.roundPoints + res.totalTrickPoints, totalScore: s.totalScore + res.totalTrickPoints }
          : s
      ));
      runShowdown(groupIdx + 1);
    }, 2800);
    showdownTimerIds.push(t);
  }

  function finishRound() {
    const leader = [...state.seats].sort((a, b) => b.totalScore - a.totalScore)[0];
    state.roundHistory.push({
      round: state.roundNumber,
      points: state.seats.map((s) => ({ name: s.name, pts: s.roundPoints, total: s.totalScore })),
    });

    if (leader.totalScore >= 1000) {
      state.phase = 'MATCH_OVER';
      state.championSeatIndex = leader.index;
      state.prizeWon = 0;
      if (leader.isHuman && state.gameMode === 'ONLINE_BET') {
        state.prizeWon = state.tableBet * 4;
        state.wallet.usdt += state.prizeWon;
        saveStore();
      }
      Sound.champion();
      openChampionModal(leader);
      return;
    }

    state.phase = 'ROUND_SUMMARY';
    state.roundCountdown = 3;
    openScoreboardModal(true);

    if (roundAdvanceId) clearInterval(roundAdvanceId);
    roundAdvanceId = setInterval(() => {
      if (state.phase !== 'ROUND_SUMMARY' || state.screen !== 'GAME') {
        clearInterval(roundAdvanceId);
        roundAdvanceId = null;
        return;
      }
      state.roundCountdown -= 1;
      const chip = $('round-countdown-chip');
      if (chip) {
        chip.textContent = `${E.toBengaliDigits(Math.max(0, state.roundCountdown))} সেকেন্ড পর পরের রাউন্ড শুরু হবে`;
      }
      if (state.roundCountdown <= 0) {
        clearInterval(roundAdvanceId);
        roundAdvanceId = null;
        state.roundNumber += 1;
        dealRound();
      }
    }, 1000);
  }

  function toggleScoreNote() {
    if (scoreNoteId) clearTimeout(scoreNoteId);
    scoreNoteId = null;
    state.showScoreNote = !state.showScoreNote;
    renderGame();
    if (state.showScoreNote) {
      scoreNoteId = setTimeout(() => {
        state.showScoreNote = false;
        renderGame();
      }, 2000);
    }
  }

  // ==================== MODALS ====================
  function openModal(html) {
    const backdrop = $('modal-backdrop');
    backdrop.innerHTML = `<div class="modal-card">${html}</div>`;
    backdrop.classList.remove('hidden');
  }

  function closeModal() {
    $('modal-backdrop').classList.add('hidden');
    $('modal-backdrop').innerHTML = '';
  }

  function openGmailModal() {
    openModal(`
      <div class="row-between">
        <div class="modal-title">জিমেইল লগইন (ডেমো)</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div>
        <label class="field-label" for="gmail-input">জিমেইল ঠিকানা</label>
        <input id="gmail-input" class="field-input" type="email" value="player.bd@gmail.com" autocomplete="off" />
      </div>
      <div>
        <label class="field-label" for="name-input">আপনার নাম</label>
        <input id="name-input" class="field-input" type="text" value="রাফি আহমেদ" autocomplete="off" />
      </div>
      <button id="gmail-submit" class="gold-btn full-width">লগইন নিশ্চিত করুন</button>
    `);
    $('gmail-submit').onclick = () => {
      const email = $('gmail-input').value.trim() || 'player.bd@gmail.com';
      const name = $('name-input').value.trim() || 'রাফি আহমেদ';
      state.user = { name, email, isGuest: false };
      saveStore();
      Sound.ready();
      closeModal();
      showScreen('LOBBY');
      showToast(`স্বাগতম, ${name}!`);
    };
  }

  function openDepositModal() {
    const isUsdt = state.depositCurrency === 'USDT';
    const addr = isUsdt ? state.adminSettings.usdtWalletAddress : state.adminSettings.bdtPaymentNumber;
    openModal(`
      <div class="row-between">
        <div class="modal-title">ডেমো ডিপোজিট</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div class="tab-row">
        <button class="tab-btn ${isUsdt ? 'active' : ''}" id="dep-tab-usdt">USDT (BEP-20)</button>
        <button class="tab-btn ${!isUsdt ? 'active' : ''}" id="dep-tab-bdt">বাংলাদেশি টাকা (৳)</button>
      </div>
      <div class="addr-box">
        <div>
          <div style="color:var(--emerald-soft);font-size:11px;">${isUsdt ? 'অ্যাডমিন USDT ওয়ালেট (ডেমো)' : 'অ্যাডমিন বিকাশ/নগদ নম্বর (ডেমো)'}</div>
          <strong>${escapeHtml(addr)}</strong>
        </div>
        <button class="outline-btn" id="copy-addr-btn" style="min-height:40px;padding:6px 12px;">কপি</button>
      </div>
      <div>
        <label class="field-label" for="dep-amt">${isUsdt ? 'পরিমাণ (USDT)' : 'পরিমাণ (বাংলাদেশি টাকা ৳)'}</label>
        <input id="dep-amt" class="field-input" type="number" step="any" value="${isUsdt ? '10' : '500'}" />
      </div>
      <div>
        <label class="field-label" for="dep-tx">ট্রানজেকশন আইডি (TxID)</label>
        <input id="dep-tx" class="field-input" type="text" placeholder="${isUsdt ? 'যেমন: TX984210' : 'যেমন: BKX72910'}" autocomplete="off" />
      </div>
      <p style="font-size:11px;color:var(--gold-light);opacity:0.85;">নোট: এটি সম্পূর্ণ ডেমো সিস্টেম। কোনো আসল টাকা বা ক্রিপ্টো লেনদেন হয় না।</p>
      <button id="dep-submit" class="gold-btn full-width">ডিপোজিট রিকোয়েস্ট পাঠান</button>
    `);
    $('dep-tab-usdt').onclick = () => { state.depositCurrency = 'USDT'; openDepositModal(); };
    $('dep-tab-bdt').onclick = () => { state.depositCurrency = 'BDT'; openDepositModal(); };
    $('copy-addr-btn').onclick = () => {
      navigator.clipboard?.writeText(addr).catch(() => {});
      showToast(isUsdt ? 'ওয়ালেট ঠিকানা কপি হয়েছে!' : 'পেমেন্ট নম্বর কপি হয়েছে!');
    };
    $('dep-submit').onclick = () => {
      const amount = Number($('dep-amt').value);
      const txId = $('dep-tx').value.trim();
      if (!amount || amount <= 0) return showToast('সঠিক পরিমাণ লিখুন');
      if (txId.length < 4) return showToast('সঠিক TxID দিন');
      state.deposits.unshift({
        id: Math.random().toString(36).slice(2, 10).toUpperCase(),
        userName: state.user?.name || 'প্লেয়ার',
        currency: state.depositCurrency,
        amount,
        txId,
        status: 'PENDING',
      });
      saveStore();
      Sound.ready();
      closeModal();
      if (state.screen === 'LOBBY') renderLobby();
      renderLoginBadges();
      showToast('ডিপোজিট রিকোয়েস্ট জমা হয়েছে! অ্যাডমিন অ্যাপ্রুভাল অপেক্ষমাণ।');
    };
  }

  function openAdminPinModal(errMsg = '') {
    let pin = '';
    openModal(`
      <div class="row-between">
        <div class="modal-title">অ্যাডমিন লগইন</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <p style="font-size:13px;color:var(--emerald-soft);">নিচের কিপ্যাডে পিন দিন (ডিফল্ট: 1234)</p>
      <input id="admin-pin-field" class="field-input" type="password" maxlength="8" inputmode="numeric" placeholder="গোপন পিন" />
      ${errMsg ? `<div style="color:var(--urgent-light);font-size:13px;font-weight:700;">${escapeHtml(errMsg)}</div>` : ''}
      <div class="keypad">
        ${['1','2','3','4','5','6','7','8','9','C','0','DEL'].map((k) => `
          <button type="button" class="${k === 'C' ? 'clear' : ''}" data-pin-key="${k}">${k === 'DEL' ? '⌫' : k}</button>
        `).join('')}
      </div>
      <div class="tab-row">
        <button class="outline-btn" data-close>বাতিল</button>
        <button class="gold-btn" id="admin-pin-submit">প্রবেশ করুন</button>
      </div>
    `);
    const field = $('admin-pin-field');
    document.querySelectorAll('[data-pin-key]').forEach((btn) => {
      btn.onclick = () => {
        const k = btn.dataset.pinKey;
        if (k === 'C') pin = '';
        else if (k === 'DEL') pin = pin.slice(0, -1);
        else if (pin.length < 8) pin += k;
        field.value = pin;
      };
    });
    field.oninput = () => { pin = field.value.slice(0, 8); };
    $('admin-pin-submit').onclick = () => {
      if ((field.value || pin).trim() === state.adminSettings.adminPin) {
        Sound.ready();
        openAdminPanelModal();
      } else {
        openAdminPinModal('ভুল পিন! (ডিফল্ট: 1234)');
      }
    };
  }

  function openAdminPanelModal() {
    const isReqTab = state.adminTab === 0;
    const pending = state.deposits.filter((d) => d.status === 'PENDING').length;
    openModal(`
      <div class="row-between">
        <div class="modal-title">অ্যাডমিন প্যানেল</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div class="tab-row">
        <button class="tab-btn ${isReqTab ? 'active' : ''}" id="adm-tab-req">রিকোয়েস্ট (${E.toBengaliDigits(pending)})</button>
        <button class="tab-btn ${!isReqTab ? 'active' : ''}" id="adm-tab-set">ওয়ালেট সেটিংস</button>
      </div>
      ${isReqTab ? (
        state.deposits.length === 0
          ? `<p style="text-align:center;color:var(--emerald-soft);padding:18px 0;">কোনো ডিপোজিট রিকোয়েস্ট নেই</p>`
          : state.deposits.map((r) => `
              <div class="req-card">
                <div class="row-between">
                  <strong>${escapeHtml(r.userName)} • ${r.currency === 'BDT' ? `৳${r.amount}` : `${r.amount} USDT`}</strong>
                  <span style="color:${r.status === 'APPROVED' ? 'var(--emerald-bright)' : r.status === 'REJECTED' ? 'var(--urgent-light)' : 'var(--amber-warn)'};font-weight:800;">
                    ${r.status === 'APPROVED' ? 'অনুমোদিত' : r.status === 'REJECTED' ? 'বাতিল' : 'পেন্ডিং'}
                  </span>
                </div>
                <div style="font-size:11px;color:var(--emerald-soft);">TxID: ${escapeHtml(r.txId)} • ID: ${escapeHtml(r.id)}</div>
                ${r.status === 'PENDING' ? `
                  <div class="tab-row">
                    <button class="emerald-btn" style="min-height:42px;font-size:13px;" data-approve="${r.id}">অনুমোদন</button>
                    <button class="outline-btn" style="min-height:42px;font-size:13px;color:var(--urgent-light);" data-reject="${r.id}">বাতিল</button>
                  </div>
                ` : ''}
              </div>
            `).join('')
      ) : `
        <div>
          <label class="field-label" for="set-usdt">USDT ওয়ালেট ঠিকানা</label>
          <input id="set-usdt" class="field-input" value="${escapeHtml(state.adminSettings.usdtWalletAddress)}" />
        </div>
        <div>
          <label class="field-label" for="set-bdt">বাংলাদেশি টাকা নম্বর (বিকাশ/নগদ)</label>
          <input id="set-bdt" class="field-input" value="${escapeHtml(state.adminSettings.bdtPaymentNumber)}" />
        </div>
        <div>
          <label class="field-label" for="set-pin">অ্যাডমিন পিন (ন্যূনতম ৪ সংখ্যা)</label>
          <input id="set-pin" class="field-input" maxlength="8" value="${escapeHtml(state.adminSettings.adminPin)}" />
        </div>
        <button class="gold-btn full-width" id="save-admin-settings">সেটিংস সংরক্ষণ করুন</button>
      `}
    `);
    $('adm-tab-req').onclick = () => { state.adminTab = 0; openAdminPanelModal(); };
    $('adm-tab-set').onclick = () => { state.adminTab = 1; openAdminPanelModal(); };
    document.querySelectorAll('[data-approve]').forEach((b) => {
      b.onclick = () => {
        const req = state.deposits.find((d) => d.id === b.dataset.approve && d.status === 'PENDING');
        if (!req) return;
        req.status = 'APPROVED';
        if (req.currency === 'USDT') state.wallet.usdt += req.amount;
        else state.wallet.bdt += req.amount;
        saveStore();
        Sound.win();
        showToast(`অনুমোদিত: +${req.amount} ${req.currency === 'BDT' ? '৳' : 'USDT'}`);
        if (state.screen === 'LOBBY') renderLobby();
        renderLoginBadges();
        openAdminPanelModal();
      };
    });
    document.querySelectorAll('[data-reject]').forEach((b) => {
      b.onclick = () => {
        const req = state.deposits.find((d) => d.id === b.dataset.reject && d.status === 'PENDING');
        if (!req) return;
        req.status = 'REJECTED';
        saveStore();
        showToast('রিকোয়েস্ট বাতিল করা হয়েছে');
        if (state.screen === 'LOBBY') renderLobby();
        renderLoginBadges();
        openAdminPanelModal();
      };
    });
    const saveBtn = $('save-admin-settings');
    if (saveBtn) {
      saveBtn.onclick = () => {
        const u = $('set-usdt').value.trim();
        const b = $('set-bdt').value.trim();
        const p = $('set-pin').value.trim();
        if (u) state.adminSettings.usdtWalletAddress = u;
        if (b) state.adminSettings.bdtPaymentNumber = b;
        if (p.length >= 4) state.adminSettings.adminPin = p;
        saveStore();
        Sound.ready();
        showToast('অ্যাডমিন সেটিংস সেভ হয়েছে');
      };
    }
  }

  function openRulesModal() {
    openModal(`
      <div class="row-between">
        <div class="modal-title">হাজারী খেলার নিয়ম</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <p style="font-size:13px;">১৩টি কার্ড ৪টি গ্রুপে সাজান: <strong>৩ • ৩ • ৩ • ৪</strong>। যেকোনো কার্ডে ট্যাপ করে অন্য কার্ডের সাথে অবস্থান বদলান।</p>
      <div class="req-card">
        <div>১. <strong>ত্রয়ী (Troy)</strong> — একই মানের ৩টি কার্ড</div>
        <div>২. <strong>কালার রান</strong> — একই রঙের পরপর ৩টি (A-K-Q ও A-2-3 সেরা)</div>
        <div>৩. <strong>রান (Run)</strong> — ভিন্ন রঙের পরপর ৩টি</div>
        <div>৪. <strong>কালার (Color)</strong> — একই রঙের ৩টি (বড় কালার আগে যায়)</div>
        <div>৫. <strong>পেয়ার (Pair)</strong> — একই মানের ২টি + ১টি</div>
        <div>৬. <strong>ইন্ডি (Indi)</strong> — সর্বোচ্চ কার্ড অনুযায়ী</div>
      </div>
      <p style="font-size:13px;color:var(--gold-light);">• A, K, Q, J, 10 = ১০ পয়েন্ট • 9–2 = ৫ পয়েন্ট • ১০০০ পয়েন্টে চ্যাম্পিয়ন!</p>
      <button class="gold-btn full-width" data-close>বুঝেছি!</button>
    `);
  }

  function openScoreboardModal(isTransition = false) {
    const sorted = [...state.seats].sort((a, b) => b.totalScore - a.totalScore);
    openModal(`
      <div class="row-between">
        <div class="modal-title">${isTransition ? `রাউন্ড ${E.toBengaliDigits(state.roundNumber)} ফলাফল` : 'স্কোরবোর্ড (টার্গেট ১০০০)'}</div>
        ${isTransition ? '' : '<button class="icon-circle" data-close>✕</button>'}
      </div>
      ${sorted.map((s, i) => `
        <div class="score-row ${i === 0 ? 'leader' : ''}">
          <div>
            <strong>${E.toBengaliDigits(i + 1)}. ${escapeHtml(s.name)}${s.isHuman ? ' (আপনি)' : ''}</strong>
            <div style="font-size:11px;color:var(--emerald-soft);">এই রাউন্ডে: +${E.toBengaliDigits(s.roundPoints)}</div>
          </div>
          <strong style="color:var(--gold-light);">${E.toBengaliDigits(s.totalScore)} / ১০০০</strong>
        </div>
      `).join('')}
      ${isTransition ? `
        <div class="countdown-chip" id="round-countdown-chip">${E.toBengaliDigits(state.roundCountdown)} সেকেন্ড পর পরের রাউন্ড শুরু হবে</div>
        <button class="gold-btn full-width" id="next-round-btn">এখনই পরের রাউন্ড</button>
      ` : `<button class="outline-btn full-width" data-close>বন্ধ করুন</button>`}
    `);
    const nextBtn = $('next-round-btn');
    if (nextBtn) {
      nextBtn.onclick = () => {
        if (roundAdvanceId) clearInterval(roundAdvanceId);
        roundAdvanceId = null;
        state.roundNumber += 1;
        dealRound();
      };
    }
  }

  function openChampionModal(leader) {
    const sorted = [...state.seats].sort((a, b) => b.totalScore - a.totalScore);
    openModal(`
      <div style="text-align:center;">
        <div style="font-size:44px;">🏆</div>
        <div class="modal-title">${escapeHtml(leader.name)}${leader.isHuman ? ' (আপনি)' : ''} চ্যাম্পিয়ন!</div>
        ${state.prizeWon > 0 ? `<p style="color:var(--emerald-bright);font-weight:800;margin-top:4px;">জিতেছেন: +$${state.prizeWon.toFixed(2)} ডেমো USDT</p>` : ''}
      </div>
      ${sorted.map((s, i) => `
        <div class="score-row ${i === 0 ? 'leader' : ''}">
          <span>${E.toBengaliDigits(i + 1)}. ${escapeHtml(s.name)}${s.isHuman ? ' (আপনি)' : ''}</span>
          <strong style="color:var(--gold-light);">${E.toBengaliDigits(s.totalScore)} পয়েন্ট</strong>
        </div>
      `).join('')}
      <div class="tab-row">
        <button class="outline-btn" id="champ-lobby">লবিতে ফিরুন</button>
        <button class="gold-btn" id="champ-rematch">আবার খেলুন</button>
      </div>
    `);
    $('champ-lobby').onclick = () => { clearGameTimers(); closeModal(); showScreen('LOBBY'); };
    $('champ-rematch').onclick = () => {
      if (state.gameMode === 'ONLINE_BET') {
        if (state.wallet.usdt < state.tableBet) {
          closeModal();
          showScreen('LOBBY');
          showToast('রিম্যাচের জন্য পর্যাপ্ত ডেমো USDT নেই');
          return;
        }
        state.wallet.usdt -= state.tableBet;
        saveStore();
      }
      startMatch(state.gameMode, state.tableBet);
    };
  }

  function openDeleteConfirmModal() {
    openModal(`
      <div class="modal-title">ডেটা ও অ্যাকাউন্ট মুছে ফেলবেন?</div>
      <p style="font-size:14px;color:var(--emerald-soft);">এটি আপনার সব লোকাল প্রোফাইল, ডেমো ওয়ালেট ব্যালেন্স ও ডিপোজিট ইতিহাস মুছে ফেলবে।</p>
      <div class="tab-row">
        <button class="outline-btn" data-close>বাতিল</button>
        <button class="gold-btn" style="background:linear-gradient(135deg,#ef4444,#b91c1c);color:#fff;" id="confirm-delete-btn">মুছে ফেলুন</button>
      </div>
    `);
    $('confirm-delete-btn').onclick = () => {
      clearGameTimers();
      localStorage.removeItem(STORAGE_KEY);
      state.user = null;
      state.wallet = { usdt: 25.0, bdt: 500.0 };
      state.deposits = [];
      state.adminSettings = { ...DEFAULT_ADMIN };
      state.soundEnabled = true;
      Sound.enabled = true;
      closeModal();
      showScreen('LOGIN');
      showToast('সব লোকাল ডেটা ও অ্যাকাউন্ট তথ্য মুছে ফেলা হয়েছে।');
    };
  }

  // Global modal close delegate
  $('modal-backdrop').addEventListener('click', (e) => {
    if (e.target.id === 'modal-backdrop' || e.target.closest('[data-close]')) {
      if (state.phase === 'ROUND_SUMMARY' && state.screen === 'GAME') return;
      closeModal();
    }
  });

  // Wire buttons
  $('btn-gmail-login').onclick = openGmailModal;
  $('btn-guest-login').onclick = () => {
    state.user = { name: 'গেস্ট প্লেয়ার', email: null, isGuest: true };
    saveStore();
    Sound.tap();
    showScreen('LOBBY');
  };
  $('login-admin-btn').onclick = () => openAdminPinModal();

  $('lobby-rules-btn').onclick = openRulesModal;
  $('lobby-sound-btn').onclick = () => {
    state.soundEnabled = !state.soundEnabled;
    Sound.enabled = state.soundEnabled;
    saveStore();
    renderLobby();
  };
  $('lobby-admin-btn').onclick = () => openAdminPinModal();
  $('lobby-logout-btn').onclick = () => {
    clearGameTimers();
    state.user = null;
    saveStore();
    showScreen('LOGIN');
  };
  $('lobby-deposit-btn').onclick = openDepositModal;
  $('btn-delete-data').onclick = openDeleteConfirmModal;

  $('btn-start-free').onclick = () => startMatch('FREE', 0);
  document.querySelectorAll('.bet-pill').forEach((btn) => {
    btn.onclick = () => {
      state.selectedBet = Number(btn.dataset.bet);
      Sound.tap();
      renderLobby();
    };
  });
  $('btn-start-baji').onclick = () => {
    if (state.wallet.usdt < state.selectedBet) {
      showToast('পর্যাপ্ত ডেমো USDT ব্যালেন্স নেই! ডিপোজিট করুন।');
      openDepositModal();
      return;
    }
    state.wallet.usdt = Math.max(0, state.wallet.usdt - state.selectedBet);
    saveStore();
    showToast(`টেবিলে যোগ দেওয়া হয়েছে: -$${state.selectedBet.toFixed(2)} ডেমো USDT`);
    startMatch('ONLINE_BET', state.selectedBet);
  };

  $('game-back-btn').onclick = () => {
    clearGameTimers();
    closeModal();
    showScreen('LOBBY');
  };
  $('game-sound-btn').onclick = () => {
    state.soundEnabled = !state.soundEnabled;
    Sound.enabled = state.soundEnabled;
    saveStore();
    renderGame();
  };
  $('game-rules-btn').onclick = openRulesModal;
  $('game-score-btn').onclick = () => openScoreboardModal(false);
  $('score-note-btn').onclick = toggleScoreNote;
  $('btn-auto-sort').onclick = onAutoSort;
  $('btn-ready').onclick = onReady;

  // Boot
  showScreen(state.user ? 'LOBBY' : 'LOGIN');
})();
