package com.example.data

import com.example.game.PlayerSeat
import com.example.game.ShowdownResult

enum class AppScreen {
    LOGIN,
    LOBBY,
    GAME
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
    PENDING("পেন্ডিং"),
    APPROVED("অনুমোদিত"),
    REJECTED("বাতিল")
}

data class UserProfile(
    val name: String,
    val email: String?,
    val isGuest: Boolean
)

data class WalletState(
    val usdtBalance: Double = 25.00,
    val bdtBalance: Double = 500.00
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

data class AdminSettings(
    val usdtWalletAddress: String = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
    val bdtPaymentNumber: String = "01700-000000",
    val adminPin: String = "1234"
)

data class RoundScoreRecord(
    val roundNumber: Int,
    val pointsBySeat: Map<Int, Int>,
    val totalsAfterBySeat: Map<Int, Int>
)

data class HazariUiState(
    val screen: AppScreen = AppScreen.LOGIN,
    val user: UserProfile? = null,
    val wallet: WalletState = WalletState(),
    val soundEnabled: Boolean = true,
    val selectedBetUsdt: Double = 0.50,

    // Deposit & Admin
    val depositRequests: List<DepositRequest> = emptyList(),
    val adminSettings: AdminSettings = AdminSettings(),
    val showGmailModal: Boolean = false,
    val showDepositModal: Boolean = false,
    val showAdminPinModal: Boolean = false,
    val showAdminPanelModal: Boolean = false,
    val showRulesModal: Boolean = false,
    val showScoreboardModal: Boolean = false,
    val showScoreNote: Boolean = false,
    val roundSummaryCountdownSeconds: Int = 0,
    val showMatchmakingModal: Boolean = false,
    val showGoogleSignInRequiredModal: Boolean = false,
    val isMatchmakingLoading: Boolean = false,
    val matchmakingRoom: ProRoom? = null,
    val matchmakingError: String? = null,
    val isFirebaseSignedIn: Boolean = false,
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
    val phase: GamePhase = GamePhase.ARRANGING,
    val seats: List<PlayerSeat> = emptyList(),
    val selectedCardIndex: Int? = null,
    val timeRemainingSeconds: Int = 120,
    val orderWarnings: Set<Int> = emptySet(),
    val activeShowdown: ShowdownResult? = null,
    val showdownStep: Int = -1,
    val flyingToWinner: Boolean = false,
    val roundHistory: List<RoundScoreRecord> = emptyList(),
    val championSeatIndex: Int? = null,
    val onlinePrizeWonUsdt: Double = 0.0
) {
    val pendingDepositCount: Int
        get() = depositRequests.count { it.status == DepositStatus.PENDING }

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
