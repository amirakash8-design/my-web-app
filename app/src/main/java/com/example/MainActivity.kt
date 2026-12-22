package com.example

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
import com.example.ui.components.ChampionModal
import com.example.ui.components.DepositModal
import com.example.ui.components.GmailLoginModal
import com.example.ui.components.GoogleSignInRequiredModal
import com.example.ui.components.MatchmakingModal
import com.example.ui.components.RulesModal
import com.example.ui.components.ScoreboardModal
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
    val scope = rememberCoroutineScope()

    var isGoogleSignInLoading by remember { mutableStateOf(false) }
    var googleSignInError by remember { mutableStateOf<String?>(null) }

    val launchGoogleSignIn = {
        val cm = runCatching { CredentialManager.create(context) }.getOrNull()
        if (cm == null) {
            val msg = "এই ডিভাইসে Google Sign-In উপলব্ধ নেই। অনুগ্রহ করে গেস্ট মোডে খেলুন।"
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
                onOpenGmail = launchGoogleSignIn,
                onLoginGuest = {
                    googleSignInError = null
                    isGoogleSignInLoading = false
                    viewModel.loginAsGuest()
                },
                onOpenAdminPin = { viewModel.openAdminPinModal() },
                pendingDeposits = state.pendingDepositCount,
                isGoogleSignInLoading = isGoogleSignInLoading,
                googleSignInError = googleSignInError
            )

            AppScreen.LOBBY -> LobbyScreen(
                state = state,
                onStartFree = { viewModel.startFreeGame() },
                onStartOnlinePro = { viewModel.startOnlineProMatchmaking() },
                onSelectBet = { viewModel.selectBet(it) },
                onStartOnline = { viewModel.startOnlineGame() },
                onOpenDeposit = { viewModel.openDepositModal() },
                onToggleSound = { viewModel.toggleSound() },
                onOpenAdminPin = { viewModel.openAdminPinModal() },
                onOpenRules = { viewModel.openRulesModal() },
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
                onDismissScoreNote = { viewModel.hideScoreNote() }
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

        if (state.showMatchmakingModal) {
            MatchmakingModal(
                room = state.matchmakingRoom,
                isLoading = state.isMatchmakingLoading,
                errorMessage = state.matchmakingError,
                onCancel = viewModel::cancelMatchmaking,
                onRetry = viewModel::startOnlineProMatchmaking
            )
        }

        if (state.showDepositModal) {
            DepositModal(
                adminSettings = state.adminSettings,
                onDismiss = viewModel::closeDepositModal,
                onSubmit = viewModel::submitDepositRequest,
                onCopied = viewModel::showToast
            )
        }

        if (state.showAdminPinModal) {
            AdminPinModal(
                errorMessage = state.adminPinError,
                onDismiss = viewModel::closeAdminPinModal,
                onVerify = viewModel::verifyAdminPin
            )
        }

        if (state.showAdminPanelModal) {
            AdminPanelModal(
                settings = state.adminSettings,
                requests = state.depositRequests,
                onDismiss = viewModel::closeAdminPanel,
                onApprove = viewModel::approveDeposit,
                onReject = viewModel::rejectDeposit,
                onSaveSettings = viewModel::updateAdminWallets
            )
        }

        if (state.showRulesModal) {
            RulesModal(onDismiss = viewModel::closeRulesModal)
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
