package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminSettings
import com.example.data.AppScreen
import com.example.data.DepositRequest
import com.example.data.DepositStatus
import com.example.data.GameMode
import com.example.data.GamePhase
import com.example.data.HazariStorage
import com.example.data.HazariUiState
import com.example.data.ProMatchmakingRepository
import com.example.data.ProRoom
import com.example.data.RoundScoreRecord
import com.example.data.UserProfile
import com.example.data.cardFromId
import com.example.data.formatUsdt
import com.example.game.HazariEngine
import com.example.game.PlayerSeat
import com.example.game.SoundManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class HazariViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = HazariStorage(application)
    private val sound = SoundManager()

    private val matchmakingRepo: ProMatchmakingRepository? by lazy {
        try {
            ProMatchmakingRepository(getApplication())
        } catch (e: Exception) {
            Log.e("HazariVM", "Firestore repo init error", e)
            null
        }
    }

    private val _uiState = MutableStateFlow(HazariUiState())
    val uiState: StateFlow<HazariUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var showdownJob: Job? = null
    private var botReadyJob: Job? = null
    private var roomObserverJob: Job? = null
    private var toastJob: Job? = null
    private var roundAutoAdvanceJob: Job? = null
    private var scoreNoteJob: Job? = null

    private var activeOnlineRoundKey: String? = null
    private var showdownStartedForRoundKey: String? = null

    init {
        val savedUser = runCatching { storage.loadUser() }.getOrNull()
        val savedWallet = runCatching { storage.loadWallet() }.getOrDefault(com.example.data.WalletState())
        val savedSound = runCatching { storage.loadSoundEnabled() }.getOrDefault(true)
        val savedAdmin = runCatching { storage.loadAdminSettings() }.getOrDefault(AdminSettings())
        val savedDeposits = runCatching { storage.loadDeposits() }.getOrDefault(emptyList())

        sound.enabled = savedSound

        val initialUser = savedUser?.takeIf { it.name.isNotBlank() }

        _uiState.update {
            it.copy(
                user = initialUser,
                isFirebaseSignedIn = false,
                screen = if (initialUser != null) AppScreen.LOBBY else AppScreen.LOGIN,
                wallet = savedWallet,
                soundEnabled = savedSound,
                adminSettings = savedAdmin,
                depositRequests = savedDeposits
            )
        }

        // Check existing Firebase session off the main thread so startup never blocks input
        viewModelScope.launch {
            val firebaseUser = withContext(Dispatchers.IO) {
                runCatching { Firebase.auth.currentUser }.getOrNull()
            }
            if (firebaseUser != null) {
                val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: _uiState.value.user?.name
                    ?: firebaseUser.email?.substringBefore("@")
                    ?: "প্লেয়ার"
                val profile = UserProfile(
                    name = displayName,
                    email = firebaseUser.email,
                    isGuest = false
                )
                _uiState.update { state ->
                    if (state.screen == AppScreen.GAME) {
                        state.copy(isFirebaseSignedIn = true)
                    } else {
                        state.copy(
                            user = profile,
                            isFirebaseSignedIn = true,
                            screen = AppScreen.LOBBY
                        )
                    }
                }
            }
        }
    }

    // ==================== AUTH & PROFILE ====================

    fun onGoogleSignedIn(firebaseUser: FirebaseUser) {
        val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser.email?.substringBefore("@")
            ?: "প্লেয়ার"
        val profile = UserProfile(name = displayName, email = firebaseUser.email, isGuest = false)
        storage.saveUser(profile)
        sound.playReady()
        val wasWaitingForOnline = _uiState.value.showGoogleSignInRequiredModal
        _uiState.update {
            it.copy(
                user = profile,
                isFirebaseSignedIn = true,
                screen = AppScreen.LOBBY,
                showGoogleSignInRequiredModal = false,
                showGmailModal = false
            )
        }
        showToast("স্বাগতম, $displayName!")
        if (wasWaitingForOnline) {
            startOnlineProMatchmaking()
        }
    }

    fun openGmailModal() = _uiState.update { it.copy(showGmailModal = true) }
    fun closeGmailModal() = _uiState.update { it.copy(showGmailModal = false) }
    fun closeGoogleSignInRequiredModal() = _uiState.update { it.copy(showGoogleSignInRequiredModal = false) }

    fun submitGmailLogin(email: String, displayName: String) {
        val cleanName = displayName.trim().ifBlank { "রাফি আহমেদ" }
        val cleanEmail = email.trim().ifBlank { "player.bd@gmail.com" }
        val user = UserProfile(name = cleanName, email = cleanEmail, isGuest = false)
        storage.saveUser(user)
        sound.playReady()
        _uiState.update {
            it.copy(
                user = user,
                screen = AppScreen.LOBBY,
                showGmailModal = false
            )
        }
        showToast("স্বাগতম, $cleanName!")
    }

    fun loginAsGuest() {
        val user = UserProfile(name = "গেস্ট প্লেয়ার", email = null, isGuest = true)
        storage.saveUser(user)
        _uiState.update {
            it.copy(
                user = user,
                screen = AppScreen.LOBBY
            )
        }
        sound.playCardTap()
    }

    fun logout() {
        cancelAllRoomAndGameJobs()
        storage.saveUser(null)
        _uiState.update {
            it.copy(
                user = null,
                isFirebaseSignedIn = false,
                screen = AppScreen.LOGIN,
                showAdminPanelModal = false,
                showAdminPinModal = false,
                showDepositModal = false,
                showScoreboardModal = false,
                showScoreNote = false,
                roundSummaryCountdownSeconds = 0,
                showMatchmakingModal = false,
                showGoogleSignInRequiredModal = false,
                activeRoomId = null,
                matchmakingRoom = null
            )
        }
    }

    fun deleteAccountAndData() {
        cancelAllRoomAndGameJobs()
        storage.clearAllData()
        sound.enabled = true
        _uiState.value = HazariUiState(screen = AppScreen.LOGIN)
        showToast("সব লোকাল ডেটা ও অ্যাকাউন্ট তথ্য মুছে ফেলা হয়েছে।")
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        sound.enabled = next
        storage.saveSoundEnabled(next)
        _uiState.update { it.copy(soundEnabled = next) }
        if (next) sound.playCardTap()
    }

    // ==================== LOBBY & BET ====================

    fun selectBet(amountUsdt: Double) {
        sound.playCardTap()
        _uiState.update { it.copy(selectedBetUsdt = amountUsdt) }
    }

    fun openDepositModal() = _uiState.update { it.copy(showDepositModal = true) }
    fun closeDepositModal() = _uiState.update { it.copy(showDepositModal = false) }

    fun submitDepositRequest(currency: String, amountStr: String, txId: String) {
        val amount = amountStr.trim().toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            showToast("সঠিক পরিমাণ (Amount) লিখুন")
            return
        }
        val cleanTx = txId.trim()
        if (cleanTx.length < 4) {
            showToast("সঠিক ট্রানজেকশন আইডি (TxID) দিন")
            return
        }
        val userName = _uiState.value.user?.name ?: "প্লেয়ার"
        val req = DepositRequest(
            id = UUID.randomUUID().toString().take(8).uppercase(),
            userName = userName,
            currency = currency,
            amount = amount,
            txId = cleanTx,
            timestamp = System.currentTimeMillis(),
            status = DepositStatus.PENDING
        )
        val updated = listOf(req) + _uiState.value.depositRequests
        storage.saveDeposits(updated)
        sound.playReady()
        _uiState.update {
            it.copy(
                depositRequests = updated,
                showDepositModal = false
            )
        }
        showToast("ডিপোজিট রিকোয়েস্ট জমা হয়েছে! অ্যাডমিন অ্যাপ্রুভাল অপেক্ষমাণ।")
    }

    // ==================== ADMIN PANEL ====================

    fun openAdminPinModal() = _uiState.update {
        it.copy(showAdminPinModal = true, adminPinError = null)
    }

    fun closeAdminPinModal() = _uiState.update {
        it.copy(showAdminPinModal = false, adminPinError = null)
    }

    fun verifyAdminPin(pin: String) {
        if (pin.trim() == _uiState.value.adminSettings.adminPin) {
            sound.playReady()
            _uiState.update {
                it.copy(
                    showAdminPinModal = false,
                    showAdminPanelModal = true,
                    adminPinError = null
                )
            }
        } else {
            _uiState.update { it.copy(adminPinError = "ভুল পিন! (ডিফল্ট: 1234)") }
        }
    }

    fun closeAdminPanel() = _uiState.update { it.copy(showAdminPanelModal = false) }

    fun approveDeposit(id: String) {
        val current = _uiState.value.depositRequests
        val target = current.firstOrNull { it.id == id && it.status == DepositStatus.PENDING } ?: return
        val updatedRequests = current.map {
            if (it.id == id) it.copy(status = DepositStatus.APPROVED) else it
        }
        val oldWallet = _uiState.value.wallet
        val newWallet = if (target.currency == "USDT") {
            oldWallet.copy(usdtBalance = oldWallet.usdtBalance + target.amount)
        } else {
            oldWallet.copy(bdtBalance = oldWallet.bdtBalance + target.amount)
        }
        storage.saveDeposits(updatedRequests)
        storage.saveWallet(newWallet)
        sound.playTrickWin()
        _uiState.update {
            it.copy(
                depositRequests = updatedRequests,
                wallet = newWallet
            )
        }
        val currLabel = if (target.currency == "BDT") "৳ (BDT)" else target.currency
        showToast("অনুমোদিত: +${target.amount} $currLabel")
    }

    fun rejectDeposit(id: String) {
        val updatedRequests = _uiState.value.depositRequests.map {
            if (it.id == id && it.status == DepositStatus.PENDING) {
                it.copy(status = DepositStatus.REJECTED)
            } else it
        }
        storage.saveDeposits(updatedRequests)
        sound.playCardTap()
        _uiState.update { it.copy(depositRequests = updatedRequests) }
        showToast("রিকোয়েস্ট বাতিল করা হয়েছে")
    }

    fun updateAdminWallets(usdtAddr: String, bdtNumber: String, newPin: String) {
        val old = _uiState.value.adminSettings
        val updated = AdminSettings(
            usdtWalletAddress = usdtAddr.trim().ifBlank { old.usdtWalletAddress },
            bdtPaymentNumber = bdtNumber.trim().ifBlank { old.bdtPaymentNumber },
            adminPin = newPin.trim().takeIf { it.length >= 4 } ?: old.adminPin
        )
        storage.saveAdminSettings(updated)
        sound.playReady()
        _uiState.update { it.copy(adminSettings = updated) }
        showToast("অ্যাডমিন সেটিংস সেভ হয়েছে")
    }

    // ==================== MODALS ====================

    fun openRulesModal() = _uiState.update { it.copy(showRulesModal = true) }
    fun closeRulesModal() = _uiState.update { it.copy(showRulesModal = false) }
    fun openScoreboardModal() = _uiState.update { it.copy(showScoreboardModal = true) }
    fun closeScoreboardModal() = _uiState.update { it.copy(showScoreboardModal = false) }

    fun toggleScoreNote() {
        if (_uiState.value.showScoreNote) {
            hideScoreNote()
        } else {
            openScoreNote()
        }
    }

    fun openScoreNote() {
        scoreNoteJob?.cancel()
        _uiState.update { it.copy(showScoreNote = true) }
        scoreNoteJob = viewModelScope.launch {
            delay(2000L)
            scoreNoteJob = null
            _uiState.update { it.copy(showScoreNote = false) }
        }
    }

    fun hideScoreNote() {
        scoreNoteJob?.cancel()
        scoreNoteJob = null
        _uiState.update { it.copy(showScoreNote = false) }
    }

    // ==================== ONLINE PRO REAL-TIME MATCHMAKING ====================

    fun startOnlineProMatchmaking() {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentFirebaseUser == null) {
            _uiState.update { it.copy(showGoogleSignInRequiredModal = true) }
            return
        }

        val repo = matchmakingRepo
        if (repo == null) {
            _uiState.update {
                it.copy(
                    showMatchmakingModal = true,
                    isMatchmakingLoading = false,
                    matchmakingError = "সার্ভার কানেক্ট করা যায়নি। পুনরায় চেষ্টা করুন।"
                )
            }
            return
        }

        val displayName = currentFirebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: _uiState.value.user?.name
            ?: "প্লেয়ার"
        val initial = displayName.take(1)

        cancelAllRoomAndGameJobs()
        activeOnlineRoundKey = null
        showdownStartedForRoundKey = null

        _uiState.update {
            it.copy(
                showMatchmakingModal = true,
                isMatchmakingLoading = true,
                matchmakingError = null,
                matchmakingRoom = null,
                activeRoomId = null
            )
        }

        viewModelScope.launch {
            val result = withTimeoutOrNull(15_000L) {
                repo.findOrCreateProRoom(displayName, initial)
            }
            if (result == null) {
                _uiState.update {
                    it.copy(
                        isMatchmakingLoading = false,
                        matchmakingError = "সার্ভার সাড়া দিচ্ছে না। ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।"
                    )
                }
                return@launch
            }
            result.onSuccess { roomId ->
                _uiState.update { it.copy(activeRoomId = roomId, isMatchmakingLoading = false) }
                observeProRoom(roomId, currentFirebaseUser.uid, repo)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isMatchmakingLoading = false,
                        matchmakingError = err.localizedMessage ?: "ম্যাচমেকিং ব্যর্থ হয়েছে। ইন্টারনেট সংযোগ পরীক্ষা করুন।"
                    )
                }
            }
        }
    }

    private fun observeProRoom(
        roomId: String,
        myUid: String,
        repo: ProMatchmakingRepository
    ) {
        roomObserverJob?.cancel()
        roomObserverJob = viewModelScope.launch {
            repo.observeRoom(roomId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isMatchmakingLoading = false,
                            matchmakingError = fsError?.localizedMessage ?: "রিয়েল-টাইম সংযোগ বিচ্ছিন্ন হয়েছে।"
                        )
                    }
                }
                .collect { room ->
                    if (room == null) return@collect
                    handleProRoomSnapshot(room, myUid)
                }
        }
    }

    private fun handleProRoomSnapshot(room: ProRoom, myUid: String) {
        _uiState.update {
            it.copy(
                matchmakingRoom = room,
                isRoomHost = (room.hostUid == myUid)
            )
        }

        if (room.status == "waiting") {
            return
        }

        if (room.status == "playing" && room.playerUids.size == 4 && room.dealtDeck.size == 52) {
            val roundKey = "${room.id}_r${room.roundNumber}"
            val orderedUids = rotateUidsForLocalSeatZero(room.playerUids, myUid)
            val seatToUid = orderedUids.mapIndexed { seatIdx, uid -> seatIdx to uid }.toMap()

            // Start new round locally whenever room roundNumber advances
            if (activeOnlineRoundKey != roundKey) {
                activeOnlineRoundKey = roundKey
                showdownStartedForRoundKey = null

                val seats = orderedUids.mapIndexed { seatIdx, uid ->
                    val deckSliceIndex = room.playerUids.indexOf(uid).coerceIn(0, 3)
                    val cardIds = room.dealtDeck.subList(deckSliceIndex * 13, deckSliceIndex * 13 + 13)
                    val cards = cardIds.mapNotNull { cardFromId(it) }.let { list ->
                        if (uid == myUid) {
                            list.sortedWith(compareBy({ it.suit.ordinal }, { -it.rank.value }))
                        } else list
                    }
                    val pName = room.playerNames[uid] ?: "প্লেয়ার"
                    val pInit = room.playerInitials[uid] ?: pName.take(1)
                    val score = (room.scores[uid] ?: 0L).toInt()
                    PlayerSeat(
                        index = seatIdx,
                        name = pName,
                        isHuman = (uid == myUid),
                        cards = cards,
                        isReady = uid in room.readyUids,
                        totalScore = score,
                        roundPoints = 0,
                        avatarInitial = pInit
                    )
                }

                sound.playReady()
                _uiState.update {
                    it.copy(
                        screen = AppScreen.GAME,
                        gameMode = GameMode.ONLINE_PRO,
                        tableBetUsdt = 0.0,
                        activeRoomId = room.id,
                        onlineSeatToUid = seatToUid,
                        isRoomHost = (room.hostUid == myUid),
                        showMatchmakingModal = false,
                        showScoreboardModal = false,
                        showScoreNote = false,
                        roundSummaryCountdownSeconds = 0,
                        roundNumber = room.roundNumber.toInt(),
                        phase = GamePhase.ARRANGING,
                        seats = seats,
                        selectedCardIndex = null,
                        timeRemainingSeconds = 120,
                        waitingForOnlineReady = (myUid in room.readyUids),
                        activeShowdown = null,
                        showdownStep = -1,
                        flyingToWinner = false,
                        championSeatIndex = null,
                        onlinePrizeWonUsdt = 0.0
                    )
                }
                startArrangingTimer()
                return
            }

            // Update live READY status badges for all 4 real players
            val currentState = _uiState.value
            if (currentState.phase == GamePhase.ARRANGING) {
                val updatedSeats = currentState.seats.map { seat ->
                    val uid = seatToUid[seat.index]
                    seat.copy(isReady = (uid != null && uid in room.readyUids))
                }
                _uiState.update {
                    it.copy(
                        seats = updatedSeats,
                        waitingForOnlineReady = (myUid in room.readyUids)
                    )
                }

                // All 4 real players pressed READY! Launch synchronized showdown!
                if (room.readyUids.size == 4 &&
                    room.arrangedHands.size == 4 &&
                    showdownStartedForRoundKey != roundKey
                ) {
                    showdownStartedForRoundKey = roundKey
                    timerJob?.cancel()

                    val showdownSeats = updatedSeats.map { seat ->
                        val uid = seatToUid[seat.index]
                        val handIds = if (uid != null) room.arrangedHands[uid] else null
                        val decoded = handIds?.mapNotNull { cardFromId(it) }
                        if (decoded != null && decoded.size == 13) {
                            seat.copy(cards = decoded, isReady = true)
                        } else {
                            seat.copy(cards = HazariEngine.sortContiguousGroupsByStrength(seat.cards), isReady = true)
                        }
                    }

                    sound.playReady()
                    _uiState.update {
                        it.copy(
                            seats = showdownSeats,
                            selectedCardIndex = null,
                            phase = GamePhase.SHOWDOWN,
                            waitingForOnlineReady = false
                        )
                    }
                    runShowdownSequence(showdownSeats)
                }
            }
        }

        if (room.status == "finished" && room.championUid != null && _uiState.value.phase != GamePhase.MATCH_OVER) {
            val seatToUid = _uiState.value.onlineSeatToUid
            val winnerIdx = seatToUid.entries.firstOrNull { it.value == room.championUid }?.key ?: 0
            val syncedSeats = _uiState.value.seats.map { seat ->
                val uid = seatToUid[seat.index]
                val s = if (uid != null) (room.scores[uid] ?: seat.totalScore.toLong()).toInt() else seat.totalScore
                seat.copy(totalScore = s)
            }
            sound.playChampion()
            _uiState.update {
                it.copy(
                    seats = syncedSeats,
                    phase = GamePhase.MATCH_OVER,
                    championSeatIndex = winnerIdx,
                    showScoreboardModal = false,
                    activeShowdown = null
                )
            }
        }
    }

    private fun rotateUidsForLocalSeatZero(playerUids: List<String>, myUid: String): List<String> {
        val myIdx = playerUids.indexOf(myUid)
        if (myIdx <= 0) return playerUids
        return playerUids.subList(myIdx, playerUids.size) + playerUids.subList(0, myIdx)
    }

    fun cancelMatchmaking() {
        val roomId = _uiState.value.activeRoomId
        val repo = matchmakingRepo
        roomObserverJob?.cancel()
        roomObserverJob = null
        activeOnlineRoundKey = null
        showdownStartedForRoundKey = null

        _uiState.update {
            it.copy(
                showMatchmakingModal = false,
                isMatchmakingLoading = false,
                matchmakingError = null,
                matchmakingRoom = null,
                activeRoomId = null
            )
        }

        if (roomId != null && repo != null) {
            viewModelScope.launch {
                repo.leaveWaitingRoom(roomId)
            }
        }
    }

    // ==================== GAME FLOW (FREE / ONLINE PRO / ONLINE BET) ====================

    fun startFreeGame() {
        startLocalMatch(GameMode.FREE, 0.0)
    }

    fun startOnlineGame() {
        val bet = _uiState.value.selectedBetUsdt
        val balance = _uiState.value.wallet.usdtBalance
        if (balance < bet) {
            showToast("পর্যাপ্ত USDT ব্যালেন্স নেই! অনুগ্রহ করে ডিপোজিট করুন।")
            _uiState.update { it.copy(showDepositModal = true) }
            return
        }
        val newWallet = _uiState.value.wallet.copy(usdtBalance = (balance - bet).coerceAtLeast(0.0))
        storage.saveWallet(newWallet)
        _uiState.update { it.copy(wallet = newWallet) }
        showToast("টেবিলে যোগ দেওয়া হয়েছে: -$${formatUsdt(bet)} USDT")
        startLocalMatch(GameMode.ONLINE_BET, bet)
    }

    private fun startLocalMatch(mode: GameMode, betUsdt: Double) {
        cancelAllRoomAndGameJobs()
        val humanName = _uiState.value.user?.name ?: "আপনি"
        val initialSeats = listOf(
            PlayerSeat(index = 0, name = humanName, isHuman = true, avatarInitial = humanName.take(1)),
            PlayerSeat(index = 1, name = "সাফি", isHuman = false, avatarInitial = "সা"),
            PlayerSeat(index = 2, name = "নিশা", isHuman = false, avatarInitial = "নি"),
            PlayerSeat(index = 3, name = "রাকিব", isHuman = false, avatarInitial = "রা")
        )
        val hands = HazariEngine.dealHands()
        val dealtSeats = initialSeats.mapIndexed { idx, seat ->
            val rawCards = hands[idx]
            val finalCards = if (seat.isHuman) {
                rawCards.sortedWith(compareBy({ it.suit.ordinal }, { -it.rank.value }))
            } else {
                runCatching { HazariEngine.autoArrange(rawCards, slightVariation = true) }.getOrDefault(rawCards)
            }
            seat.copy(cards = finalCards, isReady = false, roundPoints = 0)
        }
        val humanCards = dealtSeats.first { it.isHuman }.cards
        val warnings = runCatching { HazariEngine.getOrderWarnings(humanCards) }.getOrDefault(emptySet())

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                gameMode = mode,
                activeRoomId = null,
                onlineSeatToUid = emptyMap(),
                isRoomHost = false,
                waitingForOnlineReady = false,
                tableBetUsdt = betUsdt,
                roundNumber = 1,
                roundHistory = emptyList(),
                phase = GamePhase.ARRANGING,
                seats = dealtSeats,
                selectedCardIndex = null,
                timeRemainingSeconds = 120,
                orderWarnings = warnings,
                championSeatIndex = null,
                onlinePrizeWonUsdt = 0.0,
                showScoreboardModal = false,
                showScoreNote = false,
                roundSummaryCountdownSeconds = 0,
                activeShowdown = null,
                showdownStep = -1,
                flyingToWinner = false
            )
        }
        sound.playCardTap()
        startArrangingTimer()
        scheduleBotsReady()
    }

    fun startNextRound() {
        roundAutoAdvanceJob?.cancel()
        roundAutoAdvanceJob = null
        val state = _uiState.value
        if (state.gameMode == GameMode.ONLINE_PRO && state.activeRoomId != null) {
            if (!state.isRoomHost) {
                showToast("হোস্ট পরবর্তী রাউন্ড শুরু করছে, অনুগ্রহ করে অপেক্ষা করুন...")
                return
            }
            val repo = matchmakingRepo ?: return
            val updatedScores = state.onlineSeatToUid.entries.associate { (seatIdx, uid) ->
                val score = state.seats.firstOrNull { it.index == seatIdx }?.totalScore ?: 0
                uid to score.toLong()
            }
            _uiState.update { it.copy(roundSummaryCountdownSeconds = 0, showScoreboardModal = false) }
            viewModelScope.launch {
                val res = repo.advanceToNextRound(
                    roomId = state.activeRoomId,
                    nextRoundNumber = (state.roundNumber + 1).toLong(),
                    updatedScores = updatedScores
                )
                res.onFailure {
                    showToast("পরবর্তী রাউন্ড শুরু করা যায়নি, আবার চেষ্টা করুন।")
                }
            }
            return
        }

        val nextRound = state.roundNumber + 1
        val resetSeats = state.seats.map { it.copy(isReady = false, roundPoints = 0) }
        _uiState.update {
            it.copy(
                showScoreboardModal = false,
                roundSummaryCountdownSeconds = 0,
                roundNumber = nextRound
            )
        }
        dealNewRound(roundNumber = nextRound, existingSeats = resetSeats)
    }

    private fun startRoundSummaryAutoAdvance() {
        roundAutoAdvanceJob?.cancel()
        roundAutoAdvanceJob = viewModelScope.launch {
            for (sec in 3 downTo 1) {
                if (_uiState.value.phase != GamePhase.ROUND_SUMMARY || _uiState.value.screen != AppScreen.GAME) {
                    roundAutoAdvanceJob = null
                    _uiState.update { it.copy(roundSummaryCountdownSeconds = 0) }
                    return@launch
                }
                _uiState.update { it.copy(roundSummaryCountdownSeconds = sec) }
                delay(1000L)
            }
            roundAutoAdvanceJob = null
            val current = _uiState.value
            if (current.phase == GamePhase.ROUND_SUMMARY && current.screen == AppScreen.GAME) {
                if (current.gameMode == GameMode.ONLINE_PRO && !current.isRoomHost) {
                    _uiState.update {
                        it.copy(
                            showScoreboardModal = false,
                            roundSummaryCountdownSeconds = 0
                        )
                    }
                } else {
                    startNextRound()
                }
            } else {
                _uiState.update { it.copy(roundSummaryCountdownSeconds = 0) }
            }
        }
    }

    fun rematch() {
        val mode = _uiState.value.gameMode
        if (mode == GameMode.ONLINE_PRO) {
            startOnlineProMatchmaking()
            return
        }
        if (mode == GameMode.ONLINE_BET) {
            val bet = _uiState.value.tableBetUsdt
            if (_uiState.value.wallet.usdtBalance < bet) {
                leaveGame()
                showToast("রিম্যাচের জন্য পর্যাপ্ত USDT নেই")
                return
            }
            val newWallet = _uiState.value.wallet.copy(
                usdtBalance = (_uiState.value.wallet.usdtBalance - bet).coerceAtLeast(0.0)
            )
            storage.saveWallet(newWallet)
            _uiState.update { it.copy(wallet = newWallet) }
        }
        startLocalMatch(mode, _uiState.value.tableBetUsdt)
    }

    private fun dealNewRound(roundNumber: Int, existingSeats: List<PlayerSeat>) {
        cancelGameJobs()
        val hands = HazariEngine.dealHands()
        val dealtSeats = existingSeats.mapIndexed { idx, seat ->
            val rawCards = hands[idx]
            val finalCards = if (seat.isHuman) {
                rawCards.sortedWith(compareBy({ it.suit.ordinal }, { -it.rank.value }))
            } else {
                HazariEngine.autoArrange(rawCards, slightVariation = true)
            }
            seat.copy(cards = finalCards, isReady = false, roundPoints = 0)
        }

        val humanCards = dealtSeats.first { it.isHuman }.cards
        val warnings = HazariEngine.getOrderWarnings(humanCards)

        _uiState.update {
            it.copy(
                roundNumber = roundNumber,
                phase = GamePhase.ARRANGING,
                seats = dealtSeats,
                selectedCardIndex = null,
                timeRemainingSeconds = 120,
                orderWarnings = warnings,
                activeShowdown = null,
                showdownStep = -1,
                flyingToWinner = false,
                showScoreboardModal = false,
                showScoreNote = false,
                roundSummaryCountdownSeconds = 0
            )
        }
        sound.playCardTap()
        startArrangingTimer()
        scheduleBotsReady()
    }

    private fun startArrangingTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_uiState.value.phase == GamePhase.ARRANGING && _uiState.value.timeRemainingSeconds > 0) {
                delay(1000L)
                val next = _uiState.value.timeRemainingSeconds - 1
                _uiState.update { it.copy(timeRemainingSeconds = next) }
                if (next in 1..10) {
                    sound.playTimerTick()
                }
                if (next <= 0) {
                    if (!_uiState.value.waitingForOnlineReady) {
                        onPlayerReady(autoTriggered = true)
                    }
                    break
                }
            }
        }
    }

    private fun scheduleBotsReady() {
        botReadyJob?.cancel()
        botReadyJob = viewModelScope.launch {
            val botDelays = listOf(1 to 1400L, 2 to 2600L, 3 to 3900L).shuffled()
            for ((seatIndex, ms) in botDelays) {
                delay(ms - if (botDelays.indexOfFirst { it.first == seatIndex } > 0) 900L else 0L)
                if (_uiState.value.phase != GamePhase.ARRANGING) break
                _uiState.update { state ->
                    state.copy(
                        seats = state.seats.map {
                            if (it.index == seatIndex) it.copy(isReady = true) else it
                        }
                    )
                }
            }
        }
    }

    fun onCardTapped(index: Int) {
        val state = _uiState.value
        if (state.phase != GamePhase.ARRANGING) return
        val human = state.humanSeat ?: return
        if (human.isReady || state.waitingForOnlineReady) return

        val selected = state.selectedCardIndex
        if (selected == null) {
            sound.playCardTap()
            _uiState.update { it.copy(selectedCardIndex = index) }
        } else if (selected == index) {
            sound.playCardTap()
            _uiState.update { it.copy(selectedCardIndex = null) }
        } else {
            moveCard(selected, index)
        }
    }

    fun moveCard(fromIndex: Int, toIndex: Int) {
        val state = _uiState.value
        if (state.phase != GamePhase.ARRANGING) return
        if (fromIndex == toIndex) return
        val human = state.humanSeat ?: return
        if (human.isReady || state.waitingForOnlineReady) return
        if (fromIndex !in human.cards.indices || toIndex !in human.cards.indices) return

        val mutable = human.cards.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)

        val updatedSeats = state.seats.map {
            if (it.isHuman) it.copy(cards = mutable) else it
        }
        val warnings = HazariEngine.getOrderWarnings(mutable)
        sound.playSwap()
        _uiState.update {
            it.copy(
                seats = updatedSeats,
                selectedCardIndex = null,
                orderWarnings = warnings
            )
        }
    }

    fun swapCards(fromIndex: Int, toIndex: Int) {
        moveCard(fromIndex, toIndex)
    }

    fun autoSortHumanHand() {
        val state = _uiState.value
        if (state.phase != GamePhase.ARRANGING) return
        val human = state.humanSeat ?: return
        if (human.isReady || state.waitingForOnlineReady) return

        val arranged = human.cards.sortedWith(
            compareBy(
                {
                    when (it.suit) {
                        com.example.game.Suit.SPADES -> 0
                        com.example.game.Suit.HEARTS -> 1
                        com.example.game.Suit.CLUBS -> 2
                        com.example.game.Suit.DIAMONDS -> 3
                    }
                },
                { -it.rank.value }
            )
        )
        val updatedSeats = state.seats.map {
            if (it.isHuman) it.copy(cards = arranged) else it
        }
        sound.playSwap()
        _uiState.update {
            it.copy(
                seats = updatedSeats,
                selectedCardIndex = null,
                orderWarnings = HazariEngine.getOrderWarnings(arranged)
            )
        }
        showToast("কালার অনুযায়ী সাজানো হয়েছে!")
    }

    fun onPlayerReady(autoTriggered: Boolean = false) {
        val state = _uiState.value
        if (state.phase != GamePhase.ARRANGING) return

        if (state.gameMode == GameMode.ONLINE_PRO && state.activeRoomId != null) {
            if (state.waitingForOnlineReady) return
            val human = state.humanSeat ?: return
            val orderedCards = HazariEngine.sortContiguousGroupsByStrength(human.cards)
            val orderedIds = orderedCards.map { it.id }

            sound.playReady()
            _uiState.update {
                it.copy(
                    seats = it.seats.map { seat ->
                        if (seat.isHuman) seat.copy(cards = orderedCards, isReady = true) else seat
                    },
                    selectedCardIndex = null,
                    waitingForOnlineReady = true
                )
            }
            val repo = matchmakingRepo ?: return
            viewModelScope.launch {
                val res = repo.submitReadyHand(state.activeRoomId, orderedIds)
                res.onFailure {
                    _uiState.update { it.copy(waitingForOnlineReady = false) }
                    showToast("রেডি সাবমিট ব্যর্থ হয়েছে, আবার চেষ্টা করুন।")
                }
            }
            return
        }

        timerJob?.cancel()
        botReadyJob?.cancel()

        val updatedSeats = state.seats.map { seat ->
            val orderedCards = HazariEngine.sortContiguousGroupsByStrength(seat.cards)
            seat.copy(cards = orderedCards, isReady = true)
        }
        sound.playReady()
        _uiState.update {
            it.copy(
                seats = updatedSeats,
                selectedCardIndex = null,
                phase = GamePhase.SHOWDOWN,
                orderWarnings = emptySet()
            )
        }
        runShowdownSequence(updatedSeats)
    }

    private fun runShowdownSequence(seatsAtStart: List<PlayerSeat>) {
        showdownJob?.cancel()
        showdownJob = viewModelScope.launch {
            var workingSeats = seatsAtStart
            val roundPointsMap = mutableMapOf(0 to 0, 1 to 0, 2 to 0, 3 to 0)

            for (groupIdx in 0..3) {
                val result = HazariEngine.resolveGroupShowdown(groupIdx, workingSeats)
                _uiState.update {
                    it.copy(
                        activeShowdown = result,
                        showdownStep = groupIdx,
                        flyingToWinner = false
                    )
                }
                sound.playTrickWin()
                delay(3400L)

                _uiState.update { it.copy(flyingToWinner = true) }
                delay(900L)

                roundPointsMap[result.winnerSeatIndex] =
                    (roundPointsMap[result.winnerSeatIndex] ?: 0) + result.totalTrickPoints

                workingSeats = workingSeats.map { seat ->
                    if (seat.index == result.winnerSeatIndex) {
                        seat.copy(
                            roundPoints = seat.roundPoints + result.totalTrickPoints,
                            totalScore = seat.totalScore + result.totalTrickPoints
                        )
                    } else seat
                }
                _uiState.update { it.copy(seats = workingSeats) }
                delay(450L)
            }

            val currentState = _uiState.value
            val currentRound = currentState.roundNumber
            val totalsMap = workingSeats.associate { it.index to it.totalScore }
            val record = RoundScoreRecord(
                roundNumber = currentRound,
                pointsBySeat = roundPointsMap,
                totalsAfterBySeat = totalsMap
            )
            val updatedHistory = currentState.roundHistory + record

            val leader = workingSeats.maxBy { it.totalScore }
            if (leader.totalScore >= 1000) {
                // Host locks Online Pro match as finished in Firestore
                if (currentState.gameMode == GameMode.ONLINE_PRO &&
                    currentState.isRoomHost &&
                    currentState.activeRoomId != null
                ) {
                    val champUid = currentState.onlineSeatToUid[leader.index] ?: ""
                    val finalScores = currentState.onlineSeatToUid.entries.associate { (sIdx, uid) ->
                        uid to (workingSeats.firstOrNull { it.index == sIdx }?.totalScore ?: 0).toLong()
                    }
                    matchmakingRepo?.finishMatch(currentState.activeRoomId, champUid, finalScores)
                }

                val prize = if (leader.isHuman && currentState.gameMode == GameMode.ONLINE_BET) {
                    val payout = currentState.tableBetUsdt * 4.0
                    val w = currentState.wallet
                    val newWallet = w.copy(usdtBalance = w.usdtBalance + payout)
                    storage.saveWallet(newWallet)
                    _uiState.update { it.copy(wallet = newWallet) }
                    payout
                } else 0.0

                sound.playChampion()
                _uiState.update {
                    it.copy(
                        phase = GamePhase.MATCH_OVER,
                        activeShowdown = null,
                        flyingToWinner = false,
                        roundHistory = updatedHistory,
                        championSeatIndex = leader.index,
                        onlinePrizeWonUsdt = prize
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        phase = GamePhase.ROUND_SUMMARY,
                        activeShowdown = null,
                        flyingToWinner = false,
                        roundHistory = updatedHistory,
                        showScoreboardModal = true,
                        roundSummaryCountdownSeconds = 3
                    )
                }
                startRoundSummaryAutoAdvance()
            }
        }
    }

    fun leaveGame() {
        cancelAllRoomAndGameJobs()
        _uiState.update {
            it.copy(
                screen = AppScreen.LOBBY,
                showScoreboardModal = false,
                showScoreNote = false,
                roundSummaryCountdownSeconds = 0,
                showRulesModal = false,
                showMatchmakingModal = false,
                activeRoomId = null,
                matchmakingRoom = null,
                waitingForOnlineReady = false,
                activeShowdown = null,
                championSeatIndex = null
            )
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    private fun cancelGameJobs() {
        timerJob?.cancel()
        showdownJob?.cancel()
        botReadyJob?.cancel()
        roundAutoAdvanceJob?.cancel()
        roundAutoAdvanceJob = null
        scoreNoteJob?.cancel()
        scoreNoteJob = null
    }

    private fun cancelAllRoomAndGameJobs() {
        cancelGameJobs()
        roomObserverJob?.cancel()
        roomObserverJob = null
        activeOnlineRoundKey = null
        showdownStartedForRoundKey = null
    }

    override fun onCleared() {
        super.onCleared()
        cancelAllRoomAndGameJobs()
        toastJob?.cancel()
        sound.release()
    }
}
