/* Hazari Pro — Browser UI & State Controller */
(function () {
  'use strict';

  const E = window.HazariEngine;
  const STORAGE_KEY = 'hazari_pro_web_v1';

  const ADMIN_EMAIL = 'amirakash8@gmail.com';
  const ADMIN_PHONE = '01786735988';
  const normalizePhone = (raw) => {
    const cleaned = String(raw || '').replace(/[^0-9+]/g, '');
    if (!cleaned) return '';
    const hasPlus = cleaned.startsWith('+');
    const digits = cleaned.replace(/\+/g, '');
    if (!digits) return '';
    if (cleaned.startsWith('+880') && digits.length >= 12) {
      const national = digits.slice(3).replace(/^0+/, '');
      return national.startsWith('1') && national.length === 10 ? `0${national}` : `+880${national}`;
    }
    if (digits.startsWith('8801') && digits.length >= 13) return `0${digits.slice(3)}`;
    if (digits.startsWith('01') && digits.length === 11) return digits;
    return hasPlus ? `+${digits}` : digits;
  };
  const combinePhoneWithDialCode = (dialCode, rawLocal) => {
    const cleaned = String(rawLocal || '').trim().replace(/[^0-9+]/g, '');
    if (!cleaned) return '';
    if (cleaned.startsWith('+')) return normalizePhone(cleaned);
    const normDial = '+' + String(dialCode || '+880').replace(/[^0-9]/g, '');
    const localDigits = cleaned.replace(/\+/g, '');
    if (!localDigits) return '';
    if (normDial === '+880') {
      const national = localDigits.replace(/^880/, '').replace(/^0+/, '');
      return normalizePhone(`+880${national}`);
    }
    const dialDigits = normDial.slice(1);
    const national = (localDigits.startsWith(dialDigits) && localDigits.length > dialDigits.length + 6)
      ? localDigits.slice(dialDigits.length).replace(/^0+/, '')
      : localDigits.replace(/^0+/, '');
    return normalizePhone(`${normDial}${national}`);
  };
  const isValidPhone = (norm) => /^01[3-9]\d{8}$/.test(norm) || /^\+[1-9]\d{6,14}$/.test(norm) || /^\d{10,15}$/.test(norm);
  const isRegisteredMember = (u) => !!(u && !u.isGuest && ((u.phone || '').trim() || (u.email || '').trim()));
  const BDT_PAYMENT_TYPES = ['Send Money', 'Cash Out'];
  const normalizeBdtPaymentType = (raw) =>
    String(raw || '').trim().toLowerCase() === 'cash out' ? 'Cash Out' : 'Send Money';

  const DEFAULT_ADMIN = {
    usdtWalletAddress: '0x742d35Cc6634C0532925a3b844Bc454e4438f44e',
    binanceUid: '',
    bdtPaymentNumber: '01700-000000',
    bdtPaymentType: 'Send Money',
    adminPin: '',
    hasCustomPin: false,
    lobbyNotice: '',
  };

  const BDT_PER_USDT = 125;
  const MIN_DEPOSIT_USDT = 2;
  const MIN_DEPOSIT_BDT = 250;
  const MIN_WITHDRAW_USDT = 5;
  const MIN_WITHDRAW_BDT = 500;
  const REFERRAL_BONUS_BDT = 5;
  const ADMIN_FEE_BDT = 10;
  const bdtToUsdt = (bdt) => Math.round((bdt / BDT_PER_USDT) * 100) / 100;
  const usdtToBdt = (usdt) => usdt * BDT_PER_USDT;
  const ADMIN_FEE_USDT = bdtToUsdt(ADMIN_FEE_BDT);
  const netBetPrizeUsdt = (stake) => stake > 0 ? Math.round(Math.max(0, stake * 4 - ADMIN_FEE_USDT) * 100) / 100 : 0;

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
      const rawWallet = parsed.wallet || {};
      const activeCurrency = rawWallet.activeCurrency === 'USDT' || rawWallet.activeCurrency === 'BDT'
        ? rawWallet.activeCurrency
        : null;
      const deposits = Array.isArray(parsed.deposits) ? parsed.deposits : [];
      const hasApprovedDeposit = deposits.some((d) => d && d.status === 'APPROVED');
      let loadedUsdt = typeof rawWallet.usdt === 'number' ? rawWallet.usdt : 0.0;
      if (!parsed.walletZeroMigrated && loadedUsdt === 25.0 && !activeCurrency && !hasApprovedDeposit) {
        loadedUsdt = 0.0;
      }
      return {
        user: parsed.user || null,
        wallet: {
          usdt: loadedUsdt,
          bdt: usdtToBdt(loadedUsdt),
          activeCurrency,
        },
        soundEnabled: parsed.soundEnabled !== false,
        adminSettings: {
          ...DEFAULT_ADMIN,
          ...(parsed.adminSettings || {}),
          bdtPaymentType: normalizeBdtPaymentType(parsed.adminSettings?.bdtPaymentType),
        },
        deposits,
        withdraws: Array.isArray(parsed.withdraws) ? parsed.withdraws : [],
        referralCodes: parsed.referralCodes && typeof parsed.referralCodes === 'object' ? parsed.referralCodes : {},
        referredByMap: parsed.referredByMap && typeof parsed.referredByMap === 'object' ? parsed.referredByMap : {},
        referralRecords: Array.isArray(parsed.referralRecords) ? parsed.referralRecords : [],
        pendingReferralCreditsBdt: parsed.pendingReferralCreditsBdt && typeof parsed.pendingReferralCreditsBdt === 'object' ? parsed.pendingReferralCreditsBdt : {},
        adminFeeCollectedBdt: typeof parsed.adminFeeCollectedBdt === 'number' ? Math.max(0, parsed.adminFeeCollectedBdt) : 0,
        dailyBonusByAccount: parsed.dailyBonusByAccount && typeof parsed.dailyBonusByAccount === 'object' ? parsed.dailyBonusByAccount : {},
        registeredAccountsByPhone: parsed.registeredAccountsByPhone && typeof parsed.registeredAccountsByPhone === 'object' ? parsed.registeredAccountsByPhone : {},
      };
    } catch (_) {
      return {
        user: null,
        wallet: { usdt: 0.0, bdt: 0.0, activeCurrency: null },
        soundEnabled: true,
        adminSettings: { ...DEFAULT_ADMIN },
        deposits: [],
        withdraws: [],
        referralCodes: {},
        referredByMap: {},
        referralRecords: [],
        pendingReferralCreditsBdt: {},
        adminFeeCollectedBdt: 0,
        dailyBonusByAccount: {},
        registeredAccountsByPhone: {},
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
        withdraws: state.withdraws,
        referralCodes: state.referralCodes,
        referredByMap: state.referredByMap,
        referralRecords: state.referralRecords,
        pendingReferralCreditsBdt: state.pendingReferralCreditsBdt,
        adminFeeCollectedBdt: state.adminFeeCollectedBdt,
        dailyBonusByAccount: state.dailyBonusByAccount,
        registeredAccountsByPhone: state.registeredAccountsByPhone,
        walletZeroMigrated: true,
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
    withdraws: saved.withdraws,
    referralCodes: saved.referralCodes,
    referredByMap: saved.referredByMap,
    referralRecords: saved.referralRecords,
    pendingReferralCreditsBdt: saved.pendingReferralCreditsBdt,
    adminFeeCollectedBdt: saved.adminFeeCollectedBdt,
    dailyBonusByAccount: saved.dailyBonusByAccount,
    registeredAccountsByPhone: saved.registeredAccountsByPhone,
    screen: saved.user ? 'LOBBY' : 'LOGIN',
    lobbyTab: 'free', // free | betting | account
    selectedBet: 1.0,
    gameMode: 'FREE', // FREE | ONLINE_BET
    tableBet: 0,
    roundNumber: 1,
    phase: 'ARRANGING', // ARRANGING | SHOWDOWN | ROUND_SUMMARY | MATCH_OVER
    seats: [],
    selectedCardIndex: null,
    timeLeft: 100,
    activeShowdown: null,
    showdownStep: -1,
    roundHistory: [],
    roundCountdown: 0,
    showScoreNote: false,
    championSeatIndex: null,
    prizeWon: 0,
    depositCurrency: 'USDT',
    withdrawCurrency: 'USDT',
    withdrawMethod: 'bKash',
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
    try {
      if (name === 'GAME') {
        screen.orientation?.lock?.('landscape')?.catch?.(() => {});
      } else {
        screen.orientation?.unlock?.();
      }
    } catch (_) {}
    if (name === 'LOBBY') renderLobby();
    if (name === 'GAME') renderGame();
    if (name === 'LOGIN') renderLoginBadges();
  }

  function getPendingAdminCount() {
    const dep = state.deposits.filter((d) => d.status === 'PENDING').length;
    const wdr = state.withdraws.filter((w) => w.status === 'PENDING').length;
    return dep + wdr;
  }

  function renderLoginBadges() {
    const pending = getPendingAdminCount();
    const badge = $('login-admin-badge');
    if (badge) {
      badge.textContent = E.toBengaliDigits(pending);
      badge.classList.toggle('hidden', pending === 0);
    }
  }

  function setAvatarContent(el, user) {
    if (!el) return;
    const photo = user?.photoDataUrl;
    if (typeof photo === 'string' && photo.startsWith('data:image/')) {
      el.textContent = '';
      const img = document.createElement('img');
      img.src = photo;
      img.alt = user?.name ? `${user.name} avatar` : 'Player avatar';
      el.appendChild(img);
    } else {
      const initial = (user?.name || 'G').trim().slice(0, 1).toUpperCase() || 'G';
      el.textContent = initial;
    }
  }

  function switchLobbyTab(tab) {
    const valid = ['free', 'betting', 'account'];
    state.lobbyTab = valid.includes(tab) ? tab : 'free';
    Sound.tap();
    renderLobby();
  }

  function renderLobby() {
    const user = state.user || { name: 'Guest Player', isGuest: true };
    const name = user.name || 'Guest Player';
    const country = user.country || 'Bangladesh';
    const countryFlag = user.countryFlag || '🇧🇩';
    const statusLabel = user.isGuest ? 'Guest' : 'Verified';

    $('lobby-user-name').textContent = name;
    $('lobby-user-sub').textContent = `${countryFlag} ${country} • ${statusLabel}`;
    setAvatarContent($('lobby-avatar'), user);
    const activeCur = state.wallet.activeCurrency;
    const bdtEq = Math.round(usdtToBdt(state.wallet.usdt));
    state.wallet.bdt = usdtToBdt(state.wallet.usdt);
    const usdtPill = $('lobby-usdt-pill');
    const bdtPill = $('lobby-bdt-pill');
    if (usdtPill) usdtPill.classList.toggle('hidden', activeCur === 'BDT');
    if (bdtPill) bdtPill.classList.toggle('hidden', activeCur === 'USDT');
    $('lobby-usdt').textContent = state.wallet.usdt.toFixed(2);
    $('lobby-bdt').textContent = activeCur === 'BDT'
      ? `${bdtEq} (≈ $${state.wallet.usdt.toFixed(2)} USDT)`
      : bdtEq.toString();
    $('lobby-sound-btn').textContent = state.soundEnabled ? '🔊' : '🔇';

    const pending = getPendingAdminCount();
    const isAdmin = isAdminUser();
    const adminBtn = $('lobby-admin-btn');
    if (adminBtn) adminBtn.classList.toggle('hidden', !isAdmin);
    const badge = $('lobby-admin-badge');
    if (badge) {
      badge.textContent = E.toBengaliDigits(pending);
      badge.classList.toggle('hidden', !isAdmin || pending === 0);
    }

    const noticeBanner = $('lobby-notice-banner');
    const noticeTextEl = $('lobby-notice-text');
    const noticeVal = (state.adminSettings.lobbyNotice || '').trim();
    if (noticeBanner && noticeTextEl) {
      noticeTextEl.textContent = noticeVal;
      noticeBanner.classList.toggle('hidden', !noticeVal);
    }

    const isGmailUser = isRegisteredMember(user);
    const bonusState = isGmailUser ? getDailyBonusForUser(user) : { bonusBalance: 0, streakDays: 0, claimedToday: false };
    const bonusCard = $('lobby-daily-bonus-card');
    const bonusStreak = $('daily-bonus-streak');
    const bonusSub = $('daily-bonus-sub');
    const bonusClaimBtn = $('daily-bonus-claim-btn');
    const bonusClaimedBadge = $('daily-bonus-claimed-badge');
    const bonusGuestBadge = $('daily-bonus-guest-badge');
    if (bonusCard && bonusSub) {
      bonusCard.classList.toggle('claimed', isGmailUser && bonusState.claimedToday);
      if (bonusStreak) {
        bonusStreak.textContent = `${bonusState.streakDays}d`;
        bonusStreak.classList.toggle('hidden', !isGmailUser || bonusState.streakDays <= 0);
      }
      if (!isGmailUser) {
        bonusSub.textContent = 'Login with phone to earn ৳1 daily';
      } else if (bonusState.claimedToday) {
        bonusSub.textContent = `+৳1 added to balance today • Total: ৳${bonusState.bonusBalance}`;
      } else {
        bonusSub.textContent = 'Ready! Earn +৳1 in your balance';
      }
      if (bonusClaimBtn) bonusClaimBtn.classList.toggle('hidden', !isGmailUser || bonusState.claimedToday);
      if (bonusClaimedBadge) bonusClaimedBadge.classList.toggle('hidden', !isGmailUser || !bonusState.claimedToday);
      if (bonusGuestBadge) bonusGuestBadge.classList.toggle('hidden', isGmailUser);
    }

    document.querySelectorAll('.bet-pill').forEach((btn) => {
      const amt = Number(btn.dataset.bet);
      btn.classList.toggle('active', amt === state.selectedBet);
    });
    const grossPrize = state.selectedBet * 4;
    const netPrize = netBetPrizeUsdt(state.selectedBet);
    const feeNoteEl = $('bet-prize-fee-note');
    if (feeNoteEl) {
      feeNoteEl.textContent = `Pot: $${grossPrize.toFixed(2)} − ৳${ADMIN_FEE_BDT} ($${ADMIN_FEE_USDT.toFixed(2)}) admin fee`;
    }
    const prizeEl = $('bet-prize-pool');
    if (prizeEl) {
      prizeEl.textContent = `$${netPrize.toFixed(2)} USDT`;
    }
    const prizeBdtEl = $('bet-prize-pool-bdt');
    if (prizeBdtEl) {
      prizeBdtEl.textContent = `≈ ৳${Math.round(usdtToBdt(netPrize))}`;
    }

    // Active lobby tab panel & bottom nav state
    ['free', 'betting', 'account'].forEach((t) => {
      const panel = $(`lobby-panel-${t}`);
      if (panel) panel.classList.toggle('hidden', state.lobbyTab !== t);
      const navBtn = $(`nav-tab-${t}`);
      if (navBtn) navBtn.classList.toggle('active', state.lobbyTab === t);
    });

    // Account tab content
    setAvatarContent($('account-avatar'), user);
    const removePhotoBtn = $('account-remove-photo-btn');
    if (removePhotoBtn) {
      const hasPhoto = typeof user.photoDataUrl === 'string' && user.photoDataUrl.startsWith('data:image/');
      removePhotoBtn.classList.toggle('hidden', !hasPhoto);
    }
    const dispName = $('account-display-name');
    if (dispName) dispName.textContent = name;
    const dispMeta = $('account-display-meta');
    if (dispMeta) {
      const metaTag = user.isGuest
        ? 'Guest Mode'
        : (user.phone || user.email || 'Registered Account');
      dispMeta.textContent = `${countryFlag} ${country} • ${metaTag}`;
    }
    const nameInput = $('account-name-input');

    // Referral card rendering
    const myCode = ensureUserReferralCode(state.user);
    const codeEl = $('my-referral-code');
    if (codeEl) codeEl.textContent = myCode || 'HZ-PLAYER';
    const myRefs = myCode ? state.referralRecords.filter((r) => r.referrerCode === myCode) : [];
    const rewarded = myRefs.filter((r) => r.status === 'REWARDED');
    const earnedBdt = rewarded.reduce((acc, r) => acc + (r.bonusBdt || REFERRAL_BONUS_BDT), 0);
    if ($('ref-stat-invited')) $('ref-stat-invited').textContent = String(myRefs.length);
    if ($('ref-stat-deposited')) $('ref-stat-deposited').textContent = String(rewarded.length);
    if ($('ref-stat-earned')) $('ref-stat-earned').textContent = `৳${Math.round(earnedBdt)}`;

    const applyWrap = $('referral-apply-wrap');
    const linkedBanner = $('referral-linked-banner');
    const linked = state.user?.referredByCode;
    if (applyWrap && linkedBanner) {
      if (linked) {
        applyWrap.classList.add('hidden');
        linkedBanner.classList.remove('hidden');
        const joinRec = state.referralRecords.find((r) => r.referrerCode === linked && r.referredUserName.toLowerCase() === name.toLowerCase());
        const done = joinRec && joinRec.status === 'REWARDED';
        linkedBanner.classList.toggle('done', Boolean(done));
        linkedBanner.textContent = done
          ? `Invited by ${linked} • ৳5 bonus credited to inviter!`
          : `Invited by ${linked} • Complete your first deposit so they earn ৳5`;
      } else {
        applyWrap.classList.remove('hidden');
        linkedBanner.classList.add('hidden');
      }
    }

    const friendsWrap = $('referral-friends-wrap');
    const friendsList = $('referral-friends-list');
    if (friendsWrap && friendsList) {
      friendsWrap.classList.toggle('hidden', myRefs.length === 0);
      friendsList.innerHTML = myRefs.slice(0, 8).map((r) => {
        const isDone = r.status === 'REWARDED';
        return `<div class="ref-friend-row">
          <strong style="color:#fff;">${escapeHtml(r.referredUserName)}</strong>
          <span style="font-weight:800;font-size:11px;color:${isDone ? 'var(--emerald-bright)' : 'var(--amber-warn)'};">
            ${isDone ? `+৳${Math.round(r.bonusBdt || REFERRAL_BONUS_BDT)} Rewarded` : 'Pending Deposit'}
          </span>
        </div>`;
      }).join('');
    }
    if (nameInput && document.activeElement !== nameInput) {
      nameInput.value = name;
    }
    const countrySelect = $('account-country-select');
    if (countrySelect) {
      const targetVal = `${country}|${countryFlag}`;
      const hasOption = Array.from(countrySelect.options).some((o) => o.value === targetVal);
      countrySelect.value = hasOption ? targetVal : 'Bangladesh|🇧🇩';
    }
  }

  function suitPathSvg(suit, cx, cy, r, fill) {
    if (suit === 'DIAMONDS') {
      return `<path d="M ${cx} ${cy - r * 1.15} L ${cx + r * 0.86} ${cy} L ${cx} ${cy + r * 1.15} L ${cx - r * 0.86} ${cy} Z" fill="${fill}"/>`;
    }
    if (suit === 'HEARTS') {
      return `<path d="M ${cx} ${cy + r * 1.05} C ${cx - r * 1.25} ${cy + r * 0.15} ${cx - r * 1.16} ${cy - r * 1.10} ${cx} ${cy - r * 0.34} C ${cx + r * 1.16} ${cy - r * 1.10} ${cx + r * 1.25} ${cy + r * 0.15} ${cx} ${cy + r * 1.05} Z" fill="${fill}"/>`;
    }
    if (suit === 'SPADES') {
      return `<path d="M ${cx} ${cy - r * 1.12} C ${cx + r * 1.16} ${cy - r * 0.14} ${cx + r * 1.10} ${cy + r * 0.72} ${cx + r * 0.16} ${cy + r * 0.42} L ${cx + r * 0.36} ${cy + r * 1.05} L ${cx - r * 0.36} ${cy + r * 1.05} L ${cx - r * 0.16} ${cy + r * 0.42} C ${cx - r * 1.10} ${cy + r * 0.72} ${cx - r * 1.16} ${cy - r * 0.14} ${cx} ${cy - r * 1.12} Z" fill="${fill}"/>`;
    }
    // CLUBS
    const lobe = r * 0.46;
    return `
      <circle cx="${cx}" cy="${cy - r * 0.48}" r="${lobe}" fill="${fill}"/>
      <circle cx="${cx - r * 0.48}" cy="${cy + r * 0.08}" r="${lobe}" fill="${fill}"/>
      <circle cx="${cx + r * 0.48}" cy="${cy + r * 0.08}" r="${lobe}" fill="${fill}"/>
      <path d="M ${cx} ${cy - r * 0.05} L ${cx + r * 0.36} ${cy + r * 1.04} L ${cx - r * 0.36} ${cy + r * 1.04} Z" fill="${fill}"/>
    `;
  }

  function buildClassicCardSvg(card) {
    const color = card.isRed ? '#dc1518' : '#101010';
    if (card.value === 11) {
      return `<img class="card-court-img" src="./assets/court_jack.jpg" alt="" aria-hidden="true" draggable="false" />`;
    }
    if (card.value === 12) {
      return `<img class="card-court-img" src="./assets/court_queen.jpg" alt="" aria-hidden="true" draggable="false" />`;
    }
    if (card.value === 13) {
      return `<img class="card-court-img" src="./assets/court_king.jpg" alt="" aria-hidden="true" draggable="false" />`;
    }

    if (card.value === 14 && card.suit === 'SPADES') {
      return `
        <svg class="card-art-layer" viewBox="0 0 60 88" aria-hidden="true">
          ${suitPathSvg('SPADES', 33, 52, 18.5, '#101010')}
          ${suitPathSvg('SPADES', 33, 51, 8.2, '#ffffff')}
          ${suitPathSvg('SPADES', 33, 51.2, 5.5, '#f0b800')}
          ${suitPathSvg('SPADES', 33, 51.4, 2.8, '#101010')}
        </svg>
      `;
    }

    // Crisp big main suit emblem offset slightly right/down for crystal clarity when fanned
    return `
      <svg class="card-art-layer" viewBox="0 0 60 88" aria-hidden="true">
        ${suitPathSvg(card.suit, 33, 52, 16.5, color)}
      </svg>
    `;
  }

  function createCardHtml(card, idx, mini = false, selected = false) {
    const color = card.isRed ? '#dc1518' : '#101010';
    const cls = `card-ui ${card.isRed ? 'red' : ''} ${mini ? 'mini' : ''} ${selected ? 'selected' : ''}`;
    const attrs = mini ? '' : `data-card-index="${idx}" role="button" tabindex="0" aria-label="${card.label} ${card.suitSymbol}"`;
    const rankCls = card.value === 10 ? 'ten-tight' : '';
    const miniSuitSvg = `<svg class="mini-suit-svg" viewBox="-12 -12 24 24" aria-hidden="true">${suitPathSvg(card.suit, 0, 0, 9.5, color)}</svg>`;
    return `
      <div class="${cls}" ${attrs}>
        ${buildClassicCardSvg(card)}
        <div class="card-corner">
          <span class="${rankCls}">${card.label}</span>
          ${miniSuitSvg}
        </div>
      </div>
    `;
  }

  function renderGame() {
    $('game-round-pill').textContent = `Round ${E.toBengaliDigits(state.roundNumber)}`;
    $('game-mode-pill').textContent = state.gameMode === 'ONLINE_BET'
      ? `Bet: $${state.tableBet.toFixed(2)} Demo`
      : 'Free Mode (Bots)';
    $('game-sound-btn').textContent = state.soundEnabled ? '🔊' : '🔇';
    const chatBtn = $('game-chat-btn');
    if (chatBtn) {
      const isOnline = state.gameMode === 'ONLINE_PRO' || state.gameMode === 'ONLINE_BET';
      chatBtn.classList.toggle('hidden', !isOnline);
      const badge = $('game-chat-badge');
      if (badge) {
        const count = Number(state.unreadChatCount) || 0;
        badge.textContent = count > 99 ? '99+' : String(count);
        badge.classList.toggle('hidden', !isOnline || count <= 0);
      }
    }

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
          <span>${E.toBengaliDigits(i + 1)}. ${escapeHtml(s.name)}${s.isHuman ? ' (You)' : ''}</span>
          <strong style="color:var(--gold-light)">${E.toBengaliDigits(s.totalScore)}</strong>
        </div>
      `).join('');
    }

    // Center stage
    const stage = $('center-stage');
    if (state.phase === 'ARRANGING') {
      const urgent = state.timeLeft <= 15;
      const mins = Math.floor(state.timeLeft / 60);
      const secs = String(state.timeLeft % 60).padStart(2, '0');
      const formattedTime = `${E.toBengaliDigits(mins)}:${secs.split('').map((d) => E.toBengaliDigits(d)).join('')}`;
      stage.innerHTML = `
        <div class="stage-title">Arrange your cards and tap READY</div>
        <div class="stage-sub">Put your strongest set first in 3 • 3 • 3 • 4 groups.</div>
        <div class="timer-pill ${urgent ? 'urgent' : ''}">⏱ ${formattedTime}</div>
        <div class="stage-sub" style="font-size:12px;">Tap one card, then tap another to move it.</div>
      `;
    } else if (state.phase === 'SHOWDOWN' && state.activeShowdown) {
      const sd = state.activeShowdown;
      const winSeat = state.seats.find((s) => s.index === sd.winnerSeatIndex);
      stage.innerHTML = `
        <div class="stage-title">
          Group ${E.toBengaliDigits(sd.groupIndex + 1)}: ${winSeat ? escapeHtml(winSeat.name) : ''} wins (+${E.toBengaliDigits(sd.totalTrickPoints)} pts • ${sd.winningHand.type.bn})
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
      stage.innerHTML = `<div class="stage-title">Preparing results...</div>`;
    }

    // Player hand & controls
    if (human) {
      const dealerHtml = state.dealerSeatIndex === human.index ? ' <span class="dealer-badge inline" title="Round Dealer / Leader">D</span>' : '';
      $('human-score-label').innerHTML = `You: ${E.toBengaliDigits(human.totalScore)} / 1000${dealerHtml}`;
      const warnings = state.phase === 'ARRANGING' ? E.getOrderWarnings(human.cards) : new Set();
      const warnEl = $('order-warning-chip');
      warnEl.classList.toggle('hidden', warnings.size === 0);

      const isEditable = state.phase === 'ARRANGING' && !human.isReady;
      $('btn-auto-sort').disabled = !isEditable;
      $('btn-ready').disabled = !isEditable;
      $('btn-ready').textContent = human.isReady ? '✓ READY' : 'READY';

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
            <div class="group-tag">${gIdx < 3 ? `Set ${E.toBengaliDigits(gIdx + 1)}` : '4 Cards'}: ${ev.type.bn}</div>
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
    const isDealer = state.dealerSeatIndex === seat.index;
    el.className = `seat-badge ${seat.isReady ? 'ready' : ''} ${isWin ? 'winner' : ''}`;
    el.innerHTML = `
      ${seat.isReady ? '<span class="seat-status">READY</span>' : ''}
      <div class="seat-avatar">
        ${escapeHtml(seat.avatarInitial)}
        ${isDealer ? '<span class="dealer-badge" title="Round Dealer / Leader">D</span>' : ''}
      </div>
      <div class="seat-meta">
        <span class="seat-name">${escapeHtml(seat.name)}</span>
        <span class="seat-score">${E.toBengaliDigits(seat.totalScore)} pts</span>
      </div>
    `;
  }

  function startMatch(mode, bet) {
    clearGameTimers();
    state.gameMode = mode;
    state.tableBet = bet;
    state.roundNumber = 1;
    state.dealerSeatIndex = 0;
    state.currentLeadSeat = 0;
    state.roundHistory = [];
    state.championSeatIndex = null;
    state.prizeWon = 0;

    const humanName = state.user?.name || 'You';
    state.seats = [
      { index: 0, name: humanName, isHuman: true, avatarInitial: humanName.slice(0, 1), cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
      { index: 1, name: 'Safi', isHuman: false, avatarInitial: 'S', cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
      { index: 2, name: 'Nisha', isHuman: false, avatarInitial: 'N', cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
      { index: 3, name: 'Rakib', isHuman: false, avatarInitial: 'R', cards: [], isReady: false, totalScore: 0, roundPoints: 0 },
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
      cards: seat.isHuman ? hands[i] : E.autoArrange(hands[i], true),
      isReady: false,
      roundPoints: 0,
    }));
    state.dealerSeatIndex = (state.roundNumber - 1) % 4;
    state.currentLeadSeat = state.dealerSeatIndex;
    state.phase = 'ARRANGING';
    state.selectedCardIndex = null;
    state.timeLeft = 100;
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
    showToast('Sorted by suit!');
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
    state.currentLeadSeat = state.dealerSeatIndex || 0;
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

    const res = E.resolveGroupShowdown(groupIdx, state.seats, state.currentLeadSeat || 0);
    state.activeShowdown = res;
    state.showdownStep = groupIdx;
    state.currentLeadSeat = res.winnerSeatIndex;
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
      if (state.gameMode === 'ONLINE_BET' && state.tableBet > 0) {
        state.adminFeeCollectedBdt += ADMIN_FEE_BDT;
        if (leader.isHuman) {
          state.prizeWon = netBetPrizeUsdt(state.tableBet);
          state.wallet.usdt += state.prizeWon;
          state.wallet.bdt = usdtToBdt(state.wallet.usdt);
          showToast(`Champion! +$${state.prizeWon.toFixed(2)} USDT added (৳${ADMIN_FEE_BDT} admin fee deducted)`);
        }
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
        chip.textContent = `Next round starts in ${E.toBengaliDigits(Math.max(0, state.roundCountdown))}s...`;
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
  function openModal(html, extraClass = '') {
    const backdrop = $('modal-backdrop');
    backdrop.innerHTML = `<div class="modal-card ${extraClass}">${html}</div>`;
    backdrop.classList.remove('hidden');
  }

  function closeModal() {
    $('modal-backdrop').classList.add('hidden');
    $('modal-backdrop').innerHTML = '';
  }

  function accountKeyFor(user) {
    if (!user) return 'guest:guest player';
    const phone = normalizePhone(user.phone);
    if (phone) return `phone:${phone}`;
    const email = (user.email || '').trim().toLowerCase();
    if (email) return email;
    return `${user.isGuest ? 'guest' : 'user'}:${(user.name || 'player').trim().toLowerCase()}`;
  }

  function normalizeRefCode(raw) {
    return String(raw || '').trim().toUpperCase().replace(/\s+/g, '');
  }

  function ensureUserReferralCode(user) {
    if (!user) return '';
    const key = accountKeyFor(user);
    if (!state.referralCodes[key]) {
      const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
      let code = '';
      for (let i = 0; i < 6; i++) {
        code += alphabet[Math.floor(Math.random() * alphabet.length)];
      }
      state.referralCodes[key] = `HZ-${code}`;
    }
    user.referralCode = state.referralCodes[key];
    user.referredByCode = state.referredByMap[key] || user.referredByCode || null;
    return user.referralCode;
  }

  function applyReferralCodeInternal(rawCode, user) {
    const clean = normalizeRefCode(rawCode);
    if (!clean) return 'Please enter an invite code';
    if (!/^[A-Z0-9-]{5,16}$/.test(clean)) return 'Invalid invite code format (e.g. HZ-XXXXXX)';
    const myCode = ensureUserReferralCode(user);
    if (clean === myCode) return 'You cannot use your own invite code';
    const key = accountKeyFor(user);
    if (user.referredByCode || state.referredByMap[key]) return 'You have already applied an invite code';
    state.referredByMap[key] = clean;
    user.referredByCode = clean;
    state.referralRecords.unshift({
      id: 'R' + Math.random().toString(36).slice(2, 9).toUpperCase(),
      referrerCode: clean,
      referredUserName: user.name,
      referredAccountKey: key,
      bonusBdt: REFERRAL_BONUS_BDT,
      status: 'PENDING_DEPOSIT',
      createdAt: Date.now(),
      rewardedAt: null,
    });
    saveStore();
    return null;
  }

  function claimPendingReferralBonus(code) {
    const norm = normalizeRefCode(code);
    const pendingBdt = state.pendingReferralCreditsBdt[norm] || 0;
    if (!norm || pendingBdt <= 0) return null;
    delete state.pendingReferralCreditsBdt[norm];
    const addedUsdt = bdtToUsdt(pendingBdt);
    state.wallet.usdt += addedUsdt;
    state.wallet.bdt = usdtToBdt(state.wallet.usdt);
    saveStore();
    return `Referral bonus credited: +৳${Math.round(pendingBdt)} (≈ +$${addedUsdt.toFixed(2)} USDT)!`;
  }

  function openGmailModal() {
    openModal(`
      <div class="row-between">
        <div class="modal-title">Gmail Login (Demo)</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div>
        <label class="field-label" for="gmail-input">Gmail Address</label>
        <input id="gmail-input" class="field-input" type="email" value="player@gmail.com" autocomplete="off" />
      </div>
      <div>
        <label class="field-label" for="name-input">Your Name</label>
        <input id="name-input" class="field-input" type="text" value="Rafi Ahmed" autocomplete="off" />
      </div>
      <div>
        <label class="field-label" for="ref-signup-input">Invite / Referral Code (Optional)</label>
        <input id="ref-signup-input" class="field-input" type="text" maxlength="16" placeholder="e.g. HZ-AB12CD" autocomplete="off" />
      </div>
      <button id="gmail-submit" class="gold-btn full-width">Confirm Login</button>
    `);
    $('gmail-submit').onclick = () => {
      const email = $('gmail-input').value.trim() || 'player@gmail.com';
      const name = $('name-input').value.trim() || 'Rafi Ahmed';
      const refCode = $('ref-signup-input').value.trim();
      state.user = {
        name,
        email,
        isGuest: false,
        country: state.user?.country || 'Bangladesh',
        countryFlag: state.user?.countryFlag || '🇧🇩',
        photoDataUrl: state.user?.photoDataUrl || null,
      };
      const myCode = ensureUserReferralCode(state.user);
      let msg = `Welcome, ${name}!`;
      if (refCode && !state.user.referredByCode) {
        const err = applyReferralCodeInternal(refCode, state.user);
        msg = err ? `Welcome, ${name}! (${err})` : `Welcome, ${name}! Invite code applied (+৳5 to inviter on first deposit).`;
      } else {
        const bonusMsg = claimPendingReferralBonus(myCode);
        if (bonusMsg) msg = bonusMsg;
      }
      const gotDaily = applyDailyBonusIfEligible(state.user);
      if (gotDaily) msg += ' • Daily Login Bonus: +৳1 added to balance!';
      state.lobbyTab = 'free';
      saveStore();
      Sound.ready();
      closeModal();
      showScreen('LOBBY');
      showToast(msg);
    };
  }

  function dateKeyFrom(d) {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }

  function dailyBonusAccountKey(user) {
    return accountKeyFor(user);
  }

  function getDailyBonusForUser(user) {
    const key = dailyBonusAccountKey(user);
    const today = dateKeyFrom(new Date());
    const entry = state.dailyBonusByAccount[key] || { bonusBalance: 0, lastClaimDate: '', streakDays: 0 };
    return {
      bonusBalance: Math.max(0, Number(entry.bonusBalance) || 0),
      lastClaimDate: entry.lastClaimDate || '',
      streakDays: Math.max(0, Number(entry.streakDays) || 0),
      claimedToday: entry.lastClaimDate === today,
    };
  }

  function applyDailyBonusIfEligible(user) {
    if (!isRegisteredMember(user)) return false;
    const key = dailyBonusAccountKey(user);
    const now = new Date();
    const today = dateKeyFrom(now);
    const yest = new Date(now);
    yest.setDate(now.getDate() - 1);
    const yesterday = dateKeyFrom(yest);
    const current = getDailyBonusForUser(user);
    if (current.claimedToday) return false;
    const nextStreak = current.lastClaimDate === yesterday ? current.streakDays + 1 : 1;
    state.dailyBonusByAccount[key] = {
      bonusBalance: current.bonusBalance + 1,
      lastClaimDate: today,
      streakDays: nextStreak,
    };
    const addedUsdt = Math.round((1.0 / BDT_PER_USDT) * 1000) / 1000;
    const nextUsdt = Math.round((state.wallet.usdt + addedUsdt) * 1000) / 1000;
    state.wallet.usdt = nextUsdt;
    state.wallet.bdt = usdtToBdt(nextUsdt);
    saveStore();
    return true;
  }

  function openDepositModal() {
    const isUsdt = state.depositCurrency === 'USDT';
    const addr = isUsdt ? state.adminSettings.usdtWalletAddress : state.adminSettings.bdtPaymentNumber;
    openModal(`
      <div class="row-between">
        <div class="modal-title">Demo Deposit</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div class="tab-row">
        <button class="tab-btn ${isUsdt ? 'active' : ''}" id="dep-tab-usdt">USDT (BEP-20)</button>
        <button class="tab-btn ${!isUsdt ? 'active' : ''}" id="dep-tab-bdt">Bangladeshi Taka (৳)</button>
      </div>
      <div class="addr-box">
        <div style="flex:1;min-width:0;">
          <div style="color:var(--emerald-soft);font-size:11px;">${isUsdt ? 'Admin USDT Wallet (Demo)' : 'Admin bKash/Nagad Number (Demo)'}</div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-top:2px;">
            <strong>${escapeHtml(addr)}</strong>
            ${!isUsdt ? (() => {
              const payType = normalizeBdtPaymentType(state.adminSettings.bdtPaymentType);
              const isCashOut = payType === 'Cash Out';
              return `<span id="dep-bdt-type-badge" style="font-size:11px;font-weight:800;padding:2px 8px;border-radius:999px;border:1px solid ${isCashOut ? 'rgba(253,224,71,0.75)' : 'rgba(52,211,153,0.7)'};background:${isCashOut ? 'rgba(217,119,6,0.22)' : 'rgba(16,185,129,0.2)'};color:${isCashOut ? 'var(--gold-light)' : 'var(--emerald-bright)'};">${escapeHtml(payType)}</span>`;
            })() : ''}
          </div>
          ${!isUsdt ? `<div style="font-size:11px;color:var(--gold-light);opacity:0.9;margin-top:3px;">Please use ${escapeHtml(normalizeBdtPaymentType(state.adminSettings.bdtPaymentType))} to this number</div>` : ''}
        </div>
        <button class="outline-btn" id="copy-addr-btn" style="min-height:40px;padding:6px 12px;">Copy</button>
      </div>
      ${isUsdt ? (() => {
        const uid = String(state.adminSettings.binanceUid || '').trim();
        return `
          <div style="display:flex;align-items:center;gap:8px;margin:2px 0;">
            <div style="flex:1;height:1px;background:rgba(52,211,153,0.4);"></div>
            <span style="font-size:11px;font-weight:800;color:var(--gold-light);">OR</span>
            <div style="flex:1;height:1px;background:rgba(52,211,153,0.4);"></div>
          </div>
          <div class="addr-box" id="dep-binance-uid-box" style="border-color:rgba(217,119,6,0.6);">
            <div style="flex:1;min-width:0;">
              <div style="color:var(--gold-light);font-size:11px;">Binance UID (Demo)</div>
              <strong style="${uid ? '' : 'opacity:0.65;font-weight:500;'}">${uid ? escapeHtml(uid) : 'Not set by admin yet'}</strong>
            </div>
            ${uid ? `<button class="outline-btn" id="copy-binance-uid-btn" style="min-height:40px;padding:6px 12px;">Copy</button>` : ''}
          </div>
        `;
      })() : ''}
      <div>
        <label class="field-label" for="dep-amt">${isUsdt ? `Amount (USDT • Min: ${MIN_DEPOSIT_USDT})` : `Amount (Bangladeshi Taka ৳ • Min: ${MIN_DEPOSIT_BDT})`}</label>
        <input id="dep-amt" class="field-input" type="number" step="any" value="${isUsdt ? String(MIN_DEPOSIT_USDT) : String(MIN_DEPOSIT_BDT)}" />
      </div>
      ${!isUsdt ? `
        <div id="dep-conv-box" class="addr-box" style="border-color:rgba(16,185,129,0.55);background:rgba(4,120,87,0.22);flex-direction:column;align-items:flex-start;gap:2px;">
          <div style="font-size:11px;color:var(--emerald-bright);font-weight:700;">Auto-convert rate: 1 USDT = ৳${BDT_PER_USDT}</div>
          <strong id="dep-conv-text" style="color:var(--gold-light);font-size:12px;">৳${MIN_DEPOSIT_BDT} → +$${bdtToUsdt(MIN_DEPOSIT_BDT).toFixed(2)} USDT (usable in Betting Mode)</strong>
        </div>
      ` : ''}
      <div>
        <label class="field-label" for="dep-tx">Transaction ID (TxID)</label>
        <input id="dep-tx" class="field-input" type="text" placeholder="${isUsdt ? 'e.g. TX984210 or Order ID' : 'e.g. BKX72910'}" autocomplete="off" />
      </div>
      <p style="font-size:11px;color:var(--gold-light);opacity:0.85;">Note: This is a demo system only. No real money or crypto transactions happen.</p>
      <button id="dep-submit" class="gold-btn full-width">Submit Deposit Request</button>
    `);
    $('dep-tab-usdt').onclick = () => { state.depositCurrency = 'USDT'; openDepositModal(); };
    $('dep-tab-bdt').onclick = () => { state.depositCurrency = 'BDT'; openDepositModal(); };
    const depAmtInput = $('dep-amt');
    const depConvText = $('dep-conv-text');
    if (depAmtInput && depConvText) {
      depAmtInput.oninput = () => {
        const val = Number(depAmtInput.value) || 0;
        depConvText.textContent = `৳${Math.round(val)} → +$${(val > 0 ? bdtToUsdt(val) : 0).toFixed(2)} USDT (usable in Betting Mode)`;
      };
    }
    $('copy-addr-btn').onclick = () => {
      navigator.clipboard?.writeText(addr).catch(() => {});
      showToast(isUsdt ? 'Wallet address copied!' : 'Payment number copied!');
    };
    const copyUidBtn = $('copy-binance-uid-btn');
    if (copyUidBtn) {
      copyUidBtn.onclick = () => {
        const uid = String(state.adminSettings.binanceUid || '').trim();
        navigator.clipboard?.writeText(uid).catch(() => {});
        showToast('Binance UID copied!');
      };
    }
    $('dep-submit').onclick = () => {
      const amount = Number($('dep-amt').value);
      const txId = $('dep-tx').value.trim();
      const minDep = isUsdt ? MIN_DEPOSIT_USDT : MIN_DEPOSIT_BDT;
      if (!amount || amount <= 0) return showToast('Please enter a valid amount');
      if (amount < minDep) return showToast(isUsdt ? `Minimum deposit is ${MIN_DEPOSIT_USDT} USDT` : `Minimum deposit is ৳${MIN_DEPOSIT_BDT}`);
      if (txId.length < 4) return showToast('Please enter a valid TxID');
      state.deposits.unshift({
        id: Math.random().toString(36).slice(2, 10).toUpperCase(),
        userName: state.user?.name || 'Player',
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
      showToast('Deposit request submitted! Pending admin approval.');
    };
  }

  function openWithdrawModal() {
    const isUsdt = state.withdrawCurrency === 'USDT';
    const availableUsdt = state.wallet.usdt;
    const availableBdt = Math.round(usdtToBdt(availableUsdt));
    const method = isUsdt ? 'BEP-20' : state.withdrawMethod;
    openModal(`
      <div class="row-between">
        <div class="modal-title">Demo Withdraw</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div class="tab-row">
        <button class="tab-btn ${isUsdt ? 'active' : ''}" id="wdr-tab-usdt">USDT (BEP-20)</button>
        <button class="tab-btn ${!isUsdt ? 'active' : ''}" id="wdr-tab-bdt">Bangladeshi Taka (৳)</button>
      </div>
      <div class="addr-box">
        <div>
          <div style="color:var(--emerald-soft);font-size:11px;">Available Demo Balance</div>
          <strong style="color:var(--gold-light);font-size:${isUsdt ? '16px' : '14px'};">${isUsdt ? `$${availableUsdt.toFixed(2)} USDT` : `৳${availableBdt} (≈ $${availableUsdt.toFixed(2)} USDT)`}</strong>
        </div>
      </div>
      ${!isUsdt ? `
        <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;">
          ${['bKash', 'Nagad', 'Rocket'].map((m) => `
            <button type="button" class="tab-btn ${state.withdrawMethod === m ? 'active' : ''}" data-wdr-method="${m}">${m}</button>
          `).join('')}
        </div>
      ` : ''}
      <div>
        <label class="field-label" for="wdr-amt">${isUsdt ? `Withdraw Amount (USDT • Min: ${MIN_WITHDRAW_USDT})` : `Withdraw Amount (৳ • Min: ${MIN_WITHDRAW_BDT})`}</label>
        <input id="wdr-amt" class="field-input" type="number" step="any" placeholder="${isUsdt ? `Min ${MIN_WITHDRAW_USDT} USDT` : `Min ৳${MIN_WITHDRAW_BDT}`}" />
        ${!isUsdt ? `<div id="wdr-conv-hint" style="font-size:11px;color:var(--emerald-bright);margin-top:4px;font-weight:600;">Rate: 1 USDT = ৳${BDT_PER_USDT} • ≈ $0.00 USDT will be deducted</div>` : ''}
      </div>
      <div>
        <label class="field-label" for="wdr-dest">${isUsdt ? 'Your USDT (BEP-20) Address' : `Your ${escapeHtml(method)} Number`}</label>
        <input id="wdr-dest" class="field-input" type="text" placeholder="${isUsdt ? '0x...' : '017XXXXXXXX'}" autocomplete="off" />
      </div>
      <p style="font-size:11px;color:var(--gold-light);opacity:0.85;">Note: Virtual/demo system only. No real money or crypto payouts happen. Amount is held until approved or refunded in Admin Panel.</p>
      <button id="wdr-submit" class="gold-btn full-width">Submit Withdraw Request</button>
      ${state.withdraws.length > 0 ? `
        <div style="border-top:1px solid rgba(255,255,255,0.12);padding-top:10px;display:flex;flex-direction:column;gap:6px;">
          <div style="font-size:12px;font-weight:700;color:var(--gold-light);">Recent Withdraw Requests</div>
          ${state.withdraws.slice(0, 4).map((w) => `
            <div class="req-card" style="padding:8px 10px;">
              <div class="row-between">
                <strong style="font-size:12px;">${w.currency === 'BDT' ? `৳${Math.round(w.amount)} • ${escapeHtml(w.method)}` : `$${w.amount.toFixed(2)} USDT`}</strong>
                <span style="font-size:11px;font-weight:800;color:${w.status === 'APPROVED' ? 'var(--emerald-bright)' : w.status === 'REJECTED' ? 'var(--urgent-light)' : 'var(--amber-warn)'};">${w.status === 'APPROVED' ? 'Approved' : w.status === 'REJECTED' ? 'Rejected' : 'Pending'}</span>
              </div>
              <div style="font-size:10px;color:var(--emerald-soft);word-break:break-all;">${escapeHtml(w.destination)}</div>
            </div>
          `).join('')}
        </div>
      ` : ''}
    `);
    $('wdr-tab-usdt').onclick = () => { state.withdrawCurrency = 'USDT'; openWithdrawModal(); };
    $('wdr-tab-bdt').onclick = () => { state.withdrawCurrency = 'BDT'; openWithdrawModal(); };
    document.querySelectorAll('[data-wdr-method]').forEach((b) => {
      b.onclick = () => { state.withdrawMethod = b.dataset.wdrMethod; openWithdrawModal(); };
    });
    const wdrAmtInput = $('wdr-amt');
    const wdrConvHint = $('wdr-conv-hint');
    if (wdrAmtInput && wdrConvHint) {
      wdrAmtInput.oninput = () => {
        const val = Number(wdrAmtInput.value) || 0;
        wdrConvHint.textContent = `Rate: 1 USDT = ৳${BDT_PER_USDT} • ≈ $${(val > 0 ? bdtToUsdt(val) : 0).toFixed(2)} USDT will be deducted`;
      };
    }
    $('wdr-submit').onclick = () => {
      const amount = Number($('wdr-amt').value);
      const destination = $('wdr-dest').value.trim();
      const minWdr = isUsdt ? MIN_WITHDRAW_USDT : MIN_WITHDRAW_BDT;
      if (!amount || amount <= 0) return showToast('Please enter a valid withdrawal amount');
      if (amount < minWdr) return showToast(isUsdt ? `Minimum withdrawal is ${MIN_WITHDRAW_USDT} USDT` : `Minimum withdrawal is ৳${MIN_WITHDRAW_BDT}`);
      if (destination.length < 6) return showToast(isUsdt ? 'Please enter a valid USDT wallet address' : `Please enter a valid ${method} number`);
      const usdtCost = isUsdt ? amount : bdtToUsdt(amount);
      if (usdtCost > state.wallet.usdt + 1e-9) {
        return showToast(`Insufficient balance! Available: ${isUsdt ? `$${state.wallet.usdt.toFixed(2)} USDT` : `৳${Math.round(usdtToBdt(state.wallet.usdt))} (≈ $${state.wallet.usdt.toFixed(2)} USDT)`}`);
      }
      state.wallet.usdt = Math.max(0, state.wallet.usdt - usdtCost);
      state.wallet.bdt = usdtToBdt(state.wallet.usdt);
      state.withdraws.unshift({
        id: 'W' + Math.random().toString(36).slice(2, 9).toUpperCase(),
        userName: state.user?.name || 'Player',
        currency: state.withdrawCurrency,
        method,
        amount,
        destination,
        status: 'PENDING',
      });
      saveStore();
      Sound.ready();
      closeModal();
      if (state.screen === 'LOBBY') renderLobby();
      renderLoginBadges();
      showToast('Withdraw request submitted! Pending admin approval.');
    };
  }

  function isAdminUser() {
    const u = state.user;
    if (!u || u.isGuest) return false;
    const phoneMatch = normalizePhone(u.phone) === ADMIN_PHONE;
    const emailMatch = !!u.email && String(u.email).trim().toLowerCase() === ADMIN_EMAIL.toLowerCase();
    return phoneMatch || emailMatch;
  }

  function openAdminPinModal(errMsg = '') {
    if (!isAdminUser()) return;
    const isSetup = !state.adminSettings.hasCustomPin || !state.adminSettings.adminPin;
    let pin = '';
    openModal(`
      <div class="row-between">
        <div class="modal-title">${isSetup ? 'Set Admin PIN' : 'Admin Login'}</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <p style="font-size:13px;color:var(--emerald-soft);">${isSetup ? 'Create your private 4–8 digit PIN to protect the Admin Panel' : 'Enter your private admin PIN using the keypad below'}</p>
      <input id="admin-pin-field" class="field-input" type="password" maxlength="8" inputmode="numeric" placeholder="${isSetup ? 'Create 4–8 digit PIN' : 'Enter secret PIN'}" />
      ${errMsg ? `<div style="color:var(--urgent-light);font-size:13px;font-weight:700;">${escapeHtml(errMsg)}</div>` : ''}
      <div class="keypad">
        ${['1','2','3','4','5','6','7','8','9','C','0','DEL'].map((k) => `
          <button type="button" class="${k === 'C' ? 'clear' : ''}" data-pin-key="${k}">${k === 'DEL' ? '⌫' : k}</button>
        `).join('')}
      </div>
      <div class="tab-row">
        <button class="outline-btn" data-close>Cancel</button>
        <button class="gold-btn" id="admin-pin-submit">${isSetup ? 'Save PIN' : 'Enter'}</button>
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
      const entered = (field.value || pin).trim();
      if (isSetup) {
        if (!/^\d{4,8}$/.test(entered)) {
          openAdminPinModal('Please choose a 4–8 digit numeric PIN');
          return;
        }
        state.adminSettings.adminPin = entered;
        state.adminSettings.hasCustomPin = true;
        saveStore();
        Sound.ready();
        showToast('Custom Admin PIN saved!');
        openAdminPanelModal();
        return;
      }
      if (entered === state.adminSettings.adminPin) {
        Sound.ready();
        openAdminPanelModal();
      } else {
        openAdminPinModal('Incorrect PIN! Please try again.');
      }
    };
  }

  function openAdminPanelModal() {
    if (!isAdminUser()) return;
    const pendingDep = state.deposits.filter((d) => d.status === 'PENDING').length;
    const pendingWdr = state.withdraws.filter((w) => w.status === 'PENDING').length;
    openModal(`
      <div class="row-between">
        <div class="modal-title">Admin Panel</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div class="addr-box" style="padding:8px 12px;border-color:rgba(245,158,11,0.5);">
        <span style="font-size:12px;color:var(--emerald-soft);">Admin Fees Collected (৳${ADMIN_FEE_BDT}/game)</span>
        <strong style="font-size:14px;color:var(--gold-light);">৳${Math.round(state.adminFeeCollectedBdt)}</strong>
      </div>
      <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:6px;">
        <button class="tab-btn ${state.adminTab === 0 ? 'active' : ''}" id="adm-tab-req">Deposits (${E.toBengaliDigits(pendingDep)})</button>
        <button class="tab-btn ${state.adminTab === 1 ? 'active' : ''}" id="adm-tab-wdr">Withdraws (${E.toBengaliDigits(pendingWdr)})</button>
        <button class="tab-btn ${state.adminTab === 2 ? 'active' : ''}" id="adm-tab-set">Settings</button>
      </div>
      ${state.adminTab === 0 ? (
        state.deposits.length === 0
          ? `<p style="text-align:center;color:var(--emerald-soft);padding:18px 0;">No deposit requests</p>`
          : state.deposits.map((r) => `
              <div class="req-card">
                <div class="row-between">
                  <strong>${escapeHtml(r.userName)} • ${r.currency === 'BDT' ? `৳${r.amount}` : `${r.amount} USDT`}</strong>
                  <span style="color:${r.status === 'APPROVED' ? 'var(--emerald-bright)' : r.status === 'REJECTED' ? 'var(--urgent-light)' : 'var(--amber-warn)'};font-weight:800;">
                    ${r.status === 'APPROVED' ? 'Approved' : r.status === 'REJECTED' ? 'Rejected' : 'Pending'}
                  </span>
                </div>
                <div style="font-size:11px;color:var(--emerald-soft);">${r.currency === 'BDT' ? `Auto-convert: +$${bdtToUsdt(r.amount).toFixed(2)} USDT (1 USDT = ৳${BDT_PER_USDT}) • ` : ''}TxID: ${escapeHtml(r.txId)} • ID: ${escapeHtml(r.id)}</div>
                ${(() => {
                  const mr = state.referralRecords.find((rec) => rec.referredUserName.toLowerCase() === String(r.userName || '').toLowerCase());
                  if (!mr) return '';
                  const paid = mr.status === 'REWARDED';
                  return `<div style="font-size:11px;font-weight:700;color:${paid ? 'var(--emerald-bright)' : 'var(--gold-light)'};">
                    Referral: ${escapeHtml(mr.referrerCode)} • ${paid && r.status !== 'PENDING' ? '+৳5 rewarded' : (r.status === 'PENDING' && !paid ? '+৳5 to inviter on approve' : mr.status)}
                  </div>`;
                })()}
                ${r.status === 'PENDING' ? `
                  <div class="tab-row">
                    <button class="emerald-btn" style="min-height:42px;font-size:13px;" data-approve="${r.id}">Approve</button>
                    <button class="outline-btn" style="min-height:42px;font-size:13px;color:var(--urgent-light);" data-reject="${r.id}">Reject</button>
                  </div>
                ` : ''}
              </div>
            `).join('')
      ) : state.adminTab === 1 ? (
        state.withdraws.length === 0
          ? `<p style="text-align:center;color:var(--emerald-soft);padding:18px 0;">No withdraw requests</p>`
          : state.withdraws.map((w) => `
              <div class="req-card">
                <div class="row-between">
                  <strong>${escapeHtml(w.userName)} • ${w.currency === 'BDT' ? `৳${Math.round(w.amount)} (${escapeHtml(w.method)})` : `$${w.amount.toFixed(2)} USDT`}</strong>
                  <span style="color:${w.status === 'APPROVED' ? 'var(--emerald-bright)' : w.status === 'REJECTED' ? 'var(--urgent-light)' : 'var(--amber-warn)'};font-weight:800;">
                    ${w.status === 'APPROVED' ? 'Approved' : w.status === 'REJECTED' ? 'Rejected' : 'Pending'}
                  </span>
                </div>
                <div style="font-size:11px;color:var(--emerald-soft);word-break:break-all;">${w.currency === 'BDT' ? `≈ $${bdtToUsdt(w.amount).toFixed(2)} USDT • ` : ''}To: ${escapeHtml(w.destination)} • ID: ${escapeHtml(w.id)}</div>
                ${w.status === 'PENDING' ? `
                  <div class="tab-row">
                    <button class="emerald-btn" style="min-height:42px;font-size:13px;" data-approve-wdr="${w.id}">Approve</button>
                    <button class="outline-btn" style="min-height:42px;font-size:12px;color:var(--urgent-light);" data-reject-wdr="${w.id}">Reject &amp; Refund</button>
                  </div>
                ` : ''}
              </div>
            `).join('')
      ) : `
        <div>
          <label class="field-label" for="set-usdt">USDT Wallet Address</label>
          <input id="set-usdt" class="field-input" value="${escapeHtml(state.adminSettings.usdtWalletAddress)}" />
        </div>
        <div>
          <label class="field-label" for="set-binance-uid">Binance UID (Optional)</label>
          <input id="set-binance-uid" class="field-input" maxlength="20" placeholder="e.g. 123456789" value="${escapeHtml(state.adminSettings.binanceUid || '')}" />
        </div>
        <div>
          <label class="field-label" for="set-bdt">Bangladeshi Taka Number (bKash/Nagad)</label>
          <input id="set-bdt" class="field-input" value="${escapeHtml(state.adminSettings.bdtPaymentNumber)}" />
        </div>
        <div>
          <div class="field-label" style="margin-bottom:6px;">Deposit Transfer Type (Shown on Number)</div>
          <div class="tab-row" id="set-bdt-type-group">
            ${BDT_PAYMENT_TYPES.map((t) => {
              const active = normalizeBdtPaymentType(state.adminSettings.bdtPaymentType) === t;
              return `<button type="button" class="tab-btn ${active ? 'active' : ''}" data-bdt-type="${escapeHtml(t)}" style="min-height:44px;">${escapeHtml(t)}</button>`;
            }).join('')}
          </div>
        </div>
        <div>
          <label class="field-label" for="set-pin">Admin PIN (min 4 digits)</label>
          <input id="set-pin" class="field-input" maxlength="8" value="${escapeHtml(state.adminSettings.adminPin)}" />
        </div>
        <button class="gold-btn full-width" id="save-admin-settings">Save Settings</button>
        <hr style="border:none;border-top:1px solid rgba(52,211,153,0.28);margin:6px 0;" />
        <div>
          <label class="field-label" for="set-notice">📢 Lobby Notice (Shown to All Players)</label>
          <textarea id="set-notice" class="field-input" rows="3" maxlength="200" placeholder="e.g. আজ রাত ৯টায় টুর্নামেন্ট শুরু হবে!" style="resize:vertical;font-family:inherit;">${escapeHtml(state.adminSettings.lobbyNotice || '')}</textarea>
          <div id="set-notice-count" style="font-size:11px;color:var(--emerald-soft);opacity:0.75;text-align:right;margin-top:4px;">${(state.adminSettings.lobbyNotice || '').length}/200</div>
        </div>
        <div class="tab-row">
          <button class="outline-btn" id="clear-admin-notice" style="min-height:44px;color:var(--urgent-light);">Clear</button>
          <button class="emerald-btn" id="publish-admin-notice" style="min-height:44px;">📢 Publish Notice</button>
        </div>
      `}
    `);
    $('adm-tab-req').onclick = () => { state.adminTab = 0; openAdminPanelModal(); };
    $('adm-tab-wdr').onclick = () => { state.adminTab = 1; openAdminPanelModal(); };
    $('adm-tab-set').onclick = () => { state.adminTab = 2; openAdminPanelModal(); };
    document.querySelectorAll('[data-approve]').forEach((b) => {
      b.onclick = () => {
        const req = state.deposits.find((d) => d.id === b.dataset.approve && d.status === 'PENDING');
        if (!req) return;
        req.status = 'APPROVED';
        const addedUsdt = req.currency === 'USDT' ? req.amount : bdtToUsdt(req.amount);
        state.wallet.usdt += addedUsdt;
        let refSuffix = '';
        const matchedRef = state.referralRecords.find(
          (rec) => rec.status === 'PENDING_DEPOSIT' && rec.referredUserName.toLowerCase() === String(req.userName || '').toLowerCase()
        );
        if (matchedRef) {
          matchedRef.status = 'REWARDED';
          matchedRef.rewardedAt = Date.now();
          const bdtBonus = matchedRef.bonusBdt || REFERRAL_BONUS_BDT;
          const myCode = state.user?.referralCode || '';
          if (myCode && myCode.toUpperCase() === matchedRef.referrerCode.toUpperCase()) {
            state.wallet.usdt += bdtToUsdt(bdtBonus);
            refSuffix = ` • +৳${Math.round(bdtBonus)} referral bonus added!`;
          } else {
            state.pendingReferralCreditsBdt[matchedRef.referrerCode] = (state.pendingReferralCreditsBdt[matchedRef.referrerCode] || 0) + bdtBonus;
            refSuffix = ` • Inviter ${matchedRef.referrerCode} earned +৳${Math.round(bdtBonus)}!`;
          }
        }
        state.wallet.bdt = usdtToBdt(state.wallet.usdt);
        state.wallet.activeCurrency = req.currency;
        saveStore();
        Sound.win();
        showToast((req.currency === 'BDT'
          ? `Approved: ৳${Math.round(req.amount)} converted to +$${addedUsdt.toFixed(2)} USDT (1 USDT = ৳${BDT_PER_USDT})`
          : `Approved: +$${req.amount.toFixed(2)} USDT`) + refSuffix);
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
        showToast('Request rejected');
        if (state.screen === 'LOBBY') renderLobby();
        renderLoginBadges();
        openAdminPanelModal();
      };
    });
    document.querySelectorAll('[data-approve-wdr]').forEach((b) => {
      b.onclick = () => {
        const req = state.withdraws.find((w) => w.id === b.dataset.approveWdr && w.status === 'PENDING');
        if (!req) return;
        req.status = 'APPROVED';
        saveStore();
        Sound.win();
        showToast(`Withdrawal approved: ${req.currency === 'BDT' ? `৳${Math.round(req.amount)}` : `$${req.amount.toFixed(2)} USDT`} (Demo)`);
        if (state.screen === 'LOBBY') renderLobby();
        renderLoginBadges();
        openAdminPanelModal();
      };
    });
    document.querySelectorAll('[data-reject-wdr]').forEach((b) => {
      b.onclick = () => {
        const req = state.withdraws.find((w) => w.id === b.dataset.rejectWdr && w.status === 'PENDING');
        if (!req) return;
        req.status = 'REJECTED';
        const refundUsdt = req.currency === 'USDT' ? req.amount : bdtToUsdt(req.amount);
        state.wallet.usdt += refundUsdt;
        state.wallet.bdt = usdtToBdt(state.wallet.usdt);
        saveStore();
        showToast(`Withdrawal rejected — refunded ${req.currency === 'BDT' ? `৳${Math.round(req.amount)} (+$${refundUsdt.toFixed(2)} USDT)` : `$${req.amount.toFixed(2)} USDT`}`);
        if (state.screen === 'LOBBY') renderLobby();
        renderLoginBadges();
        openAdminPanelModal();
      };
    });
    let selectedBdtType = normalizeBdtPaymentType(state.adminSettings.bdtPaymentType);
    document.querySelectorAll('[data-bdt-type]').forEach((btn) => {
      btn.onclick = () => {
        selectedBdtType = normalizeBdtPaymentType(btn.dataset.bdtType);
        document.querySelectorAll('[data-bdt-type]').forEach((b) => {
          b.classList.toggle('active', b.dataset.bdtType === selectedBdtType);
        });
      };
    });
    const saveBtn = $('save-admin-settings');
    if (saveBtn) {
      saveBtn.onclick = () => {
        const u = $('set-usdt').value.trim();
        const uidEl = $('set-binance-uid');
        const uid = uidEl ? uidEl.value.trim() : (state.adminSettings.binanceUid || '');
        const b = $('set-bdt').value.trim();
        const p = $('set-pin').value.trim();
        if (u) state.adminSettings.usdtWalletAddress = u;
        state.adminSettings.binanceUid = uid;
        if (b) state.adminSettings.bdtPaymentNumber = b;
        state.adminSettings.bdtPaymentType = selectedBdtType;
        let pinChanged = false;
        if (/^\d{4,8}$/.test(p)) {
          pinChanged = p !== state.adminSettings.adminPin;
          state.adminSettings.adminPin = p;
          state.adminSettings.hasCustomPin = true;
        }
        saveStore();
        Sound.ready();
        showToast(pinChanged ? 'Settings & custom Admin PIN saved!' : `Admin settings saved (${selectedBdtType})`);
      };
    }
    const noticeInput = $('set-notice');
    const noticeCount = $('set-notice-count');
    if (noticeInput && noticeCount) {
      noticeInput.oninput = () => {
        noticeCount.textContent = `${noticeInput.value.length}/200`;
      };
    }
    const publishNoticeBtn = $('publish-admin-notice');
    if (publishNoticeBtn && noticeInput) {
      publishNoticeBtn.onclick = () => {
        if (!isAdminUser()) return;
        const clean = noticeInput.value.trim().slice(0, 200);
        state.adminSettings.lobbyNotice = clean;
        saveStore();
        Sound.ready();
        if (state.screen === 'LOBBY') renderLobby();
        showToast(clean ? 'Lobby notice published!' : 'Lobby notice cleared!');
      };
    }
    const clearNoticeBtn = $('clear-admin-notice');
    if (clearNoticeBtn && noticeInput) {
      clearNoticeBtn.onclick = () => {
        if (!isAdminUser()) return;
        noticeInput.value = '';
        if (noticeCount) noticeCount.textContent = '0/200';
        state.adminSettings.lobbyNotice = '';
        saveStore();
        if (state.screen === 'LOBBY') renderLobby();
        showToast('Lobby notice cleared!');
      };
    }
  }

  function openRulesModal() {
    openModal(`
      <div class="row-between">
        <div class="modal-title">Hazari Game Rules</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <p style="font-size:13px;">Arrange your 13 cards into 4 groups: <strong>3 • 3 • 3 • 4</strong>. Tap one card, then another, to reorder them.</p>
      <div class="req-card">
        <div>1. <strong>Troy</strong> — 3 cards of the same rank</div>
        <div>2. <strong>Color Run</strong> — 3 consecutive cards of same suit (A-K-Q high, A-2-3 low)</div>
        <div>3. <strong>Run</strong> — 3 consecutive mixed-suit cards (A-K-Q high, A-2-3 low)</div>
        <div>4. <strong>Color</strong> — 3 cards of the same suit (strongest color wins)</div>
        <div>5. <strong>Pair</strong> — 2 cards of the same rank + 1 kicker</div>
        <div>6. <strong>Indi</strong> — Ranked by highest card</div>
      </div>
      <p style="font-size:13px;color:var(--gold-light);">• A, K, Q, J, 10 = 10 pts • 9–2 = 5 pts • First to 1000 wins!</p>
      <button class="gold-btn full-width" data-close>Got it!</button>
    `);
  }

  function openScoreboardModal(isTransition = false) {
    const ordered = [...state.seats].sort((a, b) => a.index - b.index);
    const humanSeat = ordered.find((s) => s.isHuman);
    const humanRank = humanSeat
      ? ordered.filter((s) => s.totalScore > humanSeat.totalScore).length + 1
      : 1;
    const placeLabels = ['', 'First Place', 'Second Place', 'Third Place', 'Fourth Place'];
    const placeLabel = placeLabels[humanRank] || 'Fourth Place';
    const headerTitle = isTransition
      ? `Score - ${placeLabel} • R${E.toBengaliDigits(state.roundNumber)}`
      : `Score - ${placeLabel}`;
    const topTotal = Math.max(0, ...ordered.map((s) => s.totalScore));

    const completedRows = (state.roundHistory || []).map((rec) => {
      return ordered.map((s, idx) => {
        const entry = rec.points && rec.points[idx];
        return entry ? entry.pts : 0;
      });
    });
    const currentRecorded = (state.roundHistory || []).some((rec) => rec.round === state.roundNumber);
    const scoreRows = (!currentRecorded && ordered.some((s) => s.roundPoints > 0))
      ? [...completedRows, ordered.map((s) => s.roundPoints)]
      : completedRows;

    openModal(`
      <div class="sb-header">${headerTitle}</div>
      <div class="sb-names">
        ${ordered.map((s) => `
          <div class="sb-cell ${s.isHuman ? 'is-human' : ''}">${escapeHtml(s.isHuman ? 'You' : s.name)}</div>
        `).join('')}
      </div>
      <div class="sb-body-wrap">
        <div class="sb-body">
          ${scoreRows.length === 0
            ? `<div class="sb-empty">No rounds scored yet</div>`
            : scoreRows.map((row) => `
              <div class="sb-row">
                ${row.map((pts) => `<div class="sb-cell">${E.toBengaliDigits(pts)}</div>`).join('')}
              </div>
            `).join('')}
        </div>
        <div class="sb-length-label">Game Length : 1000</div>
      </div>
      <div class="sb-totals">
        ${ordered.map((s) => `
          <div class="sb-cell ${topTotal > 0 && s.totalScore === topTotal ? 'is-leader' : ''}">${E.toBengaliDigits(s.totalScore)}</div>
        `).join('')}
      </div>
      ${isTransition ? `
        <div class="sb-transition">
          <div class="countdown-chip" id="round-countdown-chip">Next round in ${E.toBengaliDigits(state.roundCountdown)}s...</div>
          <button class="gold-btn" id="next-round-btn">Start Next Round</button>
        </div>
      ` : `<button class="sb-close-btn" data-close aria-label="Close scoreboard">✕</button>`}
    `, 'scoreboard-card');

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
      <div class="champion-header">
        <div class="champion-trophy" aria-hidden="true">🏆</div>
        <div style="flex:1;min-width:0;">
          <div class="modal-title" style="font-size:18px;line-height:1.2;">${escapeHtml(leader.name)}${leader.isHuman ? ' (You)' : ''} — Champion!</div>
          <div style="font-size:12px;color:var(--emerald-soft);font-weight:700;">Final Score: ${E.toBengaliDigits(leader.totalScore)} pts</div>
        </div>
        <button class="champion-close-btn" id="champ-close-lobby" title="Back to Lobby" aria-label="Back to Lobby">✕</button>
      </div>
      ${state.prizeWon > 0 ? `<div style="text-align:center;padding:6px 10px;border-radius:10px;background:rgba(245,158,11,0.18);border:1px solid var(--gold-glow);color:var(--gold-light);font-weight:800;font-size:12px;">Won: +$${state.prizeWon.toFixed(2)} USDT (৳${ADMIN_FEE_BDT} admin fee deducted)</div>` : ''}
      <div class="champion-list">
        ${sorted.map((s, i) => `
          <div class="score-row ${i === 0 ? 'leader' : ''}" style="padding:7px 12px;font-size:13px;">
            <span>${E.toBengaliDigits(i + 1)}. ${escapeHtml(s.name)}${s.isHuman ? ' (You)' : ''}</span>
            <strong style="color:var(--gold-light);">${E.toBengaliDigits(s.totalScore)} pts</strong>
          </div>
        `).join('')}
      </div>
      <div class="tab-row">
        <button class="emerald-btn" id="champ-lobby" style="min-height:46px;">← Back to Lobby</button>
        <button class="gold-btn" id="champ-rematch" style="min-height:46px;">Play Again</button>
      </div>
    `, 'champion-card');
    const goLobby = () => { clearGameTimers(); closeModal(); showScreen('LOBBY'); };
    $('champ-lobby').onclick = goLobby;
    $('champ-close-lobby').onclick = goLobby;
    $('champ-rematch').onclick = () => {
      if (state.gameMode === 'ONLINE_BET') {
        if (state.wallet.usdt < state.tableBet) {
          closeModal();
          showScreen('LOBBY');
          showToast('Insufficient demo USDT balance for a rematch');
          return;
        }
        state.wallet.usdt = Math.max(0, state.wallet.usdt - state.tableBet);
        state.wallet.bdt = usdtToBdt(state.wallet.usdt);
        saveStore();
      }
      startMatch(state.gameMode, state.tableBet);
    };
  }

  function openDeleteConfirmModal() {
    openModal(`
      <div class="modal-title">Delete data and account?</div>
      <p style="font-size:14px;color:var(--emerald-soft);">This will erase your local profile, demo wallet balance, and deposit history.</p>
      <div class="tab-row">
        <button class="outline-btn" data-close>Cancel</button>
        <button class="gold-btn" style="background:linear-gradient(135deg,#ef4444,#b91c1c);color:#fff;" id="confirm-delete-btn">Delete</button>
      </div>
    `);
    $('confirm-delete-btn').onclick = () => {
      clearGameTimers();
      localStorage.removeItem(STORAGE_KEY);
      state.user = null;
      state.lobbyTab = 'free';
      state.wallet = { usdt: 0.0, bdt: 0.0, activeCurrency: null };
      state.deposits = [];
      state.withdraws = [];
      state.adminSettings = { ...DEFAULT_ADMIN };
      state.registeredAccountsByPhone = {};
      state.soundEnabled = true;
      Sound.enabled = true;
      closeModal();
      showScreen('LOGIN');
      showToast('All local data and account info have been deleted.');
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
  const setLoginError = (msg) => {
    const errEl = $('login-error-msg');
    if (!errEl) return;
    errEl.textContent = msg || '';
    errEl.classList.toggle('hidden', !msg);
  };

  const countrySelectEl = $('login-country-code');
  const syncPhonePlaceholder = () => {
    const opt = countrySelectEl?.selectedOptions?.[0];
    const phoneInp = $('login-phone-input');
    if (opt && phoneInp) {
      phoneInp.placeholder = opt.dataset.example || 'Phone number';
    }
  };
  if (countrySelectEl) {
    countrySelectEl.onchange = () => {
      syncPhonePlaceholder();
      setLoginError('');
    };
    syncPhonePlaceholder();
  }

  const handlePhoneLogin = () => {
    const rawName = $('login-name-input')?.value || '';
    const rawPhone = $('login-phone-input')?.value || '';
    const selectedOpt = countrySelectEl?.selectedOptions?.[0];
    const dialCode = selectedOpt?.value || '+880';
    const countryName = selectedOpt?.dataset?.country || 'Bangladesh';
    const countryFlag = selectedOpt?.dataset?.flag || '🇧🇩';
    const cleanName = rawName.trim().replace(/\s+/g, ' ').slice(0, 30);
    if (cleanName.length < 2) {
      setLoginError('Please enter your name (at least 2 characters).');
      return;
    }
    const normPhone = combinePhoneWithDialCode(dialCode, rawPhone);
    if (!isValidPhone(normPhone)) {
      setLoginError('Please enter a valid phone number with country code.');
      return;
    }
    const registry = state.registeredAccountsByPhone || {};
    const existingAcc = registry[normPhone];
    const isNew = !existingAcc;
    if (existingAcc && existingAcc.name.toLowerCase() !== cleanName.toLowerCase()) {
      setLoginError('This phone number is already registered with another name. Only 1 account is allowed per phone number.');
      return;
    }
    const resolvedName = existingAcc ? existingAcc.name : cleanName;
    if (isNew) {
      registry[normPhone] = { phone: normPhone, name: resolvedName, createdAt: Date.now() };
      state.registeredAccountsByPhone = registry;
    }
    setLoginError('');
    state.user = {
      name: resolvedName,
      phone: normPhone,
      email: null,
      isGuest: false,
      country: countryName,
      countryFlag,
      photoDataUrl: null,
    };
    const myCode = ensureUserReferralCode(state.user);
    const bonusMsg = claimPendingReferralBonus(myCode);
    const gotDaily = applyDailyBonusIfEligible(state.user);
    state.lobbyTab = 'free';
    saveStore();
    Sound.ready();
    showScreen('LOBBY');
    const greeting = isNew ? `Account registered! Welcome, ${resolvedName}!` : `Welcome back, ${resolvedName}!`;
    if (bonusMsg && gotDaily) showToast(`${bonusMsg} • Daily Bonus: +৳1!`);
    else if (bonusMsg) showToast(bonusMsg);
    else if (gotDaily) showToast(`${greeting} Daily Bonus: +৳1 added to balance!`);
    else showToast(greeting);
  };

  const phoneLoginBtn = $('btn-phone-login');
  if (phoneLoginBtn) phoneLoginBtn.onclick = handlePhoneLogin;
  ['login-name-input', 'login-phone-input'].forEach((id) => {
    const inp = $(id);
    if (inp) {
      inp.oninput = () => setLoginError('');
      inp.onkeydown = (e) => { if (e.key === 'Enter') handlePhoneLogin(); };
    }
  });

  $('btn-guest-login').onclick = () => {
    setLoginError('');
    state.user = {
      name: 'Guest Player',
      phone: null,
      email: null,
      isGuest: true,
      country: state.user?.country || 'Bangladesh',
      countryFlag: state.user?.countryFlag || '🇧🇩',
      photoDataUrl: state.user?.photoDataUrl || null,
    };
    const myCode = ensureUserReferralCode(state.user);
    const bonusMsg = claimPendingReferralBonus(myCode);
    state.lobbyTab = 'free';
    saveStore();
    Sound.tap();
    showScreen('LOBBY');
    if (bonusMsg) showToast(bonusMsg);
  };
  const loginAdminBtn = $('login-admin-btn');
  if (loginAdminBtn) loginAdminBtn.onclick = () => openAdminPinModal();

  const dailyBonusBtn = $('daily-bonus-claim-btn');
  if (dailyBonusBtn) {
    dailyBonusBtn.onclick = () => {
      if (!isRegisteredMember(state.user)) {
        showToast('Daily ৳1 bonus is only for registered accounts, not Guest mode.');
        return;
      }
      if (applyDailyBonusIfEligible(state.user)) {
        const b = getDailyBonusForUser(state.user);
        Sound.ready();
        renderLobby();
        showToast(`Daily Login Bonus: +৳1 added to balance! (Day ${b.streakDays} streak)`);
      } else {
        showToast("Today's ৳1 bonus is already claimed. Come back tomorrow!");
      }
    };
  }

  const handleLogout = () => {
    clearGameTimers();
    state.user = null;
    state.lobbyTab = 'free';
    saveStore();
    showScreen('LOGIN');
  };

  $('lobby-rules-btn').onclick = openRulesModal;
  $('lobby-sound-btn').onclick = () => {
    state.soundEnabled = !state.soundEnabled;
    Sound.enabled = state.soundEnabled;
    saveStore();
    renderLobby();
  };
  $('lobby-admin-btn').onclick = () => openAdminPinModal();
  $('lobby-logout-btn').onclick = handleLogout;
  $('account-logout-btn').onclick = handleLogout;
  $('lobby-deposit-btn').onclick = () => {
    state.depositCurrency = state.wallet.activeCurrency || 'USDT';
    openDepositModal();
  };
  const lobbyWdrBtn = $('lobby-withdraw-btn');
  if (lobbyWdrBtn) {
    lobbyWdrBtn.onclick = () => {
      state.withdrawCurrency = state.wallet.activeCurrency || 'USDT';
      openWithdrawModal();
    };
  }
  $('btn-delete-data').onclick = openDeleteConfirmModal;

  const profileTrigger = $('lobby-profile-trigger');
  if (profileTrigger) {
    profileTrigger.onclick = () => switchLobbyTab('account');
    profileTrigger.onkeydown = (e) => {
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        switchLobbyTab('account');
      }
    };
  }

  document.querySelectorAll('[data-lobby-tab]').forEach((btn) => {
    btn.onclick = () => switchLobbyTab(btn.dataset.lobbyTab);
  });

  $('account-save-name-btn').onclick = () => {
    const input = $('account-name-input');
    const newName = (input?.value || '').trim().slice(0, 32);
    if (!newName) {
      showToast('Please enter a valid player name');
      return;
    }
    if (!state.user) return;
    const oldKey = accountKeyFor(state.user);
    state.user.name = newName;
    if (state.user.phone) {
      const np = normalizePhone(state.user.phone);
      if (state.registeredAccountsByPhone && state.registeredAccountsByPhone[np]) {
        state.registeredAccountsByPhone[np].name = newName;
      }
    }
    state.referralRecords.forEach((rec) => {
      if (rec.referredAccountKey === oldKey && rec.status === 'PENDING_DEPOSIT') {
        rec.referredUserName = newName;
      }
    });
    saveStore();
    Sound.ready();
    renderLobby();
    showToast('Player name updated');
  };

  const copyRefBtn = $('copy-referral-btn');
  if (copyRefBtn) {
    copyRefBtn.onclick = () => {
      const code = ensureUserReferralCode(state.user);
      navigator.clipboard?.writeText(code).catch(() => {});
      showToast(`Invite code copied: ${code}`);
    };
  }
  const shareRefBtn = $('share-referral-btn');
  if (shareRefBtn) {
    shareRefBtn.onclick = () => {
      const code = ensureUserReferralCode(state.user);
      const text = `Join me on Hazari Pro! Use my invite code ${code} when signing up. Once you complete your first deposit, I earn a ৳5 demo bonus!`;
      if (navigator.share) {
        navigator.share({ title: 'Hazari Pro Invite', text }).catch(() => {});
      } else {
        navigator.clipboard?.writeText(code).catch(() => {});
        showToast(`Invite code copied: ${code}`);
      }
    };
  }
  const applyRefBtn = $('apply-referral-btn');
  if (applyRefBtn) {
    applyRefBtn.onclick = () => {
      if (!state.user) return;
      const input = $('referral-code-input');
      const code = input?.value || '';
      const err = applyReferralCodeInternal(code, state.user);
      if (err) {
        showToast(err);
      } else {
        if (input) input.value = '';
        Sound.ready();
        renderLobby();
        showToast(`Invite code ${normalizeRefCode(code)} applied! Your inviter gets ৳5 once your first deposit is approved.`);
      }
    };
  }

  $('account-country-select').onchange = (e) => {
    if (!state.user) return;
    const [country = 'Bangladesh', flag = '🇧🇩'] = String(e.target.value || '').split('|');
    state.user.country = country;
    state.user.countryFlag = flag;
    saveStore();
    Sound.tap();
    renderLobby();
    showToast(`Country set to ${country}`);
  };

  $('account-photo-input').onchange = (e) => {
    const file = e.target.files?.[0];
    if (!file || !state.user) return;
    if (!file.type.startsWith('image/')) {
      showToast('Please select an image file');
      e.target.value = '';
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const maxDim = 180;
        const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
        const w = Math.max(1, Math.round(img.width * scale));
        const h = Math.max(1, Math.round(img.height * scale));
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          showToast('Could not process image');
          return;
        }
        ctx.drawImage(img, 0, 0, w, h);
        try {
          state.user.photoDataUrl = canvas.toDataURL('image/jpeg', 0.82);
          saveStore();
          Sound.ready();
          renderLobby();
          showToast('Profile photo updated');
        } catch (_) {
          showToast('Could not save profile photo');
        }
      };
      img.onerror = () => showToast('Could not load selected image');
      img.src = String(reader.result || '');
    };
    reader.readAsDataURL(file);
    e.target.value = '';
  };

  $('account-remove-photo-btn').onclick = () => {
    if (!state.user) return;
    state.user.photoDataUrl = null;
    saveStore();
    Sound.tap();
    renderLobby();
    showToast('Profile photo removed');
  };

  $('btn-start-free').onclick = () => startMatch('FREE', 0);
  document.querySelectorAll('.bet-pill').forEach((btn) => {
    btn.onclick = () => {
      state.selectedBet = Number(btn.dataset.bet);
      Sound.tap();
      renderLobby();
    };
  });
  function openBetTablesWebModal() {
    const bdtStake = Math.round(usdtToBdt(state.selectedBet));
    openModal(`
      <div class="row-between">
        <div class="modal-title">Open Bet Tables</div>
        <button class="icon-circle" data-close>✕</button>
      </div>
      <div class="addr-box" style="flex-direction:column;align-items:flex-start;gap:4px;">
        <div style="font-size:12px;font-weight:700;color:#38bdf8;">🌐 Real-Time 4-Player Online Tables</div>
        <p style="font-size:12px;color:var(--emerald-soft);margin:0;">
          Live rooms showing open 1/4, 2/4, 3/4 tables, player search, and auto-matching run inside the Android app (Google Sign-In required).
        </p>
        <a href="./hazari-pro.apk" download="hazari-pro.apk" class="cyan-btn full-width" style="text-decoration:none;margin-top:6px;">⬇ Open Live Tables in Android App</a>
      </div>
      <div class="req-card">
        <div class="row-between">
          <strong style="color:var(--gold-light);">$${state.selectedBet.toFixed(2)} USDT Table (≈ ৳${bdtStake})</strong>
          <span style="color:var(--emerald-bright);font-weight:700;font-size:12px;">Win: $${netBetPrizeUsdt(state.selectedBet).toFixed(2)} (৳${ADMIN_FEE_BDT} fee)</span>
        </div>
        <p style="font-size:11px;color:var(--emerald-soft);margin:0;">
          Want to practice in your browser right now? Start a local virtual/demo match against 3 bots.
        </p>
        <button id="web-start-demo-bet-btn" class="gold-btn full-width">⚡ Play Demo Bet vs Bots</button>
      </div>
    `);
    const demoBtn = $('web-start-demo-bet-btn');
    if (demoBtn) {
      demoBtn.onclick = () => {
        if (state.wallet.usdt < state.selectedBet) {
          showToast('Insufficient demo USDT balance! Please make a deposit.');
          openDepositModal();
          return;
        }
        state.wallet.usdt = Math.max(0, state.wallet.usdt - state.selectedBet);
        state.wallet.bdt = usdtToBdt(state.wallet.usdt);
        saveStore();
        closeModal();
        showToast(state.wallet.activeCurrency === 'BDT'
          ? `Joined demo table: -$${state.selectedBet.toFixed(2)} USDT (≈ ৳${bdtStake})`
          : `Joined demo table: -$${state.selectedBet.toFixed(2)} Demo USDT`);
        startMatch('ONLINE_BET', state.selectedBet);
      };
    }
  }

  $('btn-start-baji').onclick = () => openBetTablesWebModal();

  const CHAT_STORE_KEY = 'hazari_pro_room_chat_v1';
  const loadWebChat = () => {
    try {
      const parsed = JSON.parse(localStorage.getItem(CHAT_STORE_KEY) || '[]');
      return Array.isArray(parsed) ? parsed.slice(-50) : [];
    } catch (_) {
      return [];
    }
  };
  const saveWebChat = (list) => {
    try {
      localStorage.setItem(CHAT_STORE_KEY, JSON.stringify(list.slice(-50)));
    } catch (_) {}
  };
  state.roomChatMessages = loadWebChat();
  state.unreadChatCount = 0;
  state.chatModalOpen = false;

  function renderWebChatMessages() {
    const box = $('web-chat-list');
    if (!box) return;
    const msgs = state.roomChatMessages || [];
    const myName = state.user?.name || 'You';
    if (!msgs.length) {
      box.innerHTML = `<div style="text-align:center;color:var(--emerald-soft);opacity:0.8;font-size:13px;padding:18px 8px;">No messages yet. Say hello to everyone at the table!</div>`;
      return;
    }
    box.innerHTML = msgs.map((m) => {
      const isMine = m.senderName === myName;
      return `
        <div style="display:flex;justify-content:${isMine ? 'flex-end' : 'flex-start'};margin-bottom:6px;">
          <div style="max-width:82%;padding:6px 10px;border-radius:12px;background:${isMine ? 'rgba(4,120,87,0.72)' : 'rgba(6,40,28,0.85)'};border:1px solid ${isMine ? 'rgba(52,211,153,0.65)' : 'rgba(217,119,6,0.35)'};">
            <div style="font-size:10px;font-weight:700;color:${isMine ? 'var(--emerald-bright)' : 'var(--gold-light)'};">${isMine ? 'You' : escapeHtml(m.senderName || 'Player')}</div>
            <div style="font-size:13px;color:#fff;word-break:break-word;">${escapeHtml(m.text || '')}</div>
          </div>
        </div>
      `;
    }).join('');
    box.scrollTop = box.scrollHeight;
  }

  function sendWebChat(raw) {
    const text = String(raw || '').trim().slice(0, 160);
    if (!text) return;
    const msg = {
      id: `${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
      senderName: (state.user?.name || 'Player').slice(0, 30),
      text,
      createdAt: Date.now(),
    };
    state.roomChatMessages = [...(state.roomChatMessages || []), msg].slice(-50);
    saveWebChat(state.roomChatMessages);
    Sound.cardTap();
    renderWebChatMessages();
  }

  function openRoomChatModal() {
    state.unreadChatCount = 0;
    state.chatModalOpen = true;
    renderGame();
    openModal(`
      <div class="row-between">
        <div class="modal-title" style="display:flex;align-items:center;gap:8px;">
          <span>💬 Table Chat</span>
          <span style="font-size:10px;padding:2px 8px;border-radius:999px;background:rgba(0,0,0,0.45);border:1px solid rgba(52,211,153,0.6);color:var(--emerald-bright);">${state.gameMode === 'ONLINE_BET' ? 'Betting' : 'Online'}</span>
        </div>
        <button class="icon-circle" data-close id="web-chat-close">✕</button>
      </div>
      <div id="web-chat-list" style="min-height:150px;max-height:240px;overflow-y:auto;padding:10px;border-radius:12px;background:rgba(0,0,0,0.38);border:1px solid rgba(52,211,153,0.35);"></div>
      <div style="display:flex;gap:6px;overflow-x:auto;padding:2px 0;">
        ${['Good luck!', 'Nice hand!', 'Hurry up!', 'GG!'].map((p) => `<button type="button" class="outline-btn" data-quick-chat="${escapeHtml(p)}" style="min-height:36px;padding:4px 10px;font-size:11px;white-space:nowrap;">${escapeHtml(p)}</button>`).join('')}
      </div>
      <div style="display:flex;gap:8px;align-items:center;">
        <input id="web-chat-input" class="field-input" maxlength="160" placeholder="Write a message..." style="flex:1;" autocomplete="off" />
        <button id="web-chat-send" class="gold-btn" style="min-height:44px;padding:0 16px;">Send</button>
      </div>
    `);
    renderWebChatMessages();
    const closeBtn = $('web-chat-close');
    if (closeBtn) closeBtn.onclick = () => { state.chatModalOpen = false; closeModal(); };
    const input = $('web-chat-input');
    const sendBtn = $('web-chat-send');
    const submit = () => {
      if (!input) return;
      sendWebChat(input.value);
      input.value = '';
    };
    if (sendBtn) sendBtn.onclick = submit;
    if (input) input.onkeydown = (e) => { if (e.key === 'Enter') submit(); };
    document.querySelectorAll('[data-quick-chat]').forEach((b) => {
      b.onclick = () => sendWebChat(b.dataset.quickChat);
    });
  }

  window.addEventListener('storage', (e) => {
    if (e.key === CHAT_STORE_KEY) {
      const next = loadWebChat();
      const added = Math.max(0, next.length - (state.roomChatMessages?.length || 0));
      state.roomChatMessages = next;
      if (state.chatModalOpen) {
        state.unreadChatCount = 0;
        renderWebChatMessages();
      } else if (added > 0 && state.screen === 'GAME' && (state.gameMode === 'ONLINE_PRO' || state.gameMode === 'ONLINE_BET')) {
        state.unreadChatCount = Math.min(99, (state.unreadChatCount || 0) + added);
        Sound.cardTap();
        renderGame();
      }
    }
  });

  const gameChatBtn = $('game-chat-btn');
  if (gameChatBtn) gameChatBtn.onclick = () => openRoomChatModal();

  function leaveGameToLobby() {
    clearGameTimers();
    state.chatModalOpen = false;
    state.unreadChatCount = 0;
    closeModal();
    showScreen('LOBBY');
  }

  function openLeaveGameConfirmModal() {
    const isBetMatch = state.gameMode === 'ONLINE_BET' && state.tableBet > 0;
    const msg = isBetMatch
      ? `Are you sure you want to leave this match? Your bet stake of $${state.tableBet.toFixed(2)} USDT will not be refunded.`
      : 'Are you sure you want to leave this match? Your current game progress will be lost.';
    openModal(`
      <div class="modal-title" style="color:${isBetMatch ? '#fca5a5' : 'var(--gold-light)'};">Leave Game?</div>
      <p style="font-size:14px;color:var(--emerald-soft);text-align:center;line-height:1.45;">${msg}</p>
      <div class="tab-row">
        <button class="outline-btn" id="cancel-leave-game-btn" style="min-height:48px;">Stay in Game</button>
        <button class="gold-btn" style="background:linear-gradient(135deg,#ef4444,#b91c1c);color:#fff;min-height:48px;" id="confirm-leave-game-btn">Leave Game</button>
      </div>
    `);
    $('cancel-leave-game-btn').onclick = () => closeModal();
    $('confirm-leave-game-btn').onclick = leaveGameToLobby;
  }

  $('game-back-btn').onclick = () => {
    if (state.phase === 'MATCH_OVER') {
      leaveGameToLobby();
    } else {
      openLeaveGameConfirmModal();
    }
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
