package com.example.data

import com.example.game.PlayerSeat
import com.example.game.ShowdownResult

enum class AppScreen {
    LOGIN,
    LOBBY,
    GAME
}

enum class LobbyTab {
    CLASSIC_FREE,
    BETTING,
    ACCOUNT
}

enum class GameMode {
    FREE,
    ONLINE_PRO,
    ONLINE_BET
}

enum class GamePhase {
    ARRANGING,
    SHOWDOWN,
    ROUND_SUMMARY,
    MATCH_OVER
}

enum class DepositStatus(val bnLabel: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

data class UserProfile(
    val name: String,
    val email: String?,
    val isGuest: Boolean,
    val country: String = "Bangladesh",
    val countryFlag: String = "\uD83C\uDDE7\uD83C\uDDE9",
    val photoPath: String? = null,
    val referralCode: String = "",
    val referredByCode: String? = null,
    val phone: String? = null
)

data class RegisteredPhoneAccount(
    val phone: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

object WalletLimits {
    const val BDT_PER_USDT = 125.0
    const val MIN_DEPOSIT_USDT = 2.0
    const val MIN_DEPOSIT_BDT = 250.0
    const val MIN_WITHDRAW_USDT = 5.0
    const val MIN_WITHDRAW_BDT = 500.0
    const val REFERRAL_BONUS_BDT = 5.0
    const val DAILY_BONUS_BDT = 1.0
    const val ADMIN_FEE_BDT = 10.0

    fun bdtToUsdt(bdt: Double): Double = kotlin.math.round((bdt / BDT_PER_USDT) * 100.0) / 100.0
    fun bdtToUsdtExact(bdt: Double): Double = kotlin.math.round((bdt / BDT_PER_USDT) * 1000.0) / 1000.0
    fun usdtToBdt(usdt: Double): Double = usdt * BDT_PER_USDT
    val referralBonusUsdt: Double get() = bdtToUsdt(REFERRAL_BONUS_BDT)
    val dailyBonusUsdtExact: Double get() = bdtToUsdtExact(DAILY_BONUS_BDT)
    val adminFeeUsdt: Double get() = bdtToUsdt(ADMIN_FEE_BDT)

    fun netBetPrizeUsdt(stakeUsdt: Double): Double {
        if (stakeUsdt <= 0.0) return 0.0
        val gross = stakeUsdt * 4.0
        return kotlin.math.round((gross - adminFeeUsdt).coerceAtLeast(0.0) * 100.0) / 100.0
    }
}

enum class ReferralStatus(val label: String) {
    PENDING_DEPOSIT("Pending Deposit"),
    REWARDED("Rewarded +৳5")
}

data class ReferralRecord(
    val id: String,
    val referrerCode: String,
    val referredUserName: String,
    val referredAccountKey: String,
    val bonusBdt: Double = WalletLimits.REFERRAL_BONUS_BDT,
    val status: ReferralStatus = ReferralStatus.PENDING_DEPOSIT,
    val createdAt: Long,
    val rewardedAt: Long? = null
)

data class WalletState(
    val usdtBalance: Double = 0.00,
    val bdtBalance: Double = usdtBalance * WalletLimits.BDT_PER_USDT,
    val activeCurrency: String? = null // "USDT", "BDT", or null (show both until a deposit is approved)
) {
    val bdtEquivalent: Double
        get() = WalletLimits.usdtToBdt(usdtBalance)
}

data class DailyBonusState(
    val bonusBalance: Int = 0,
    val lastClaimDate: String = "",
    val streakDays: Int = 0,
    val claimedToday: Boolean = false
)

data class DepositRequest(
    val id: String,
    val userName: String,
    val currency: String, // "USDT" or "BDT"
    val amount: Double,
    val txId: String,
    val timestamp: Long,
    val status: DepositStatus = DepositStatus.PENDING
)

data class WithdrawRequest(
    val id: String,
    val userName: String,
    val currency: String, // "USDT" or "BDT"
    val method: String,   // "BEP-20", "bKash", "Nagad", "Rocket"
    val amount: Double,
    val destination: String,
    val timestamp: Long,
    val status: DepositStatus = DepositStatus.PENDING
)

data class CountryDialCode(
    val flag: String,
    val name: String,
    val dialCode: String,
    val example: String
)

object CountryDialCodes {
    val ALL = listOf(
        CountryDialCode("\uD83C\uDDE7\uD83C\uDDE9", "Bangladesh", "+880", "17XXXXXXXX"),
        CountryDialCode("\uD83C\uDDEE\uD83C\uDDF3", "India", "+91", "98XXXXXXXX"),
        CountryDialCode("\uD83C\uDDF5\uD83C\uDDF0", "Pakistan", "+92", "30XXXXXXXX"),
        CountryDialCode("\uD83C\uDDF8\uD83C\uDDE6", "Saudi Arabia", "+966", "5XXXXXXXX"),
        CountryDialCode("\uD83C\uDDE6\uD83C\uDDEA", "UAE", "+971", "5XXXXXXXX"),
        CountryDialCode("\uD83C\uDDF2\uD83C\uDDFE", "Malaysia", "+60", "1XXXXXXXX"),
        CountryDialCode("\uD83C\uDDF8\uD83C\uDDEC", "Singapore", "+65", "8XXXXXXX"),
        CountryDialCode("\uD83C\uDDEC\uD83C\uDDE7", "United Kingdom", "+44", "7XXXXXXXXX"),
        CountryDialCode("\uD83C\uDDFA\uD83C\uDDF8", "USA / Canada", "+1", "555XXXXXXX"),
        CountryDialCode("\uD83C\uDDF4\uD83C\uDDF2", "Oman", "+968", "9XXXXXXX"),
        CountryDialCode("\uD83C\uDDF6\uD83C\uDDE6", "Qatar", "+974", "5XXXXXXX"),
        CountryDialCode("\uD83C\uDDF0\uD83C\uDDFC", "Kuwait", "+965", "5XXXXXXX")
    )
    val DEFAULT = ALL.first()
}

object AdminConfig {
    const val ADMIN_EMAIL = "amirakash8@gmail.com"
    const val ADMIN_PHONE = "01786735988"

    fun normalizePhone(raw: String?): String {
        val cleaned = raw.orEmpty().replace(Regex("[^0-9+]"), "")
        if (cleaned.isBlank()) return ""
        val hasPlus = cleaned.startsWith("+")
        val digits = cleaned.replace("+", "")
        if (digits.isBlank()) return ""
        return when {
            cleaned.startsWith("+880") && digits.length >= 12 -> {
                val national = digits.removePrefix("880").trimStart('0')
                if (national.startsWith("1") && national.length == 10) "0$national" else "+880$national"
            }
            digits.startsWith("8801") && digits.length >= 13 -> {
                "0" + digits.removePrefix("880")
            }
            digits.startsWith("01") && digits.length == 11 -> digits
            hasPlus -> "+$digits"
            else -> digits
        }
    }

    fun combineWithDialCode(dialCode: String, rawLocal: String): String {
        val cleaned = rawLocal.trim().replace(Regex("[^0-9+]"), "")
        if (cleaned.isBlank()) return ""
        if (cleaned.startsWith("+")) return normalizePhone(cleaned)
        val normDial = "+" + dialCode.replace(Regex("[^0-9]"), "")
        val localDigits = cleaned.replace("+", "")
        if (localDigits.isBlank()) return ""
        if (normDial == "+880") {
            val national = localDigits.removePrefix("880").trimStart('0')
            return normalizePhone("+880$national")
        }
        val dialDigits = normDial.removePrefix("+")
        val national = if (localDigits.startsWith(dialDigits) && localDigits.length > dialDigits.length + 6) {
            localDigits.removePrefix(dialDigits).trimStart('0')
        } else {
            localDigits.trimStart('0')
        }
        return normalizePhone("$normDial$national")
    }

    fun isValidPhone(normalized: String): Boolean {
        if (normalized.isBlank()) return false
        return normalized.matches(Regex("^01[3-9]\\d{8}$")) ||
            normalized.matches(Regex("^\\+[1-9]\\d{6,14}$")) ||
            normalized.matches(Regex("^\\d{10,15}$"))
    }
}

object BdtPaymentTypes {
    const val SEND_MONEY = "Send Money"
    const val CASH_OUT = "Cash Out"
    val ALL = listOf(SEND_MONEY, CASH_OUT)

    fun normalize(raw: String?): String =
        if (raw?.trim().equals(CASH_OUT, ignoreCase = true)) CASH_OUT else SEND_MONEY
}

data class AdminSettings(
    val usdtWalletAddress: String = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
    val binanceUid: String = "",
    val bdtPaymentNumber: String = "01700-000000",
    val bdtPaymentType: String = BdtPaymentTypes.SEND_MONEY,
    val adminPin: String = "",
    val hasCustomPin: Boolean = false,
    val lobbyNotice: String = ""
)

data class RoundScoreRecord(
    val roundNumber: Int,
    val pointsBySeat: Map<Int, Int>,
    val totalsAfterBySeat: Map<Int, Int>
)

data class HazariUiState(
    val screen: AppScreen = AppScreen.LOGIN,
    val lobbyTab: LobbyTab = LobbyTab.CLASSIC_FREE,
    val user: UserProfile? = null,
    val wallet: WalletState = WalletState(),
    val dailyBonus: DailyBonusState = DailyBonusState(),
    val soundEnabled: Boolean = true,
    val selectedBetUsdt: Double = 0.50,

    // Deposit, Withdraw, Referral & Admin
    val depositRequests: List<DepositRequest> = emptyList(),
    val withdrawRequests: List<WithdrawRequest> = emptyList(),
    val referralRecords: List<ReferralRecord> = emptyList(),
    val pendingReferralCreditsBdt: Map<String, Double> = emptyMap(),
    val adminFeeCollectedBdt: Double = 0.0,
    val adminSettings: AdminSettings = AdminSettings(),
    val showGmailModal: Boolean = false,
    val showDepositModal: Boolean = false,
    val showWithdrawModal: Boolean = false,
    val showAdminPinModal: Boolean = false,
    val showAdminPanelModal: Boolean = false,
    val showRulesModal: Boolean = false,
    val showScoreboardModal: Boolean = false,
    val showScoreNote: Boolean = false,
    val roundSummaryCountdownSeconds: Int = 0,
    val showMatchmakingModal: Boolean = false,
    val showBetTablesModal: Boolean = false,
    val isFreeTablesLobby: Boolean = false,
    val openBetRooms: List<ProRoom> = emptyList(),
    val isBetRoomsLoading: Boolean = false,
    val betRoomsError: String? = null,
    val activeBetStakeReserved: Double = 0.0,
    val showGoogleSignInRequiredModal: Boolean = false,
    val isMatchmakingLoading: Boolean = false,
    val matchmakingRoom: ProRoom? = null,
    val matchmakingError: String? = null,
    val botFillCountdownSeconds: Int = 0,
    val isFirebaseSignedIn: Boolean = false,
    val phoneLoginError: String? = null,
    val adminPinError: String? = null,
    val toastMessage: String? = null,

    // Active Game State
    val gameMode: GameMode = GameMode.FREE,
    val activeRoomId: String? = null,
    val onlineSeatToUid: Map<Int, String> = emptyMap(),
    val isRoomHost: Boolean = false,
    val waitingForOnlineReady: Boolean = false,
    val tableBetUsdt: Double = 0.0,
    val roundNumber: Int = 1,
    val dealerSeatIndex: Int = 0,
    val phase: GamePhase = GamePhase.ARRANGING,
    val seats: List<PlayerSeat> = emptyList(),
    val selectedCardIndex: Int? = null,
    val timeRemainingSeconds: Int = 100,
    val orderWarnings: Set<Int> = emptySet(),
    val activeShowdown: ShowdownResult? = null,
    val showdownStep: Int = -1,
    val flyingToWinner: Boolean = false,
    val roundHistory: List<RoundScoreRecord> = emptyList(),
    val championSeatIndex: Int? = null,
    val onlinePrizeWonUsdt: Double = 0.0,

    // In-Game Online Room Chat
    val showRoomChatModal: Boolean = false,
    val roomChatMessages: List<RoomChatMessage> = emptyList(),
    val unreadChatCount: Int = 0,
    val isSendingChat: Boolean = false,
    val chatError: String? = null,
    val localChatUid: String = ""
) {
    val pendingDepositCount: Int
        get() = depositRequests.count { it.status == DepositStatus.PENDING }

    val pendingWithdrawCount: Int
        get() = withdrawRequests.count { it.status == DepositStatus.PENDING }

    val pendingAdminCount: Int
        get() = pendingDepositCount + pendingWithdrawCount

    val isAdminUser: Boolean
        get() {
            val u = user ?: return false
            if (u.isGuest) return false
            val phoneMatch = !u.phone.isNullOrBlank() &&
                AdminConfig.normalizePhone(u.phone) == AdminConfig.ADMIN_PHONE
            val verifiedEmailMatch = isFirebaseSignedIn &&
                !u.email.isNullOrBlank() &&
                u.email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true)
            return phoneMatch || verifiedEmailMatch
        }

    val myReferralRecords: List<ReferralRecord>
        get() {
            val code = user?.referralCode?.takeIf { it.isNotBlank() } ?: return emptyList()
            return referralRecords.filter { it.referrerCode == code }
        }

    val myReferralRewardedCount: Int
        get() = myReferralRecords.count { it.status == ReferralStatus.REWARDED }

    val myReferralEarnedBdt: Double
        get() = myReferralRecords
            .filter { it.status == ReferralStatus.REWARDED }
            .sumOf { it.bonusBdt }

    val humanSeat: PlayerSeat?
        get() = seats.firstOrNull { it.isHuman }
}

fun formatUsdt(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        amount.toInt().toString()
    } else {
        "%.2f".format(amount)
    }
}
