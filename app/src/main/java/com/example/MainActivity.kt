package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.example.data.AppScreen
import com.example.data.GamePhase
import com.example.ui.components.AdminPanelModal
import com.example.ui.components.AdminPinModal
import com.example.ui.components.BetTablesModal
import com.example.ui.components.ChampionModal
import com.example.ui.components.DepositModal
import com.example.ui.components.GmailLoginModal
import com.example.ui.components.GoogleSignInRequiredModal
import com.example.ui.components.MatchmakingModal
import com.example.ui.components.RulesModal
import com.example.ui.components.ScoreboardModal
import com.example.ui.components.WithdrawModal
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.HazariTheme
import com.example.viewmodel.HazariViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HazariTheme {
                HazariApp()
            }
        }
    }
}

@Composable
fun HazariApp(viewModel: HazariViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.screen, activity) {
        activity?.requestedOrientation = when (state.screen) {
            AppScreen.GAME -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            AppScreen.LOGIN, AppScreen.LOBBY -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    var isGoogleSignInLoading by remember { mutableStateOf(false) }
    var googleSignInError by remember { mutableStateOf<String?>(null) }

    val launchGoogleSignIn = {
        val cm = runCatching { CredentialManager.create(context) }.getOrNull()
        if (cm == null) {
            val msg = "Google Sign-In is unavailable on this device. Please play in Guest Mode."
            googleSignInError = msg
            viewModel.showToast(msg)
        } else {
            isGoogleSignInLoading = true
            googleSignInError = null
            onGoogleSignInClicked(
                context = context,
                credentialManager = cm,
                scope = scope,
                onAuthSuccess = { fbUser ->
                    isGoogleSignInLoading = false
                    googleSignInError = null
                    viewModel.onGoogleSignedIn(fbUser)
                },
                onAuthError = { msg ->
                    isGoogleSignInLoading = false
                    googleSignInError = msg
                    viewModel.showToast(msg)
                },
                onAuthCancelled = {
                    isGoogleSignInLoading = false
                }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (state.screen) {
            AppScreen.LOGIN -> LoginScreen(
                onLoginWithPhone = { name, phone, country ->
                    viewModel.loginWithPhone(
                        nameInput = name,
                        phoneInput = phone,
                        dialCode = country.dialCode,
                        countryName = country.name,
                        countryFlag = country.flag
                    )
                },
                onLoginGuest = {
                    googleSignInError = null
                    isGoogleSignInLoading = false
                    viewModel.loginAsGuest()
                },
                onClearError = viewModel::clearPhoneLoginError,
                loginError = state.phoneLoginError
            )

            AppScreen.LOBBY -> LobbyScreen(
                state = state,
                onSelectTab = { viewModel.selectLobbyTab(it) },
                onStartFree = { viewModel.startFreeGame() },
                onStartOnlinePro = { viewModel.startOnlineProMatchmaking() },
                onSelectBet = { viewModel.selectBet(it) },
                onStartOnline = { viewModel.startOnlineGame() },
                onOpenDeposit = { viewModel.openDepositModal() },
                onOpenWithdraw = { viewModel.openWithdrawModal() },
                onClaimDailyBonus = { viewModel.claimDailyLoginBonus() },
                onApplyReferralCode = { viewModel.applyReferralCode(it) },
                onShowToast = { viewModel.showToast(it) },
                onToggleSound = { viewModel.toggleSound() },
                onOpenAdminPin = { viewModel.openAdminPinModal() },
                onOpenRules = { viewModel.openRulesModal() },
                onUpdateName = { viewModel.updateProfileName(it) },
                onUpdateCountry = { country, flag -> viewModel.updateProfileCountry(country, flag) },
                onPickPhoto = { viewModel.saveProfilePhoto(it) },
                onRemovePhoto = { viewModel.removeProfilePhoto() },
                onLogout = {
                    val wasSignedIn = state.isFirebaseSignedIn
                    viewModel.logout()
                    if (wasSignedIn) {
                        val cm = runCatching { CredentialManager.create(context) }.getOrNull()
                        if (cm != null) {
                            signOutGoogle(cm, scope)
                        }
                    }
                },
                onDeleteAccountData = {
                    val wasSignedIn = state.isFirebaseSignedIn
                    viewModel.deleteAccountAndData()
                    if (wasSignedIn) {
                        val cm = runCatching { CredentialManager.create(context) }.getOrNull()
                        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                        if (currentUser != null) {
                            runCatching {
                                currentUser.delete().addOnCompleteListener {
                                    if (cm != null) {
                                        signOutGoogle(cm, scope)
                                    } else {
                                        runCatching { Firebase.auth.signOut() }
                                    }
                                }
                            }.onFailure {
                                if (cm != null) {
                                    signOutGoogle(cm, scope)
                                } else {
                                    runCatching { Firebase.auth.signOut() }
                                }
                            }
                        } else if (cm != null) {
                            signOutGoogle(cm, scope)
                        }
                    }
                }
            )

            AppScreen.GAME -> GameTableScreen(
                state = state,
                onBackToLobby = { viewModel.leaveGame() },
                onCardTapped = { viewModel.onCardTapped(it) },
                onSwapCards = { from, to -> viewModel.moveCard(from, to) },
                onAutoSort = { viewModel.autoSortHumanHand() },
                onReady = { viewModel.onPlayerReady(autoTriggered = false) },
                onOpenScoreboard = { viewModel.openScoreboardModal() },
                onToggleSound = { viewModel.toggleSound() },
                onOpenRules = { viewModel.openRulesModal() },
                onToggleScoreNote = { viewModel.toggleScoreNote() },
                onDismissScoreNote = { viewModel.hideScoreNote() },
                onOpenChat = { viewModel.openRoomChatModal() }
            )
        }

        // ==================== GLOBAL MODALS ====================
        if (state.showGmailModal) {
            GmailLoginModal(
                onDismiss = viewModel::closeGmailModal,
                onSubmit = viewModel::submitGmailLogin
            )
        }

        if (state.showGoogleSignInRequiredModal) {
            GoogleSignInRequiredModal(
                isLoading = isGoogleSignInLoading,
                errorMessage = googleSignInError,
                onSignInClick = launchGoogleSignIn,
                onDismiss = viewModel::closeGoogleSignInRequiredModal
            )
        }

        if (state.showBetTablesModal) {
            val isFree = state.isFreeTablesLobby
            BetTablesModal(
                openRooms = state.openBetRooms,
                selectedBetUsdt = state.selectedBetUsdt,
                userUsdtBalance = state.wallet.usdtBalance,
                isLoading = state.isBetRoomsLoading,
                errorMessage = state.betRoomsError,
                isFreeMode = isFree,
                onJoinRoom = { room -> if (isFree) viewModel.joinFreeRoom(room) else viewModel.joinBetRoom(room) },
                onCreateRoom = { stake -> if (isFree) viewModel.createFreeTable() else viewModel.createBetTable(stake) },
                onAutoMatch = { stake -> if (isFree) viewModel.autoMatchFreeTable() else viewModel.autoMatchBetTable(stake) },
                onDismiss = viewModel::closeBetTablesModal
            )
        }

        if (state.showMatchmakingModal) {
            MatchmakingModal(
                room = state.matchmakingRoom,
                isLoading = state.isMatchmakingLoading,
                errorMessage = state.matchmakingError,
                botFillCountdownSeconds = state.botFillCountdownSeconds,
                onPlayWithBotsNow = viewModel::startBotMatchFromWaitingRoom,
                onCancel = viewModel::cancelMatchmaking,
                onRetry = {
                    if (state.activeBetStakeReserved > 0.0 || state.matchmakingRoom?.roomType == "bet") {
                        viewModel.openBetTablesLobby()
                    } else {
                        viewModel.startOnlineProMatchmaking()
                    }
                }
            )
        }

        if (state.showDepositModal) {
            DepositModal(
                adminSettings = state.adminSettings,
                initialCurrency = state.wallet.activeCurrency ?: "USDT",
                onDismiss = viewModel::closeDepositModal,
                onSubmit = viewModel::submitDepositRequest,
                onCopied = viewModel::showToast
            )
        }

        if (state.showWithdrawModal) {
            WithdrawModal(
                wallet = state.wallet,
                withdrawHistory = state.withdrawRequests,
                initialCurrency = state.wallet.activeCurrency ?: "USDT",
                onDismiss = viewModel::closeWithdrawModal,
                onSubmit = viewModel::submitWithdrawRequest
            )
        }

        if (state.showAdminPinModal && state.isAdminUser) {
            AdminPinModal(
                errorMessage = state.adminPinError,
                isSetupMode = !state.adminSettings.hasCustomPin,
                onDismiss = viewModel::closeAdminPinModal,
                onVerify = viewModel::verifyAdminPin
            )
        }

        if (state.showAdminPanelModal && state.isAdminUser) {
            AdminPanelModal(
                settings = state.adminSettings,
                requests = state.depositRequests,
                withdrawRequests = state.withdrawRequests,
                referralRecords = state.referralRecords,
                adminFeeCollectedBdt = state.adminFeeCollectedBdt,
                onDismiss = viewModel::closeAdminPanel,
                onApprove = viewModel::approveDeposit,
                onReject = viewModel::rejectDeposit,
                onApproveWithdraw = viewModel::approveWithdraw,
                onRejectWithdraw = viewModel::rejectWithdraw,
                onSaveSettings = viewModel::updateAdminWallets,
                onPublishNotice = viewModel::publishLobbyNotice
            )
        }

        if (state.showRulesModal) {
            RulesModal(onDismiss = viewModel::closeRulesModal)
        }

        if (state.showRoomChatModal && state.screen == AppScreen.GAME) {
            com.example.ui.components.RoomChatModal(
                gameMode = state.gameMode,
                messages = state.roomChatMessages,
                localUid = state.localChatUid,
                isSending = state.isSendingChat,
                errorMessage = state.chatError,
                onSendMessage = viewModel::sendRoomChatMessage,
                onDismiss = viewModel::closeRoomChatModal
            )
        }

        if (state.showScoreboardModal && state.screen == AppScreen.GAME && state.phase != GamePhase.MATCH_OVER) {
            ScoreboardModal(
                roundNumber = state.roundNumber,
                seats = state.seats,
                history = state.roundHistory,
                isRoundTransition = state.phase == GamePhase.ROUND_SUMMARY,
                autoAdvanceSeconds = state.roundSummaryCountdownSeconds,
                onContinueNextRound = viewModel::startNextRound,
                onDismiss = viewModel::closeScoreboardModal
            )
        }

        if (state.phase == GamePhase.MATCH_OVER && state.screen == AppScreen.GAME) {
            val winner = state.seats.firstOrNull { it.index == state.championSeatIndex }
                ?: state.seats.maxByOrNull { it.totalScore }
            if (winner != null) {
                ChampionModal(
                    winner = winner,
                    seats = state.seats,
                    gameMode = state.gameMode,
                    prizeWonUsdt = state.onlinePrizeWonUsdt,
                    onRematch = viewModel::rematch,
                    onLobby = viewModel::leaveGame
                )
            }
        }

        // ==================== FLOATING TOAST ====================
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 110.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xE6041D14),
                border = BorderStroke(1.2.dp, GoldGlow),
                shadowElevation = 8.dp
            ) {
                Text(
                    text = state.toastMessage ?: "",
                    color = GoldLight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
