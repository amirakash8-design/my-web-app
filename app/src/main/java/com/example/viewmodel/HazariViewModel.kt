package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminConfig
import com.example.data.AdminSettings
import com.example.data.AppScreen
import com.example.data.DepositRequest
import com.example.data.DepositStatus
import com.example.data.GameMode
import com.example.data.GamePhase
import com.example.data.HazariStorage
import com.example.data.HazariUiState
import com.example.data.LobbyTab
import com.example.data.ProMatchmakingRepository
import com.example.data.ProRoom
import com.example.data.ReferralRecord
import com.example.data.ReferralStatus
import com.example.data.RegisteredPhoneAccount
import com.example.data.RoundScoreRecord
import com.example.data.UserProfile
import com.example.data.WalletLimits
import com.example.data.WithdrawRequest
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
import java.io.File
import java.io.FileOutputStream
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
    private var roomChatObserverJob: Job? = null
    private var betRoomsObserverJob: Job? = null
    private var lobbyNoticeObserverJob: Job? = null
    private var toastJob: Job? = null
    private var roundAutoAdvanceJob: Job? = null
    private var scoreNoteJob: Job? = null
    private var botFillJob: Job? = null

    private var seenChatMessageIds = mutableSetOf<String>()
    private var initialChatLoaded = false

    private var activeOnlineRoundKey: String? = null
    private var showdownStartedForRoundKey: String? = null
    private var pendingOpenBetTables: Boolean = false
    private var lastWaitingPlayerCount: Int = 0

    companion object {
        const val BOT_FILL_WAIT_SECONDS = 60
        const val BOT_FILL_MIN_EXTEND_SECONDS = 15
    }

    init {
        val savedUser = runCatching { storage.loadUser() }.getOrNull()
        val savedWallet = runCatching { storage.loadWallet() }.getOrDefault(com.example.data.WalletState())
        val savedSound = runCatching { storage.loadSoundEnabled() }.getOrDefault(true)
        val savedAdmin = runCatching { storage.loadAdminSettings() }.getOrDefault(AdminSettings())
        val savedDeposits = runCatching { storage.loadDeposits() }.getOrDefault(emptyList())
        val savedWithdraws = runCatching { storage.loadWithdraws() }.getOrDefault(emptyList())
        val savedReferrals = runCatching { storage.loadReferralRecords() }.getOrDefault(emptyList())
        val savedPendingCredits = runCatching { storage.loadPendingReferralCredits() }.getOrDefault(emptyMap())
        val savedAdminFeesBdt = runCatching { storage.loadAdminFeeCollectedBdt() }.getOrDefault(0.0)
        val referredByMap = runCatching { storage.loadReferredByMap() }.getOrDefault(emptyMap())

        sound.enabled = savedSound

        val initialUser = savedUser?.takeIf { it.name.isNotBlank() }?.let { u ->
            val key = accountKeyFor(u.name, u.email, u.isGuest, u.phone)
            val code = u.referralCode.takeIf { it.isNotBlank() } ?: storage.getOrCreateReferralCode(key)
            val refBy = u.referredByCode ?: referredByMap[key]
            u.copy(referralCode = code, referredByCode = refBy)
        }

        _uiState.update {
            it.copy(
                user = initialUser,
                isFirebaseSignedIn = false,
                screen = if (initialUser != null) AppScreen.LOBBY else AppScreen.LOGIN,
                wallet = savedWallet,
                soundEnabled = savedSound,
                adminSettings = savedAdmin,
                depositRequests = savedDeposits,
                withdrawRequests = savedWithdraws,
                referralRecords = savedReferrals,
                pendingReferralCreditsBdt = savedPendingCredits,
                adminFeeCollectedBdt = savedAdminFeesBdt
            )
        }
        if (initialUser != null) {
            claimPendingReferralBonusFor(initialUser.referralCode, showNotification = true)
            if (!initialUser.isGuest) {
                applyDailyBonusIfEligible(initialUser, showToastOnClaim = true)
            } else {
                refreshDailyBonusFor(initialUser)
            }
        }

        // Check existing Firebase session off the main thread so startup never blocks input
        viewModelScope.launch {
            val firebaseUser = withContext(Dispatchers.IO) {
                runCatching { Firebase.auth.currentUser }.getOrNull()
            }
            if (firebaseUser != null) {
                val existing = _uiState.value.user
                val existingPhone = existing?.phone?.takeIf { it.isNotBlank() }
                val displayName = if (existingPhone != null && !existing.name.isNullOrBlank()) {
                    existing.name
                } else {
                    firebaseUser.displayName?.takeIf { it.isNotBlank() }
                        ?: existing?.name
                        ?: firebaseUser.email?.substringBefore("@")
                        ?: "Player"
                }
                val key = accountKeyFor(displayName, firebaseUser.email, isGuest = false, phone = existingPhone)
                val myCode = storage.getOrCreateReferralCode(key)
                val refBy = storage.loadReferredByMap()[key] ?: existing?.referredByCode
                val profile = UserProfile(
                    name = displayName,
                    email = firebaseUser.email,
                    isGuest = false,
                    country = existing?.country ?: "Bangladesh",
                    countryFlag = existing?.countryFlag ?: "\uD83C\uDDE7\uD83C\uDDE9",
                    photoPath = existing?.photoPath,
                    referralCode = myCode,
                    referredByCode = refBy,
                    phone = existingPhone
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
                claimPendingReferralBonusFor(myCode, showNotification = true)
                applyDailyBonusIfEligible(profile, showToastOnClaim = true)
                startLobbyNoticeObserver()
            }
        }
    }

    // ==================== AUTH & PROFILE ====================

    private fun accountKeyFor(name: String, email: String?, isGuest: Boolean, phone: String? = null): String {
        val cleanPhone = phone?.let { AdminConfig.normalizePhone(it) }?.takeIf { it.isNotBlank() }
        if (!cleanPhone.isNullOrBlank()) return "phone:$cleanPhone"
        val cleanEmail = email?.trim()?.lowercase()
        return if (!cleanEmail.isNullOrBlank()) cleanEmail
        else if (isGuest) "guest:${name.trim().lowercase()}"
        else "user:${name.trim().lowercase()}"
    }

    private fun normalizeReferralCode(raw: String): String {
        return raw.trim().uppercase().replace(" ", "")
    }

    private fun isValidReferralCodeFormat(code: String): Boolean {
        return code.length in 5..16 && code.matches(Regex("^[A-Z0-9-]+$"))
    }

    fun clearPhoneLoginError() {
        _uiState.update { it.copy(phoneLoginError = null) }
    }

    fun loginWithPhone(
        nameInput: String,
        phoneInput: String,
        dialCode: String = "+880",
        countryName: String = "Bangladesh",
        countryFlag: String = "\uD83C\uDDE7\uD83C\uDDE9",
        referralCodeInput: String = ""
    ) {
        val cleanName = nameInput.trim().replace(Regex("\\s+"), " ").take(30)
        if (cleanName.length < 2) {
            _uiState.update { it.copy(phoneLoginError = "Please enter your name (at least 2 characters).") }
            return
        }
        val normalizedPhone = AdminConfig.combineWithDialCode(dialCode, phoneInput)
        if (!AdminConfig.isValidPhone(normalizedPhone)) {
            _uiState.update { it.copy(phoneLoginError = "Please enter a valid phone number with country code.") }
            return
        }

        val registry = storage.loadRegisteredAccounts().toMutableMap()
        val existingAccount = registry[normalizedPhone]
        val isNewRegistration = existingAccount == null

        if (existingAccount != null && !existingAccount.name.equals(cleanName, ignoreCase = true)) {
            _uiState.update {
                it.copy(
                    phoneLoginError = "This phone number is already registered with another name. Only 1 account is allowed per phone number."
                )
            }
            return
        }

        val resolvedName = existingAccount?.name ?: cleanName
        if (isNewRegistration) {
            registry[normalizedPhone] = RegisteredPhoneAccount(
                phone = normalizedPhone,
                name = resolvedName,
                createdAt = System.currentTimeMillis()
            )
            storage.saveRegisteredAccounts(registry)
        }

        val existingUser = _uiState.value.user
        val key = accountKeyFor(resolvedName, email = null, isGuest = false, phone = normalizedPhone)
        val myCode = storage.getOrCreateReferralCode(key)
        val refByMap = storage.loadReferredByMap()
        val profile = UserProfile(
            name = resolvedName,
            email = existingUser?.takeIf { it.phone == normalizedPhone }?.email,
            isGuest = false,
            country = existingUser?.takeIf { it.phone == normalizedPhone }?.country ?: countryName,
            countryFlag = existingUser?.takeIf { it.phone == normalizedPhone }?.countryFlag ?: countryFlag,
            photoPath = existingUser?.takeIf { it.phone == normalizedPhone }?.photoPath,
            referralCode = myCode,
            referredByCode = refByMap[key],
            phone = normalizedPhone
        )
        storage.saveUser(profile)
        sound.playReady()
        _uiState.update {
            it.copy(
                user = profile,
                phoneLoginError = null,
                screen = AppScreen.LOBBY,
                lobbyTab = LobbyTab.CLASSIC_FREE
            )
        }

        val cleanRef = normalizeReferralCode(referralCodeInput)
        if (isNewRegistration && cleanRef.isNotBlank() && profile.referredByCode == null) {
            val refError = applyReferralCodeInternal(cleanRef, profile)
            if (refError != null) {
                showToast("Welcome, $resolvedName! ($refError)")
                return
            }
        }

        val bonusMsg = claimPendingReferralBonusFor(myCode, showNotification = false)
        val gotDailyBonus = applyDailyBonusIfEligible(profile, showToastOnClaim = false)
        val greeting = if (isNewRegistration) "Account registered! Welcome, $resolvedName!" else "Welcome back, $resolvedName!"
        val toast = when {
            bonusMsg != null && gotDailyBonus -> "$bonusMsg • Daily Bonus: +৳1!"
            bonusMsg != null -> bonusMsg
            gotDailyBonus -> "$greeting Daily Bonus: +৳1 added to balance!"
            else -> greeting
        }
        showToast(toast)
    }

    fun onGoogleSignedIn(firebaseUser: FirebaseUser) {
        val existing = _uiState.value.user
        val existingPhone = existing?.phone?.takeIf { it.isNotBlank() }
        val displayName = if (existingPhone != null && !existing.name.isNullOrBlank()) {
            existing.name
        } else {
            firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")
                ?: "Player"
        }
        val key = accountKeyFor(displayName, firebaseUser.email, isGuest = false, phone = existingPhone)
        val myCode = storage.getOrCreateReferralCode(key)
        val refBy = storage.loadReferredByMap()[key] ?: existing?.referredByCode
        val profile = UserProfile(
            name = displayName,
            email = firebaseUser.email,
            isGuest = false,
            country = existing?.country ?: "Bangladesh",
            countryFlag = existing?.countryFlag ?: "\uD83C\uDDE7\uD83C\uDDE9",
            photoPath = existing?.photoPath,
            referralCode = myCode,
            referredByCode = refBy,
            phone = existingPhone
        )
        storage.saveUser(profile)
        sound.playReady()
        val wasWaitingForOnline = _uiState.value.showGoogleSignInRequiredModal
        val openBetAfter = pendingOpenBetTables
        pendingOpenBetTables = false
        _uiState.update {
            it.copy(
                user = profile,
                isFirebaseSignedIn = true,
                phoneLoginError = null,
                screen = AppScreen.LOBBY,
                lobbyTab = if (openBetAfter) LobbyTab.BETTING else LobbyTab.CLASSIC_FREE,
                showGoogleSignInRequiredModal = false,
                showGmailModal = false
            )
        }
        val bonusMsg = claimPendingReferralBonusFor(myCode, showNotification = false)
        val gotDailyBonus = applyDailyBonusIfEligible(profile, showToastOnClaim = false)
        val welcomeMsg = when {
            bonusMsg != null && gotDailyBonus -> "$bonusMsg • Daily Login Bonus: +৳1!"
            bonusMsg != null -> bonusMsg
            gotDailyBonus -> "Welcome, $displayName! Daily Login Bonus: +৳1 added to balance!"
            else -> "Welcome, $displayName!"
        }
        showToast(welcomeMsg)
        startLobbyNoticeObserver()
        if (wasWaitingForOnline) {
            if (openBetAfter) openBetTablesLobby()
            else startOnlineProMatchmaking()
        }
    }

    fun openGmailModal() = _uiState.update { it.copy(showGmailModal = true) }
    fun closeGmailModal() = _uiState.update { it.copy(showGmailModal = false) }
    fun closeGoogleSignInRequiredModal() {
        pendingOpenBetTables = false
        _uiState.update { it.copy(showGoogleSignInRequiredModal = false) }
    }

    fun submitGmailLogin(email: String, displayName: String, referralCodeInput: String = "") {
        val cleanName = displayName.trim().ifBlank { "Rafi Ahmed" }
        val cleanEmail = email.trim().ifBlank { "player@gmail.com" }
        val existing = _uiState.value.user
        val key = accountKeyFor(cleanName, cleanEmail, isGuest = false)
        val myCode = storage.getOrCreateReferralCode(key)
        val refByMap = storage.loadReferredByMap()
        val user = UserProfile(
            name = cleanName,
            email = cleanEmail,
            isGuest = false,
            country = existing?.country ?: "Bangladesh",
            countryFlag = existing?.countryFlag ?: "\uD83C\uDDE7\uD83C\uDDE9",
            photoPath = existing?.photoPath,
            referralCode = myCode,
            referredByCode = refByMap[key]
        )
        storage.saveUser(user)
        sound.playReady()
        _uiState.update {
            it.copy(
                user = user,
                screen = AppScreen.LOBBY,
                lobbyTab = LobbyTab.CLASSIC_FREE,
                showGmailModal = false
            )
        }
        val cleanRef = normalizeReferralCode(referralCodeInput)
        if (cleanRef.isNotBlank() && user.referredByCode == null) {
            val refError = applyReferralCodeInternal(cleanRef, user)
            if (refError != null) {
                showToast("Welcome, $cleanName! ($refError)")
                return
            }
        }
        val bonusMsg = claimPendingReferralBonusFor(myCode, showNotification = false)
        val gotDailyBonus = applyDailyBonusIfEligible(user, showToastOnClaim = false)
        val welcomeMsg = when {
            bonusMsg != null && gotDailyBonus -> "$bonusMsg • Daily Login Bonus: +৳1!"
            bonusMsg != null -> bonusMsg
            gotDailyBonus -> "Welcome, $cleanName! Daily Login Bonus: +৳1 added to balance!"
            else -> "Welcome, $cleanName!"
        }
        showToast(welcomeMsg)
    }

    fun loginAsGuest() {
        val key = accountKeyFor("Guest Player", null, isGuest = true)
        val myCode = storage.getOrCreateReferralCode(key)
        val refBy = storage.loadReferredByMap()[key]
        val user = UserProfile(
            name = "Guest Player",
            email = null,
            isGuest = true,
            referralCode = myCode,
            referredByCode = refBy
        )
        storage.saveUser(user)
        _uiState.update {
            it.copy(
                user = user,
                dailyBonus = com.example.data.DailyBonusState(),
                screen = AppScreen.LOBBY,
                lobbyTab = LobbyTab.CLASSIC_FREE
            )
        }
        sound.playCardTap()
        claimPendingReferralBonusFor(myCode, showNotification = true)
    }

    private fun todayDateKey(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }

    private fun yesterdayDateKey(): String {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
    }

    private fun refreshDailyBonusFor(user: UserProfile) {
        val key = accountKeyFor(user.name, user.email, user.isGuest, user.phone)
        val loaded = storage.loadDailyBonus(key, todayDateKey())
        _uiState.update { it.copy(dailyBonus = loaded) }
    }

    private fun isRegisteredMember(user: UserProfile): Boolean {
        return !user.isGuest && (!user.phone.isNullOrBlank() || !user.email.isNullOrBlank())
    }

    private fun applyDailyBonusIfEligible(user: UserProfile, showToastOnClaim: Boolean): Boolean {
        // Daily ৳1 login bonus is ONLY for registered (phone or Gmail) accounts (never Guest mode)
        if (!isRegisteredMember(user)) {
            _uiState.update { it.copy(dailyBonus = com.example.data.DailyBonusState()) }
            return false
        }
        val key = accountKeyFor(user.name, user.email, user.isGuest, user.phone)
        val today = todayDateKey()
        val yesterday = yesterdayDateKey()
        val current = storage.loadDailyBonus(key, today)
        if (current.lastClaimDate == today) {
            _uiState.update { it.copy(dailyBonus = current.copy(claimedToday = true)) }
            return false
        }
        val nextStreak = if (current.lastClaimDate == yesterday) current.streakDays + 1 else 1
        val updated = com.example.data.DailyBonusState(
            bonusBalance = current.bonusBalance + WalletLimits.DAILY_BONUS_BDT.toInt(),
            lastClaimDate = today,
            streakDays = nextStreak,
            claimedToday = true
        )
        val currentWallet = _uiState.value.wallet
        val addedUsdt = WalletLimits.dailyBonusUsdtExact
        val newUsdt = kotlin.math.round((currentWallet.usdtBalance + addedUsdt) * 1000.0) / 1000.0
        val newWallet = currentWallet.copy(
            usdtBalance = newUsdt,
            bdtBalance = WalletLimits.usdtToBdt(newUsdt)
        )
        storage.saveDailyBonus(key, updated)
        storage.saveWallet(newWallet)
        _uiState.update {
            it.copy(
                wallet = newWallet,
                dailyBonus = updated
            )
        }
        if (showToastOnClaim) {
            showToast("Daily Login Bonus: +৳1 added to balance! (Day $nextStreak streak)")
        }
        return true
    }

    fun claimDailyLoginBonus() {
        val user = _uiState.value.user ?: run {
            showToast("Please log in with your phone number first")
            return
        }
        if (!isRegisteredMember(user)) {
            showToast("Daily ৳1 bonus is only for registered accounts, not Guest mode.")
            return
        }
        val claimed = applyDailyBonusIfEligible(user, showToastOnClaim = false)
        if (claimed) {
            sound.playReady()
            val streak = _uiState.value.dailyBonus.streakDays
            showToast("Daily Login Bonus: +৳1 added to balance! (Day $streak streak)")
        } else {
            showToast("Today's ৳1 bonus is already claimed. Come back tomorrow!")
        }
    }

    fun applyReferralCode(rawCode: String) {
        val current = _uiState.value.user ?: run {
            showToast("Please log in first")
            return
        }
        val error = applyReferralCodeInternal(rawCode, current)
        if (error != null) {
            showToast(error)
        } else {
            val clean = normalizeReferralCode(rawCode)
            sound.playReady()
            showToast("Invite code $clean applied! Your inviter gets ৳5 once your first deposit is approved.")
        }
    }

    private fun applyReferralCodeInternal(rawCode: String, user: UserProfile): String? {
        val cleanCode = normalizeReferralCode(rawCode)
        if (cleanCode.isBlank()) return "Please enter an invite code"
        if (!isValidReferralCodeFormat(cleanCode)) return "Invalid invite code format (e.g. HZ-XXXXXX)"
        if (cleanCode == user.referralCode.uppercase()) return "You cannot use your own invite code"
        val accountKey = accountKeyFor(user.name, user.email, user.isGuest, user.phone)
        val refByMap = storage.loadReferredByMap().toMutableMap()
        if (!user.referredByCode.isNullOrBlank() || refByMap.containsKey(accountKey)) {
            return "You have already applied an invite code"
        }

        val newRecord = ReferralRecord(
            id = "R" + UUID.randomUUID().toString().take(7).uppercase(),
            referrerCode = cleanCode,
            referredUserName = user.name,
            referredAccountKey = accountKey,
            bonusBdt = WalletLimits.REFERRAL_BONUS_BDT,
            status = ReferralStatus.PENDING_DEPOSIT,
            createdAt = System.currentTimeMillis()
        )
        refByMap[accountKey] = cleanCode
        storage.saveReferredByMap(refByMap)

        val updatedUser = user.copy(referredByCode = cleanCode)
        storage.saveUser(updatedUser)

        val updatedRecords = listOf(newRecord) + _uiState.value.referralRecords
        storage.saveReferralRecords(updatedRecords)
        _uiState.update {
            it.copy(
                user = updatedUser,
                referralRecords = updatedRecords
            )
        }
        return null
    }

    private fun claimPendingReferralBonusFor(referralCode: String, showNotification: Boolean): String? {
        val code = normalizeReferralCode(referralCode)
        if (code.isBlank()) return null
        val credits = _uiState.value.pendingReferralCreditsBdt.toMutableMap()
        val pendingBdt = credits[code] ?: return null
        if (pendingBdt <= 0.0) return null

        credits.remove(code)
        storage.savePendingReferralCredits(credits)

        val addedUsdt = WalletLimits.bdtToUsdt(pendingBdt)
        val oldWallet = _uiState.value.wallet
        val newUsdt = oldWallet.usdtBalance + addedUsdt
        val newWallet = oldWallet.copy(
            usdtBalance = newUsdt,
            bdtBalance = WalletLimits.usdtToBdt(newUsdt)
        )
        storage.saveWallet(newWallet)
        _uiState.update {
            it.copy(
                wallet = newWallet,
                pendingReferralCreditsBdt = credits
            )
        }
        val msg = "Referral bonus credited: +৳${pendingBdt.toInt()} (≈ +$${formatUsdt(addedUsdt)} USDT)!"
        if (showNotification) showToast(msg)
        return msg
    }

    fun selectLobbyTab(tab: LobbyTab) {
        sound.playCardTap()
        _uiState.update { it.copy(lobbyTab = tab) }
    }

    fun updateProfileName(newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) {
            showToast("Please enter a valid name")
            return
        }
        val current = _uiState.value.user ?: run {
            val k = accountKeyFor(clean, null, isGuest = true)
            UserProfile(name = clean, email = null, isGuest = true, referralCode = storage.getOrCreateReferralCode(k))
        }
        val oldKey = accountKeyFor(current.name, current.email, current.isGuest, current.phone)
        val safeName = clean.take(30)
        val updated = current.copy(name = safeName)
        storage.saveUser(updated)
        if (!current.phone.isNullOrBlank()) {
            val normPhone = AdminConfig.normalizePhone(current.phone)
            val registry = storage.loadRegisteredAccounts().toMutableMap()
            val oldAcc = registry[normPhone]
            registry[normPhone] = RegisteredPhoneAccount(
                phone = normPhone,
                name = safeName,
                createdAt = oldAcc?.createdAt ?: System.currentTimeMillis()
            )
            storage.saveRegisteredAccounts(registry)
        }

        val updatedRecords = _uiState.value.referralRecords.map { rec ->
            if (rec.referredAccountKey == oldKey && rec.status == ReferralStatus.PENDING_DEPOSIT) {
                rec.copy(referredUserName = safeName)
            } else rec
        }
        if (updatedRecords != _uiState.value.referralRecords) {
            storage.saveReferralRecords(updatedRecords)
        }

        sound.playReady()
        _uiState.update { it.copy(user = updated, referralRecords = updatedRecords) }
        showToast("Profile name updated!")
    }

    fun updateProfileCountry(country: String, flag: String) {
        val current = _uiState.value.user ?: UserProfile(name = "Guest Player", email = null, isGuest = true)
        val updated = current.copy(country = country, countryFlag = flag)
        storage.saveUser(updated)
        sound.playCardTap()
        _uiState.update { it.copy(user = updated) }
        showToast("Country set to $country")
    }

    fun saveProfilePhoto(uri: Uri) {
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    } ?: return@runCatching null

                    val maxDim = 256
                    val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
                    val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
                    val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
                    val scaled = if (targetW != raw.width || targetH != raw.height) {
                        Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                    } else raw

                    val dest = File(appContext.filesDir, "profile_avatar.jpg")
                    FileOutputStream(dest).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                    if (scaled !== raw) scaled.recycle()
                    raw.recycle()
                    dest.absolutePath
                }.getOrNull()
            }

            if (savedPath != null) {
                val current = _uiState.value.user ?: UserProfile(name = "Guest Player", email = null, isGuest = true)
                val updated = current.copy(photoPath = savedPath)
                storage.saveUser(updated)
                sound.playReady()
                _uiState.update { it.copy(user = updated) }
                showToast("Profile photo updated!")
            } else {
                showToast("Could not load selected image")
            }
        }
    }

    fun removeProfilePhoto() {
        val appContext = getApplication<Application>()
        runCatching { File(appContext.filesDir, "profile_avatar.jpg").delete() }
        val current = _uiState.value.user ?: return
        val updated = current.copy(photoPath = null)
        storage.saveUser(updated)
        sound.playCardTap()
        _uiState.update { it.copy(user = updated) }
        showToast("Profile photo removed")
    }

    fun logout() {
        cancelAllRoomAndGameJobs()
        cancelLobbyNoticeObserver()
        storage.saveUser(null)
        _uiState.update {
            it.copy(
                user = null,
                dailyBonus = com.example.data.DailyBonusState(),
                isFirebaseSignedIn = false,
                screen = AppScreen.LOGIN,
                showAdminPanelModal = false,
                showAdminPinModal = false,
                showDepositModal = false,
                showWithdrawModal = false,
                showScoreboardModal = false,
                showScoreNote = false,
                roundSummaryCountdownSeconds = 0,
                showMatchmakingModal = false,
                showBetTablesModal = false,
                openBetRooms = emptyList(),
                isBetRoomsLoading = false,
                betRoomsError = null,
                activeBetStakeReserved = 0.0,
                showGoogleSignInRequiredModal = false,
                activeRoomId = null,
                matchmakingRoom = null
            )
        }
    }

    fun deleteAccountAndData() {
        cancelAllRoomAndGameJobs()
        cancelLobbyNoticeObserver()
        storage.clearAllData()
        sound.enabled = true
        _uiState.value = HazariUiState(screen = AppScreen.LOGIN)
        showToast("All local data and account info have been deleted.")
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
            showToast("Please enter a valid amount")
            return
        }
        val minDeposit = if (currency == "USDT") WalletLimits.MIN_DEPOSIT_USDT else WalletLimits.MIN_DEPOSIT_BDT
        if (amount < minDeposit) {
            showToast(
                if (currency == "USDT") "Minimum deposit is 2 USDT"
                else "Minimum deposit is ৳250"
            )
            return
        }
        val cleanTx = txId.trim()
        if (cleanTx.length < 4) {
            showToast("Please enter a valid Transaction ID (TxID)")
            return
        }
        val userName = _uiState.value.user?.name ?: "Player"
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
        showToast("Deposit request submitted! Pending admin approval.")
    }

    fun openWithdrawModal() = _uiState.update { it.copy(showWithdrawModal = true) }
    fun closeWithdrawModal() = _uiState.update { it.copy(showWithdrawModal = false) }

    fun submitWithdrawRequest(currency: String, method: String, amountStr: String, destination: String) {
        val amount = amountStr.trim().toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            showToast("Please enter a valid withdrawal amount")
            return
        }
        val minWithdraw = if (currency == "USDT") WalletLimits.MIN_WITHDRAW_USDT else WalletLimits.MIN_WITHDRAW_BDT
        if (amount < minWithdraw) {
            showToast(
                if (currency == "USDT") "Minimum withdrawal is 5 USDT"
                else "Minimum withdrawal is ৳500"
            )
            return
        }
        val cleanDest = destination.trim()
        if (cleanDest.length < 6) {
            showToast(
                if (currency == "USDT") "Please enter a valid USDT wallet address"
                else "Please enter a valid $method number"
            )
            return
        }

        val currentWallet = _uiState.value.wallet
        val usdtRequired = if (currency == "USDT") amount else WalletLimits.bdtToUsdt(amount)
        if (usdtRequired > currentWallet.usdtBalance + 1e-9) {
            val availLabel = if (currency == "USDT") {
                "$${formatUsdt(currentWallet.usdtBalance)} USDT"
            } else {
                "৳${kotlin.math.round(currentWallet.bdtEquivalent).toInt()} (≈ $${formatUsdt(currentWallet.usdtBalance)} USDT)"
            }
            showToast("Insufficient balance! Available: $availLabel")
            return
        }

        val updatedUsdt = (currentWallet.usdtBalance - usdtRequired).coerceAtLeast(0.0)
        val newWallet = currentWallet.copy(
            usdtBalance = updatedUsdt,
            bdtBalance = WalletLimits.usdtToBdt(updatedUsdt)
        )

        val userName = _uiState.value.user?.name ?: "Player"
        val req = WithdrawRequest(
            id = "W" + UUID.randomUUID().toString().take(7).uppercase(),
            userName = userName,
            currency = currency,
            method = method,
            amount = amount,
            destination = cleanDest,
            timestamp = System.currentTimeMillis(),
            status = DepositStatus.PENDING
        )
        val updated = listOf(req) + _uiState.value.withdrawRequests
        storage.saveWallet(newWallet)
        storage.saveWithdraws(updated)
        sound.playReady()
        _uiState.update {
            it.copy(
                wallet = newWallet,
                withdrawRequests = updated,
                showWithdrawModal = false
            )
        }
        showToast("Withdraw request submitted! Pending admin approval.")
    }

    // ==================== ADMIN PANEL ====================

    fun openAdminPinModal() {
        if (!_uiState.value.isAdminUser) return
        _uiState.update { it.copy(showAdminPinModal = true, adminPinError = null) }
    }

    fun closeAdminPinModal() = _uiState.update {
        it.copy(showAdminPinModal = false, adminPinError = null)
    }

    fun verifyAdminPin(pin: String) {
        if (!_uiState.value.isAdminUser) return
        val cleanPin = pin.trim()
        val settings = _uiState.value.adminSettings
        if (!settings.hasCustomPin) {
            if (cleanPin.length !in 4..8 || !cleanPin.all { it.isDigit() }) {
                _uiState.update { it.copy(adminPinError = "Please choose a 4–8 digit numeric PIN") }
                return
            }
            val updated = settings.copy(adminPin = cleanPin, hasCustomPin = true)
            storage.saveAdminSettings(updated)
            sound.playReady()
            _uiState.update {
                it.copy(
                    adminSettings = updated,
                    showAdminPinModal = false,
                    showAdminPanelModal = true,
                    adminPinError = null
                )
            }
            showToast("Custom Admin PIN saved!")
            return
        }

        if (cleanPin == settings.adminPin) {
            sound.playReady()
            _uiState.update {
                it.copy(
                    showAdminPinModal = false,
                    showAdminPanelModal = true,
                    adminPinError = null
                )
            }
        } else {
            _uiState.update { it.copy(adminPinError = "Incorrect PIN! Please try again.") }
        }
    }

    fun closeAdminPanel() = _uiState.update { it.copy(showAdminPanelModal = false) }

    fun approveDeposit(id: String) {
        if (!_uiState.value.isAdminUser) return
        val current = _uiState.value.depositRequests
        val target = current.firstOrNull { it.id == id && it.status == DepositStatus.PENDING } ?: return
        val updatedRequests = current.map {
            if (it.id == id) it.copy(status = DepositStatus.APPROVED) else it
        }
        val oldWallet = _uiState.value.wallet
        val addedUsdt = if (target.currency == "USDT") target.amount else WalletLimits.bdtToUsdt(target.amount)
        var updatedUsdt = oldWallet.usdtBalance + addedUsdt

        // Trigger one-time ৳5 referral bonus for the inviter when the referred player's FIRST deposit is approved
        val currentUser = _uiState.value.user
        val currentKey = currentUser?.let { accountKeyFor(it.name, it.email, it.isGuest, it.phone) }
        val currentRecords = _uiState.value.referralRecords
        val matchedReferral = currentRecords.firstOrNull { rec ->
            rec.status == ReferralStatus.PENDING_DEPOSIT && (
                rec.referredUserName.equals(target.userName, ignoreCase = true) ||
                    (currentKey != null && rec.referredAccountKey == currentKey && target.userName.equals(currentUser.name, ignoreCase = true))
                )
        }

        var updatedRecords = currentRecords
        var updatedCredits = _uiState.value.pendingReferralCreditsBdt
        var referralToastSuffix = ""
        if (matchedReferral != null) {
            val bonusBdt = matchedReferral.bonusBdt
            val bonusUsdt = WalletLimits.bdtToUsdt(bonusBdt)
            updatedRecords = currentRecords.map { rec ->
                if (rec.id == matchedReferral.id) {
                    rec.copy(status = ReferralStatus.REWARDED, rewardedAt = System.currentTimeMillis())
                } else rec
            }
            storage.saveReferralRecords(updatedRecords)

            if (currentUser != null && currentUser.referralCode.equals(matchedReferral.referrerCode, ignoreCase = true)) {
                updatedUsdt += bonusUsdt
                referralToastSuffix = " • +৳${bonusBdt.toInt()} referral bonus added!"
            } else {
                val mutableCredits = updatedCredits.toMutableMap()
                mutableCredits[matchedReferral.referrerCode] = (mutableCredits[matchedReferral.referrerCode] ?: 0.0) + bonusBdt
                updatedCredits = mutableCredits
                storage.savePendingReferralCredits(updatedCredits)
                referralToastSuffix = " • Inviter ${matchedReferral.referrerCode} earned +৳${bonusBdt.toInt()}!"
            }
        }

        val newWallet = oldWallet.copy(
            usdtBalance = updatedUsdt,
            bdtBalance = WalletLimits.usdtToBdt(updatedUsdt),
            activeCurrency = target.currency
        )
        storage.saveDeposits(updatedRequests)
        storage.saveWallet(newWallet)
        sound.playTrickWin()
        _uiState.update {
            it.copy(
                depositRequests = updatedRequests,
                wallet = newWallet,
                referralRecords = updatedRecords,
                pendingReferralCreditsBdt = updatedCredits
            )
        }
        val msg = if (target.currency == "BDT") {
            "Approved: ৳${target.amount.toInt()} converted to +$${formatUsdt(addedUsdt)} USDT (1 USDT = ৳125)$referralToastSuffix"
        } else {
            "Approved: +$${formatUsdt(target.amount)} USDT$referralToastSuffix"
        }
        showToast(msg)
    }

    fun rejectDeposit(id: String) {
        if (!_uiState.value.isAdminUser) return
        val updatedRequests = _uiState.value.depositRequests.map {
            if (it.id == id && it.status == DepositStatus.PENDING) {
                it.copy(status = DepositStatus.REJECTED)
            } else it
        }
        storage.saveDeposits(updatedRequests)
        sound.playCardTap()
        _uiState.update { it.copy(depositRequests = updatedRequests) }
        showToast("Request rejected")
    }

    fun approveWithdraw(id: String) {
        if (!_uiState.value.isAdminUser) return
        val current = _uiState.value.withdrawRequests
        val target = current.firstOrNull { it.id == id && it.status == DepositStatus.PENDING } ?: return
        val updatedRequests = current.map {
            if (it.id == id) it.copy(status = DepositStatus.APPROVED) else it
        }
        storage.saveWithdraws(updatedRequests)
        sound.playTrickWin()
        _uiState.update { it.copy(withdrawRequests = updatedRequests) }
        val currLabel = if (target.currency == "BDT") "৳${target.amount.toInt()}" else "$${formatUsdt(target.amount)} USDT"
        showToast("Withdrawal approved: $currLabel (Demo)")
    }

    fun rejectWithdraw(id: String) {
        if (!_uiState.value.isAdminUser) return
        val current = _uiState.value.withdrawRequests
        val target = current.firstOrNull { it.id == id && it.status == DepositStatus.PENDING } ?: return
        val updatedRequests = current.map {
            if (it.id == id) it.copy(status = DepositStatus.REJECTED) else it
        }
        val oldWallet = _uiState.value.wallet
        val refundUsdt = if (target.currency == "USDT") target.amount else WalletLimits.bdtToUsdt(target.amount)
        val updatedUsdt = oldWallet.usdtBalance + refundUsdt
        val refundedWallet = oldWallet.copy(
            usdtBalance = updatedUsdt,
            bdtBalance = WalletLimits.usdtToBdt(updatedUsdt)
        )
        storage.saveWithdraws(updatedRequests)
        storage.saveWallet(refundedWallet)
        sound.playCardTap()
        _uiState.update {
            it.copy(
                withdrawRequests = updatedRequests,
                wallet = refundedWallet
            )
        }
        val currLabel = if (target.currency == "BDT") {
            "৳${target.amount.toInt()} (+$${formatUsdt(refundUsdt)} USDT)"
        } else {
            "$${formatUsdt(target.amount)} USDT"
        }
        showToast("Withdrawal rejected — refunded $currLabel")
    }

    private fun startLobbyNoticeObserver() {
        val repo = matchmakingRepo ?: return
        lobbyNoticeObserverJob?.cancel()
        lobbyNoticeObserverJob = viewModelScope.launch {
            repo.observeLobbyNotice().collect { remoteText ->
                if (remoteText == null) return@collect
                val clean = remoteText.trim().take(200)
                val current = _uiState.value.adminSettings
                if (clean != current.lobbyNotice) {
                    val updated = current.copy(lobbyNotice = clean)
                    storage.saveAdminSettings(updated)
                    _uiState.update { it.copy(adminSettings = updated) }
                }
            }
        }
    }

    private fun cancelLobbyNoticeObserver() {
        lobbyNoticeObserverJob?.cancel()
        lobbyNoticeObserverJob = null
    }

    fun publishLobbyNotice(noticeText: String) {
        if (!_uiState.value.isAdminUser) return
        val clean = noticeText.trim().take(200)
        val updated = _uiState.value.adminSettings.copy(lobbyNotice = clean)
        storage.saveAdminSettings(updated)
        _uiState.update { it.copy(adminSettings = updated) }
        sound.playReady()

        val repo = matchmakingRepo
        if (repo != null && _uiState.value.isFirebaseSignedIn) {
            viewModelScope.launch {
                val res = repo.publishLobbyNotice(clean)
                if (res.isSuccess) {
                    showToast(if (clean.isBlank()) "Lobby notice cleared!" else "Lobby notice published live!")
                } else {
                    showToast(if (clean.isBlank()) "Notice cleared locally (sync failed)." else "Notice saved locally (cloud sync failed).")
                }
            }
        } else {
            showToast(if (clean.isBlank()) "Lobby notice cleared!" else "Lobby notice published!")
        }
    }

    fun updateAdminWallets(
        usdtAddr: String,
        binanceUid: String,
        bdtNumber: String,
        newPin: String,
        bdtPaymentType: String
    ) {
        if (!_uiState.value.isAdminUser) return
        val old = _uiState.value.adminSettings
        val cleanNewPin = newPin.trim()
        val pinValid = cleanNewPin.length in 4..8 && cleanNewPin.all { it.isDigit() }
        val normalizedType = com.example.data.BdtPaymentTypes.normalize(bdtPaymentType)
        val updated = old.copy(
            usdtWalletAddress = usdtAddr.trim().ifBlank { old.usdtWalletAddress },
            binanceUid = binanceUid.trim(),
            bdtPaymentNumber = bdtNumber.trim().ifBlank { old.bdtPaymentNumber },
            bdtPaymentType = normalizedType,
            adminPin = if (pinValid) cleanNewPin else old.adminPin,
            hasCustomPin = if (pinValid) true else old.hasCustomPin
        )
        storage.saveAdminSettings(updated)
        sound.playReady()
        _uiState.update { it.copy(adminSettings = updated) }
        showToast(if (pinValid && cleanNewPin != old.adminPin) "Settings & custom Admin PIN saved!" else "Admin settings saved ($normalizedType)")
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

    private fun resolveOnlineDisplayName(firebaseUser: FirebaseUser): String =
        _uiState.value.user?.name?.takeIf { it.isNotBlank() && it != "Guest Player" }
            ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Player"

    fun startOnlineProMatchmaking() {
        openFreeTablesLobby()
    }

    private fun startFreeAutoMatchDirect() {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentFirebaseUser == null) {
            pendingOpenBetTables = false
            _uiState.update { it.copy(showGoogleSignInRequiredModal = true) }
            return
        }

        val repo = matchmakingRepo
        if (repo == null) {
            _uiState.update {
                it.copy(
                    showMatchmakingModal = true,
                    isMatchmakingLoading = false,
                    matchmakingError = "Could not connect to server. Please try again."
                )
            }
            return
        }

        val displayName = resolveOnlineDisplayName(currentFirebaseUser)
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
                        matchmakingError = "Server is not responding. Check your internet connection and try again."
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
                        matchmakingError = err.localizedMessage ?: "Matchmaking failed. Please check your internet connection."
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
                            matchmakingError = fsError?.localizedMessage ?: "Real-time connection lost."
                        )
                    }
                }
                .collect { room ->
                    if (room == null) return@collect
                    handleProRoomSnapshot(room, myUid)
                }
        }
        observeRoomChat(roomId, myUid, repo)
    }

    private fun observeRoomChat(
        roomId: String,
        myUid: String,
        repo: ProMatchmakingRepository
    ) {
        roomChatObserverJob?.cancel()
        seenChatMessageIds.clear()
        initialChatLoaded = false
        _uiState.update {
            it.copy(
                roomChatMessages = emptyList(),
                unreadChatCount = 0,
                chatError = null,
                localChatUid = myUid
            )
        }
        roomChatObserverJob = viewModelScope.launch {
            repo.observeRoomMessages(roomId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(chatError = fsError?.localizedMessage ?: "Chat connection lost.")
                    }
                }
                .collect { messages ->
                    val currentState = _uiState.value
                    val isModalOpen = currentState.showRoomChatModal
                    var newFromOthers = 0
                    if (initialChatLoaded) {
                        for (msg in messages) {
                            val key = msg.id.ifBlank { "${msg.senderUid}_${msg.text}" }
                            if (key !in seenChatMessageIds && msg.senderUid != myUid) {
                                newFromOthers++
                            }
                        }
                    } else {
                        initialChatLoaded = true
                    }
                    messages.forEach { msg ->
                        seenChatMessageIds.add(msg.id.ifBlank { "${msg.senderUid}_${msg.text}" })
                    }
                    if (!isModalOpen && newFromOthers > 0) {
                        sound.playCardTap()
                    }
                    _uiState.update {
                        it.copy(
                            roomChatMessages = messages,
                            unreadChatCount = if (isModalOpen) 0 else (it.unreadChatCount + newFromOthers).coerceAtMost(99),
                            chatError = null,
                            localChatUid = myUid
                        )
                    }
                }
        }
    }

    fun openRoomChatModal() {
        val state = _uiState.value
        if (state.gameMode != GameMode.ONLINE_PRO && state.gameMode != GameMode.ONLINE_BET) return
        _uiState.update {
            it.copy(
                showRoomChatModal = true,
                unreadChatCount = 0,
                chatError = null
            )
        }
    }

    fun closeRoomChatModal() {
        _uiState.update {
            it.copy(
                showRoomChatModal = false,
                chatError = null
            )
        }
    }

    fun sendRoomChatMessage(rawText: String) {
        val cleanText = rawText.trim().take(160)
        if (cleanText.isBlank()) return
        val state = _uiState.value
        if (state.gameMode != GameMode.ONLINE_PRO && state.gameMode != GameMode.ONLINE_BET) return
        val roomId = state.activeRoomId
        val repo = matchmakingRepo
        if (roomId.isNullOrBlank() || repo == null || !state.isFirebaseSignedIn) {
            _uiState.update { it.copy(chatError = "Connect to an online room to send messages.") }
            return
        }
        val senderName = state.user?.name?.trim()?.take(30)?.ifBlank { "Player" } ?: "Player"
        _uiState.update { it.copy(isSendingChat = true, chatError = null) }
        viewModelScope.launch {
            val result = repo.sendRoomMessage(
                roomId = roomId,
                senderName = senderName,
                text = cleanText
            )
            if (result.isSuccess) {
                sound.playCardTap()
                _uiState.update { it.copy(isSendingChat = false, chatError = null) }
            } else {
                val errMsg = result.exceptionOrNull()?.localizedMessage ?: "Failed to send message."
                _uiState.update { it.copy(isSendingChat = false, chatError = errMsg) }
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
            ensureBotFillCountdownStarted(room)
            return
        }

        if (room.status == "playing" && room.playerUids.size == 4 && room.dealtDeck.size == 52) {
            cancelBotFillCountdown()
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
                    val cards = cardIds.mapNotNull { cardFromId(it) }
                    val pName = room.playerNames[uid] ?: "Player"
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

                val canonicalDealerUid = room.playerUids[(room.roundNumber.toInt() - 1).mod(room.playerUids.size)]
                val onlineDealerSeat = orderedUids.indexOf(canonicalDealerUid).coerceAtLeast(0)
                sound.playReady()
                val isBetRoom = room.roomType == "bet" && room.betUsdt > 0.0
                _uiState.update {
                    it.copy(
                        screen = AppScreen.GAME,
                        gameMode = if (isBetRoom) GameMode.ONLINE_BET else GameMode.ONLINE_PRO,
                        tableBetUsdt = if (isBetRoom) room.betUsdt else 0.0,
                        activeBetStakeReserved = 0.0,
                        activeRoomId = room.id,
                        onlineSeatToUid = seatToUid,
                        isRoomHost = (room.hostUid == myUid),
                        showMatchmakingModal = false,
                        showBetTablesModal = false,
                        showScoreboardModal = false,
                        showScoreNote = false,
                        roundSummaryCountdownSeconds = 0,
                        roundNumber = room.roundNumber.toInt(),
                        dealerSeatIndex = onlineDealerSeat,
                        phase = GamePhase.ARRANGING,
                        seats = seats,
                        selectedCardIndex = null,
                        timeRemainingSeconds = 100,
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
                            seat.copy(cards = HazariEngine.sortContiguousGroupsByStrength(decoded), isReady = true)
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
            val isBetRoom = room.roomType == "bet" && room.betUsdt > 0.0
            val newAdminFees = if (isBetRoom) {
                val updatedFees = _uiState.value.adminFeeCollectedBdt + WalletLimits.ADMIN_FEE_BDT
                storage.saveAdminFeeCollectedBdt(updatedFees)
                updatedFees
            } else _uiState.value.adminFeeCollectedBdt
            val prize = if (isBetRoom && room.championUid == myUid) {
                val payout = WalletLimits.netBetPrizeUsdt(room.betUsdt)
                val w = _uiState.value.wallet
                val updatedUsdt = w.usdtBalance + payout
                val newWallet = w.copy(
                    usdtBalance = updatedUsdt,
                    bdtBalance = WalletLimits.usdtToBdt(updatedUsdt)
                )
                storage.saveWallet(newWallet)
                _uiState.update { it.copy(wallet = newWallet) }
                showToast("Champion! +$${formatUsdt(payout)} USDT added (৳10 admin fee deducted)")
                payout
            } else 0.0
            sound.playChampion()
            _uiState.update {
                it.copy(
                    seats = syncedSeats,
                    phase = GamePhase.MATCH_OVER,
                    championSeatIndex = winnerIdx,
                    onlinePrizeWonUsdt = prize,
                    adminFeeCollectedBdt = newAdminFees,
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

    private fun ensureBotFillCountdownStarted(room: ProRoom) {
        val currentCount = room.playerUids.size
        if (currentCount >= 4) {
            cancelBotFillCountdown()
            return
        }
        val state = _uiState.value
        if (!state.showMatchmakingModal || state.matchmakingError != null) return

        // If another real player joined while counting down, give them a brief fair window to fill to 4.
        if (botFillJob?.isActive == true) {
            if (currentCount > lastWaitingPlayerCount) {
                lastWaitingPlayerCount = currentCount
                if (_uiState.value.botFillCountdownSeconds < BOT_FILL_MIN_EXTEND_SECONDS) {
                    _uiState.update { it.copy(botFillCountdownSeconds = BOT_FILL_MIN_EXTEND_SECONDS) }
                }
            }
            return
        }

        lastWaitingPlayerCount = currentCount
        _uiState.update { it.copy(botFillCountdownSeconds = BOT_FILL_WAIT_SECONDS) }
        botFillJob = viewModelScope.launch {
            while (_uiState.value.botFillCountdownSeconds > 0) {
                delay(1000L)
                val curr = _uiState.value
                if (!curr.showMatchmakingModal || curr.matchmakingError != null) {
                    return@launch
                }
                val r = curr.matchmakingRoom
                if (r != null && (r.status != "waiting" || r.playerUids.size >= 4)) {
                    return@launch
                }
                _uiState.update {
                    it.copy(botFillCountdownSeconds = (it.botFillCountdownSeconds - 1).coerceAtLeast(0))
                }
            }
            val finalState = _uiState.value
            val finalRoom = finalState.matchmakingRoom
            if (finalState.showMatchmakingModal &&
                finalState.matchmakingError == null &&
                (finalRoom == null || (finalRoom.status == "waiting" && finalRoom.playerUids.size < 4))
            ) {
                startBotMatchFromWaitingRoom()
            }
        }
    }

    private fun cancelBotFillCountdown() {
        botFillJob?.cancel()
        botFillJob = null
        lastWaitingPlayerCount = 0
        if (_uiState.value.botFillCountdownSeconds != 0) {
            _uiState.update { it.copy(botFillCountdownSeconds = 0) }
        }
    }

    fun startBotMatchFromWaitingRoom() {
        val state = _uiState.value
        if (!state.showMatchmakingModal && state.matchmakingRoom == null) return
        val room = state.matchmakingRoom
        val roomId = state.activeRoomId
        val reserved = state.activeBetStakeReserved
        val realCount = room?.playerUids?.size ?: 1
        val isBet = room?.roomType == "bet" || reserved > 0.0
        val stakeUsdt = if (isBet) {
            if (reserved > 0.0) reserved else (room?.betUsdt?.takeIf { it > 0.0 } ?: state.selectedBetUsdt)
        } else 0.0
        val repo = matchmakingRepo

        cancelAllRoomAndGameJobs()

        _uiState.update {
            it.copy(
                showMatchmakingModal = false,
                isMatchmakingLoading = false,
                matchmakingError = null,
                matchmakingRoom = null,
                activeRoomId = null,
                botFillCountdownSeconds = 0,
                // Stake stays committed to the bot-filled betting match (prevent double-refund)
                activeBetStakeReserved = 0.0
            )
        }

        if (roomId != null && repo != null) {
            viewModelScope.launch {
                repo.leaveWaitingRoom(roomId)
            }
        }

        val mode = if (isBet) GameMode.ONLINE_BET else GameMode.FREE
        startLocalMatch(mode = mode, betUsdt = stakeUsdt)
        val toast = if (realCount <= 1) {
            "No other real players found — starting match with bots!"
        } else {
            "Only $realCount/4 players found — filling remaining seats with bots!"
        }
        showToast(toast)
    }

    fun cancelMatchmaking() {
        val roomId = _uiState.value.activeRoomId
        val reserved = _uiState.value.activeBetStakeReserved
        val repo = matchmakingRepo
        cancelBotFillCountdown()
        roomObserverJob?.cancel()
        roomObserverJob = null
        activeOnlineRoundKey = null
        showdownStartedForRoundKey = null

        if (reserved > 0.0) {
            val w = _uiState.value.wallet
            val refundedUsdt = w.usdtBalance + reserved
            val newWallet = w.copy(
                usdtBalance = refundedUsdt,
                bdtBalance = WalletLimits.usdtToBdt(refundedUsdt)
            )
            storage.saveWallet(newWallet)
            _uiState.update { it.copy(wallet = newWallet) }
            showToast("Search cancelled — refunded $${formatUsdt(reserved)} USDT")
        }

        _uiState.update {
            it.copy(
                showMatchmakingModal = false,
                isMatchmakingLoading = false,
                matchmakingError = null,
                matchmakingRoom = null,
                activeRoomId = null,
                activeBetStakeReserved = 0.0,
                botFillCountdownSeconds = 0
            )
        }

        if (roomId != null && repo != null) {
            viewModelScope.launch {
                repo.leaveWaitingRoom(roomId)
            }
        }
    }

    // ==================== OPEN TABLES LOBBY (FREE ONLINE & BETTING) ====================

    fun openFreeTablesLobby() = openTablesLobby(isFree = true)

    fun openBetTablesLobby() = openTablesLobby(isFree = false)

    private fun openTablesLobby(isFree: Boolean) {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentFirebaseUser == null) {
            pendingOpenBetTables = !isFree
            _uiState.update { it.copy(showGoogleSignInRequiredModal = true) }
            return
        }
        val repo = matchmakingRepo
        if (repo == null) {
            showToast("Could not connect to server. Please try again.")
            return
        }
        betRoomsObserverJob?.cancel()
        _uiState.update {
            it.copy(
                showBetTablesModal = true,
                isFreeTablesLobby = isFree,
                openBetRooms = emptyList(),
                isBetRoomsLoading = true,
                betRoomsError = null
            )
        }
        val roomType = if (isFree) "free" else "bet"
        betRoomsObserverJob = viewModelScope.launch {
            repo.observeWaitingRooms(roomType)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isBetRoomsLoading = false,
                            betRoomsError = fsError?.localizedMessage ?: "Could not load open tables."
                        )
                    }
                }
                .collect { rooms ->
                    _uiState.update {
                        it.copy(
                            openBetRooms = rooms,
                            isBetRoomsLoading = false,
                            betRoomsError = null
                        )
                    }
                }
        }
    }

    fun closeBetTablesModal() {
        betRoomsObserverJob?.cancel()
        betRoomsObserverJob = null
        _uiState.update { it.copy(showBetTablesModal = false, betRoomsError = null) }
    }

    fun joinFreeRoom(room: ProRoom) {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        val repo = matchmakingRepo ?: return
        val displayName = resolveOnlineDisplayName(currentFirebaseUser)
        val initial = displayName.take(1)

        cancelAllRoomAndGameJobs()
        _uiState.update {
            it.copy(
                showBetTablesModal = false,
                showMatchmakingModal = true,
                isMatchmakingLoading = true,
                matchmakingError = null,
                matchmakingRoom = room,
                activeRoomId = room.id,
                activeBetStakeReserved = 0.0
            )
        }

        viewModelScope.launch {
            val result = withTimeoutOrNull(15_000L) {
                repo.joinSpecificRoom(room.id, displayName, initial)
            }
            if (result?.getOrNull() != true) {
                _uiState.update {
                    it.copy(
                        showMatchmakingModal = false,
                        isMatchmakingLoading = false,
                        matchmakingRoom = null,
                        activeRoomId = null
                    )
                }
                showToast("That table is already full or closed. Please pick another.")
                openFreeTablesLobby()
                return@launch
            }
            _uiState.update { it.copy(isMatchmakingLoading = false) }
            observeProRoom(room.id, currentFirebaseUser.uid, repo)
        }
    }

    fun createFreeTable() {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        val repo = matchmakingRepo ?: return
        val displayName = resolveOnlineDisplayName(currentFirebaseUser)
        val initial = displayName.take(1)

        cancelAllRoomAndGameJobs()
        _uiState.update {
            it.copy(
                showBetTablesModal = false,
                showMatchmakingModal = true,
                isMatchmakingLoading = true,
                matchmakingError = null,
                matchmakingRoom = null,
                activeRoomId = null,
                activeBetStakeReserved = 0.0
            )
        }

        viewModelScope.launch {
            val result = withTimeoutOrNull(15_000L) {
                repo.createFreeRoom(displayName, initial)
            }
            val roomId = result?.getOrNull()
            if (roomId == null) {
                _uiState.update {
                    it.copy(
                        isMatchmakingLoading = false,
                        matchmakingError = "Could not create table. Check your connection and try again."
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(activeRoomId = roomId, isMatchmakingLoading = false) }
            observeProRoom(roomId, currentFirebaseUser.uid, repo)
        }
    }

    fun autoMatchFreeTable() {
        _uiState.update { it.copy(showBetTablesModal = false) }
        startFreeAutoMatchDirect()
    }

    private fun reserveStake(stakeUsdt: Double): Boolean {
        val balance = _uiState.value.wallet.usdtBalance
        if (balance + 1e-9 < stakeUsdt) {
            showToast("Insufficient USDT balance! Please deposit first.")
            _uiState.update { it.copy(showDepositModal = true) }
            return false
        }
        val updatedUsdt = (balance - stakeUsdt).coerceAtLeast(0.0)
        val newWallet = _uiState.value.wallet.copy(
            usdtBalance = updatedUsdt,
            bdtBalance = WalletLimits.usdtToBdt(updatedUsdt)
        )
        storage.saveWallet(newWallet)
        _uiState.update { it.copy(wallet = newWallet, activeBetStakeReserved = stakeUsdt) }
        return true
    }

    private fun refundReservedStake() {
        val reserved = _uiState.value.activeBetStakeReserved
        if (reserved <= 0.0) return
        val w = _uiState.value.wallet
        val refundedUsdt = w.usdtBalance + reserved
        val newWallet = w.copy(
            usdtBalance = refundedUsdt,
            bdtBalance = WalletLimits.usdtToBdt(refundedUsdt)
        )
        storage.saveWallet(newWallet)
        _uiState.update { it.copy(wallet = newWallet, activeBetStakeReserved = 0.0) }
    }

    fun joinBetRoom(room: ProRoom) {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        val repo = matchmakingRepo ?: return
        if (!reserveStake(room.betUsdt)) return

        val displayName = resolveOnlineDisplayName(currentFirebaseUser)
        val initial = displayName.take(1)

        cancelAllRoomAndGameJobs()
        _uiState.update {
            it.copy(
                showBetTablesModal = false,
                showMatchmakingModal = true,
                isMatchmakingLoading = true,
                matchmakingError = null,
                matchmakingRoom = room,
                activeRoomId = room.id
            )
        }

        viewModelScope.launch {
            val result = withTimeoutOrNull(15_000L) {
                repo.joinSpecificRoom(room.id, displayName, initial)
            }
            val joined = result?.getOrNull() == true
            if (!joined) {
                refundReservedStake()
                _uiState.update {
                    it.copy(
                        showMatchmakingModal = false,
                        isMatchmakingLoading = false,
                        matchmakingRoom = null,
                        activeRoomId = null
                    )
                }
                showToast("That table is already full or closed. Please pick another.")
                openBetTablesLobby()
                return@launch
            }
            _uiState.update { it.copy(isMatchmakingLoading = false) }
            observeProRoom(room.id, currentFirebaseUser.uid, repo)
        }
    }

    fun createBetTable(stakeUsdt: Double) {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        val repo = matchmakingRepo ?: return
        if (!reserveStake(stakeUsdt)) return

        val displayName = resolveOnlineDisplayName(currentFirebaseUser)
        val initial = displayName.take(1)

        cancelAllRoomAndGameJobs()
        _uiState.update {
            it.copy(
                selectedBetUsdt = stakeUsdt,
                showBetTablesModal = false,
                showMatchmakingModal = true,
                isMatchmakingLoading = true,
                matchmakingError = null,
                matchmakingRoom = null,
                activeRoomId = null
            )
        }

        viewModelScope.launch {
            val result = withTimeoutOrNull(15_000L) {
                repo.createBetRoom(displayName, initial, stakeUsdt)
            }
            val roomId = result?.getOrNull()
            if (roomId == null) {
                refundReservedStake()
                _uiState.update {
                    it.copy(
                        isMatchmakingLoading = false,
                        matchmakingError = "Could not create table. Check your connection and try again."
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(activeRoomId = roomId, isMatchmakingLoading = false) }
            observeProRoom(roomId, currentFirebaseUser.uid, repo)
        }
    }

    fun autoMatchBetTable(stakeUsdt: Double) {
        val currentFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        val repo = matchmakingRepo ?: return
        if (!reserveStake(stakeUsdt)) return

        val displayName = resolveOnlineDisplayName(currentFirebaseUser)
        val initial = displayName.take(1)

        cancelAllRoomAndGameJobs()
        _uiState.update {
            it.copy(
                selectedBetUsdt = stakeUsdt,
                showBetTablesModal = false,
                showMatchmakingModal = true,
                isMatchmakingLoading = true,
                matchmakingError = null,
                matchmakingRoom = null,
                activeRoomId = null
            )
        }

        viewModelScope.launch {
            val result = withTimeoutOrNull(15_000L) {
                repo.findOrCreateBetRoom(displayName, initial, stakeUsdt)
            }
            val roomId = result?.getOrNull()
            if (roomId == null) {
                refundReservedStake()
                _uiState.update {
                    it.copy(
                        isMatchmakingLoading = false,
                        matchmakingError = "Could not match right now. Check your connection and try again."
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(activeRoomId = roomId, isMatchmakingLoading = false) }
            observeProRoom(roomId, currentFirebaseUser.uid, repo)
        }
    }

    // ==================== GAME FLOW (FREE / ONLINE PRO / ONLINE BET) ====================

    fun startFreeGame() {
        startLocalMatch(GameMode.FREE, 0.0)
    }

    fun startOnlineGame() {
        openBetTablesLobby()
    }

    private fun startLocalMatch(mode: GameMode, betUsdt: Double) {
        cancelAllRoomAndGameJobs()
        val humanName = _uiState.value.user?.name ?: "You"
        val initialSeats = listOf(
            PlayerSeat(index = 0, name = humanName, isHuman = true, avatarInitial = humanName.take(1)),
            PlayerSeat(index = 1, name = "Safi", isHuman = false, avatarInitial = "S"),
            PlayerSeat(index = 2, name = "Nisha", isHuman = false, avatarInitial = "N"),
            PlayerSeat(index = 3, name = "Rakib", isHuman = false, avatarInitial = "R")
        )
        val hands = HazariEngine.dealHands()
        val dealtSeats = initialSeats.mapIndexed { idx, seat ->
            val rawCards = hands[idx]
            val finalCards = if (seat.isHuman) {
                rawCards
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
                dealerSeatIndex = 0,
                roundHistory = emptyList(),
                phase = GamePhase.ARRANGING,
                seats = dealtSeats,
                selectedCardIndex = null,
                timeRemainingSeconds = 100,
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

    private fun isSyncedOnlineRoom(state: HazariUiState): Boolean =
        (state.gameMode == GameMode.ONLINE_PRO || state.gameMode == GameMode.ONLINE_BET) &&
            state.activeRoomId != null

    fun startNextRound() {
        roundAutoAdvanceJob?.cancel()
        roundAutoAdvanceJob = null
        val state = _uiState.value
        if (isSyncedOnlineRoom(state)) {
            val roomId = state.activeRoomId ?: return
            if (!state.isRoomHost) {
                showToast("Host is starting the next round, please wait...")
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
                    roomId = roomId,
                    nextRoundNumber = (state.roundNumber + 1).toLong(),
                    updatedScores = updatedScores
                )
                res.onFailure {
                    showToast("Could not start the next round, please try again.")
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
                if (isSyncedOnlineRoom(current) && !current.isRoomHost) {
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
            if (_uiState.value.activeRoomId != null) {
                openBetTablesLobby()
                return
            }
            val bet = _uiState.value.tableBetUsdt
            if (_uiState.value.wallet.usdtBalance < bet) {
                leaveGame()
                showToast("Insufficient USDT balance for a rematch")
                return
            }
            val updatedUsdt = (_uiState.value.wallet.usdtBalance - bet).coerceAtLeast(0.0)
            val newWallet = _uiState.value.wallet.copy(
                usdtBalance = updatedUsdt,
                bdtBalance = WalletLimits.usdtToBdt(updatedUsdt)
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
                rawCards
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
                dealerSeatIndex = (roundNumber - 1).mod(4),
                phase = GamePhase.ARRANGING,
                seats = dealtSeats,
                selectedCardIndex = null,
                timeRemainingSeconds = 100,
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
        showToast("Sorted by suit!")
    }

    fun onPlayerReady(autoTriggered: Boolean = false) {
        val state = _uiState.value
        if (state.phase != GamePhase.ARRANGING) return

        if (isSyncedOnlineRoom(state)) {
            val roomId = state.activeRoomId ?: return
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
                val res = repo.submitReadyHand(roomId, orderedIds)
                res.onFailure {
                    _uiState.update { it.copy(waitingForOnlineReady = false) }
                    showToast("Failed to submit ready hand, please try again.")
                }
            }
            return
        }

        timerJob?.cancel()
        botReadyJob?.cancel()

        val updatedSeats = state.seats.map { seat ->
            seat.copy(cards = HazariEngine.sortContiguousGroupsByStrength(seat.cards), isReady = true)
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
            var currentLeadSeat = _uiState.value.dealerSeatIndex
            val roundPointsMap = mutableMapOf(0 to 0, 1 to 0, 2 to 0, 3 to 0)

            for (groupIdx in 0..3) {
                val result = HazariEngine.resolveGroupShowdown(groupIdx, workingSeats, currentLeadSeat)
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
                currentLeadSeat = result.winnerSeatIndex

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
                val isBetMatch = currentState.gameMode == GameMode.ONLINE_BET && currentState.tableBetUsdt > 0.0
                val newAdminFees = if (isBetMatch) {
                    val updatedFees = currentState.adminFeeCollectedBdt + WalletLimits.ADMIN_FEE_BDT
                    storage.saveAdminFeeCollectedBdt(updatedFees)
                    updatedFees
                } else currentState.adminFeeCollectedBdt

                val prize = if (leader.isHuman && isBetMatch) {
                    val payout = WalletLimits.netBetPrizeUsdt(currentState.tableBetUsdt)
                    val w = currentState.wallet
                    val updatedUsdt = w.usdtBalance + payout
                    val newWallet = w.copy(
                        usdtBalance = updatedUsdt,
                        bdtBalance = WalletLimits.usdtToBdt(updatedUsdt)
                    )
                    storage.saveWallet(newWallet)
                    _uiState.update { it.copy(wallet = newWallet) }
                    showToast("Champion! +$${formatUsdt(payout)} USDT added (৳10 admin fee deducted)")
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
                        onlinePrizeWonUsdt = prize,
                        adminFeeCollectedBdt = newAdminFees
                    )
                }

                // Host locks synced online match (Free Online or Betting) as finished in Firestore
                if (isSyncedOnlineRoom(currentState) && currentState.isRoomHost) {
                    val roomId = currentState.activeRoomId ?: return@launch
                    val champUid = currentState.onlineSeatToUid[leader.index] ?: ""
                    val finalScores = currentState.onlineSeatToUid.entries.associate { (sIdx, uid) ->
                        uid to (workingSeats.firstOrNull { it.index == sIdx }?.totalScore ?: 0).toLong()
                    }
                    matchmakingRepo?.finishMatch(roomId, champUid, finalScores)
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
                botFillCountdownSeconds = 0,
                activeRoomId = null,
                matchmakingRoom = null,
                waitingForOnlineReady = false,
                activeShowdown = null,
                championSeatIndex = null,
                showRoomChatModal = false,
                roomChatMessages = emptyList(),
                unreadChatCount = 0,
                isSendingChat = false,
                chatError = null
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
        cancelBotFillCountdown()
        roomObserverJob?.cancel()
        roomObserverJob = null
        roomChatObserverJob?.cancel()
        roomChatObserverJob = null
        seenChatMessageIds.clear()
        initialChatLoaded = false
        betRoomsObserverJob?.cancel()
        betRoomsObserverJob = null
        activeOnlineRoundKey = null
        showdownStartedForRoundKey = null
    }

    override fun onCleared() {
        super.onCleared()
        cancelAllRoomAndGameJobs()
        cancelLobbyNoticeObserver()
        toastJob?.cancel()
        sound.release()
    }
}
