package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HazariUiState
import com.example.data.LobbyTab
import com.example.data.WalletLimits
import com.example.ui.components.GlassPanel
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.HudCircleIconButton
import com.example.ui.components.feltBackdropBrush
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldButton
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRedLight

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LobbyScreen(
    state: HazariUiState,
    onSelectTab: (LobbyTab) -> Unit,
    onStartFree: () -> Unit,
    onStartOnlinePro: () -> Unit,
    onSelectBet: (Double) -> Unit,
    onStartOnline: () -> Unit,
    onOpenDeposit: () -> Unit,
    onOpenWithdraw: () -> Unit = {},
    onClaimDailyBonus: () -> Unit = {},
    onApplyReferralCode: (String) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    onToggleSound: () -> Unit,
    onOpenAdminPin: () -> Unit,
    onOpenRules: () -> Unit,
    onUpdateName: (String) -> Unit = {},
    onUpdateCountry: (String, String) -> Unit = { _, _ -> },
    onPickPhoto: (Uri) -> Unit = {},
    onRemovePhoto: () -> Unit = {},
    onLogout: () -> Unit,
    onDeleteAccountData: () -> Unit = {}
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(feltBackdropBrush())
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Scrollable main content matching original lobby aesthetic
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 880.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Profile & Wallet Bar (kept consistent with original screen)
                GlassPanel(
                    borderColor = GoldMain.copy(alpha = 0.4f),
                    backgroundColor = Color(0x78000000),
                    cornerRadius = 20,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectTab(LobbyTab.ACCOUNT) }
                            ) {
                                ProfileAvatar(
                                    photoPath = state.user?.photoPath,
                                    displayName = state.user?.name ?: "You",
                                    size = 46.dp
                                )
                                Column {
                                    Text(
                                        text = state.user?.name ?: "You",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${state.user?.countryFlag ?: "\uD83C\uDDE7\uD83C\uDDE9"} ${state.user?.country ?: "Bangladesh"} • ${
                                            if (state.user?.isGuest == true) "Guest" else "Verified"
                                        }",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldBright,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                HudCircleIconButton(
                                    icon = Icons.Filled.HelpOutline,
                                    contentDescription = "Game Rules",
                                    onClick = onOpenRules,
                                    tint = EmeraldSoftText,
                                    testTag = "lobby_rules_button"
                                )
                                HudCircleIconButton(
                                    icon = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = "Sound",
                                    onClick = onToggleSound,
                                    tint = GoldLight,
                                    testTag = "lobby_sound_button"
                                )
                                if (state.isAdminUser) {
                                    HudCircleIconButton(
                                        icon = Icons.Filled.Shield,
                                        contentDescription = "Admin Panel",
                                        onClick = onOpenAdminPin,
                                        tint = GoldLight,
                                        bgColor = GoldMain.copy(alpha = 0.16f),
                                        borderColor = GoldMain.copy(alpha = 0.45f),
                                        badgeCount = state.pendingAdminCount,
                                        testTag = "lobby_admin_button"
                                    )
                                }
                                HudCircleIconButton(
                                    icon = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Log out",
                                    onClick = onLogout,
                                    tint = UrgentRedLight,
                                    bgColor = Color(0x33DC2626),
                                    borderColor = Color(0x66EF4444),
                                    testTag = "lobby_logout_button"
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val activeCurrency = state.wallet.activeCurrency
                            val usdtBal = state.wallet.usdtBalance
                            val bdtBal = kotlin.math.round(state.wallet.bdtEquivalent).toInt()
                            if (activeCurrency == null || activeCurrency == "USDT") {
                                WalletBadge(
                                    label = "USDT:",
                                    value = "%.2f".format(usdtBal),
                                    labelColor = EmeraldBright,
                                    borderColor = EmeraldBorder
                                )
                            }
                            if (activeCurrency == null || activeCurrency == "BDT") {
                                WalletBadge(
                                    label = "৳:",
                                    value = if (activeCurrency == "BDT") {
                                        "$bdtBal (≈ $${"%.2f".format(usdtBal)} USDT)"
                                    } else {
                                        "$bdtBal"
                                    },
                                    labelColor = GoldLight,
                                    borderColor = GoldMain.copy(alpha = 0.45f)
                                )
                            }
                            GoldMetallicButton(
                                text = "Deposit",
                                icon = Icons.Filled.AccountBalanceWallet,
                                onClick = onOpenDeposit,
                                testTag = "lobby_deposit_button"
                            )
                            Button(
                                onClick = onOpenWithdraw,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("lobby_withdraw_button")
                            ) {
                                Text(
                                    text = "Withdraw",
                                    color = TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Admin Notice Banner (visible whenever admin publishes a notice)
                val lobbyNotice = state.adminSettings.lobbyNotice.trim()
                if (lobbyNotice.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xCC063325),
                        border = BorderStroke(1.2.dp, GoldMain.copy(alpha = 0.7f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lobby_notice_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GoldMain.copy(alpha = 0.2f))
                                    .border(1.dp, GoldLight.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = "Notice",
                                    tint = GoldLight,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "NOTICE",
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = lobbyNotice,
                                    color = TextWhite,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 19.sp
                                    )
                                )
                            }
                        }
                    }
                }

                // Daily Login Bonus Card (+৳1 daily for registered accounts only)
                val dailyBonus = state.dailyBonus
                val isGmailUser = state.user != null && !state.user.isGuest && (!state.user.phone.isNullOrBlank() || !state.user.email.isNullOrBlank())
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC06281E),
                    border = BorderStroke(
                        1.2.dp,
                        when {
                            isGmailUser && dailyBonus.claimedToday -> EmeraldBorder
                            isGmailUser -> GoldMain.copy(alpha = 0.78f)
                            else -> EmeraldBorder.copy(alpha = 0.65f)
                        }
                    ),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lobby_daily_bonus_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isGmailUser && dailyBonus.claimedToday) EmeraldBright.copy(alpha = 0.16f)
                                    else GoldMain.copy(alpha = 0.2f)
                                )
                                .border(
                                    1.dp,
                                    if (isGmailUser && dailyBonus.claimedToday) EmeraldBright.copy(alpha = 0.5f)
                                    else GoldLight.copy(alpha = 0.6f),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = "Daily Login Bonus",
                                tint = if (isGmailUser && dailyBonus.claimedToday) EmeraldBright else GoldLight,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Daily Bonus • ৳1",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                if (isGmailUser && dailyBonus.streakDays > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = GoldMain.copy(alpha = 0.2f),
                                        border = BorderStroke(0.8.dp, GoldMain.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = "${dailyBonus.streakDays}d",
                                            color = GoldLight,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = when {
                                    !isGmailUser -> "Login with phone to earn ৳1 daily"
                                    dailyBonus.claimedToday -> "+৳1 added to balance today • Total: ৳${dailyBonus.bonusBalance}"
                                    else -> "Ready! Earn +৳1 in your balance"
                                },
                                color = EmeraldSoftText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        when {
                            !isGmailUser -> {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = GoldMain.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("daily_bonus_guest_badge")
                                ) {
                                    Text(
                                        text = "Login Only",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            dailyBonus.claimedToday -> {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = EmeraldBright.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.55f)),
                                    modifier = Modifier.testTag("daily_bonus_claimed_badge")
                                ) {
                                    Text(
                                        text = "+৳1 ✓",
                                        color = EmeraldBright,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = onClaimDailyBonus,
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldMain),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("daily_bonus_claim_button")
                                ) {
                                    Text(
                                        text = "Claim +৳1",
                                        color = GoldTextDark,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Tab Content
                AnimatedContent(
                    targetState = state.lobbyTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "lobby_tab_transition"
                ) { tab ->
                    when (tab) {
                        LobbyTab.CLASSIC_FREE -> ClassicFreeTabContent(
                            onStartFree = onStartFree,
                            onStartOnlinePro = onStartOnlinePro
                        )

                        LobbyTab.BETTING -> BettingTabContent(
                            selectedBetUsdt = state.selectedBetUsdt,
                            onSelectBet = onSelectBet,
                            onStartOnline = onStartOnline,
                            onOpenDeposit = onOpenDeposit
                        )

                        LobbyTab.ACCOUNT -> AccountTabContent(
                            state = state,
                            onUpdateName = onUpdateName,
                            onUpdateCountry = onUpdateCountry,
                            onPickPhoto = onPickPhoto,
                            onRemovePhoto = onRemovePhoto,
                            onOpenDeposit = onOpenDeposit,
                            onOpenWithdraw = onOpenWithdraw,
                            onApplyReferralCode = onApplyReferralCode,
                            onShowToast = onShowToast,
                            onLogout = onLogout,
                            onRequestDeleteAccount = { showDeleteConfirm = true }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
            }

            // Bottom 3-Button Navigation Bar: Classic Free | Betting | Account
            LobbyBottomNavigationBar(
                selectedTab = state.lobbyTab,
                onSelectTab = onSelectTab
            )
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                containerColor = Color(0xFF0A241B),
                titleContentColor = TextWhite,
                textContentColor = EmeraldSoftText,
                title = {
                    Text(
                        text = "Delete data and account?",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                },
                text = {
                    Text(
                        text = "This will erase your local profile, demo wallet balance, deposit history, and saved login info.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteConfirm = false
                            onDeleteAccountData()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("confirm_delete_account_button")
                    ) {
                        Text("Delete", color = TextWhite, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteConfirm = false },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cancel", color = EmeraldSoftText)
                    }
                }
            )
        }
    }
}

@Composable
private fun HazariHeroBanner(
    modeLabel: String,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF04251B),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .testTag("hazari_hero_banner")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_hazari_hero_1798034580620),
                contentDescription = "হাজারী গেম playing cards banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xE6021B13),
                            0.48f to Color(0xB8032419),
                            1.0f to Color(0x18032419)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = modeLabel,
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "হাজারী গেম",
                    color = GoldLight,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 30.sp
                )
                Text(
                    text = "1000-Point Card Game",
                    color = EmeraldSoftText.copy(alpha = 0.92f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ClassicFreeTabContent(
    onStartFree: () -> Unit,
    onStartOnlinePro: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        HazariHeroBanner(
            modeLabel = "CLASSIC FREE",
            accentColor = EmeraldBright
        )

        // 1. Free Mode vs Bots
        GlassPanel(
            borderColor = EmeraldBright.copy(alpha = 0.55f),
            backgroundColor = Color(0x78000000),
            cornerRadius = 22,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onStartFree)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(EmeraldBright.copy(alpha = 0.18f))
                            .border(1.dp, EmeraldBright.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.SmartToy, contentDescription = null, tint = EmeraldSoftText, modifier = Modifier.size(28.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Free Mode (Bots)", style = MaterialTheme.typography.titleLarge, color = TextWhite)
                        Text(
                            "Play offline against 3 smart bots with no deposit required.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSoftText.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onStartFree,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_free_game_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = TextWhite, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "Play Free vs Bots",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, color = TextWhite)
                    )
                }
            }
        }

        // 2. Free Online 4-Player (Online Pro)
        val proCyan = Color(0xFF38BDF8)
        val proBlue = Color(0xFF0284C7)
        GlassPanel(
            borderColor = proCyan.copy(alpha = 0.6f),
            backgroundColor = Color(0x78000000),
            cornerRadius = 22,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onStartOnlinePro)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(proCyan.copy(alpha = 0.18f))
                            .border(1.dp, proCyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = proCyan, modifier = Modifier.size(28.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Free Online (4 Players)", style = MaterialTheme.typography.titleLarge, color = proCyan)
                        Text(
                            "Browse live open free tables (e.g. 3/4), search players, or auto-match for free.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSoftText.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onStartOnlinePro,
                    colors = ButtonDefaults.buttonColors(containerColor = proBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_online_pro_button")
                ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = TextWhite, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "Browse Free Tables",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, color = TextWhite)
                    )
                }
            }
        }

        Text(
            text = "Note: No real money or crypto transactions happen in this game; all balances are virtual/demo only.",
            style = MaterialTheme.typography.bodySmall,
            color = EmeraldSoftText.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun BettingTabContent(
    selectedBetUsdt: Double,
    onSelectBet: (Double) -> Unit,
    onStartOnline: () -> Unit,
    onOpenDeposit: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        HazariHeroBanner(
            modeLabel = "BETTING MODE",
            accentColor = GoldLight
        )

        GlassPanel(
            borderColor = GoldMain.copy(alpha = 0.65f),
            backgroundColor = Color(0x80000000),
            cornerRadius = 22,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(GoldMain.copy(alpha = 0.2f))
                            .border(1.dp, GoldLight.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = GoldLight, modifier = Modifier.size(28.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Online Betting Mode", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                        Text(
                            "Browse live open tables (e.g. 3/4), search players, or auto-match. A ৳10 admin fee applies per game.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSoftText.copy(alpha = 0.85f)
                        )
                    }
                }

                // Bet Selector Pills: $0.25, $0.50, $1, $2 (2x2 grid)
                val betRows = listOf(
                    listOf(0.25 to "$0.25", 0.50 to "$0.50"),
                    listOf(1.0 to "$1", 2.0 to "$2")
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    betRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { (amt, label) ->
                                val selected = kotlin.math.abs(selectedBetUsdt - amt) < 0.001
                                val tagSuffix = when (amt) {
                                    0.25 -> "0_25"
                                    0.50 -> "0_50"
                                    else -> amt.toInt().toString()
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) GoldMain else Color(0x70000000),
                                    border = BorderStroke(1.2.dp, if (selected) GoldGlow else GoldMain.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectBet(amt) }
                                        .testTag("bet_option_$tagSuffix")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$label USDT",
                                                color = if (selected) GoldTextDark else GoldLight,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "≈ ৳${kotlin.math.round(amt * WalletLimits.BDT_PER_USDT).toInt()}",
                                                color = if (selected) GoldTextDark.copy(alpha = 0.8f) else EmeraldSoftText.copy(alpha = 0.8f),
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x66041D14),
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val grossUsdt = selectedBetUsdt * 4.0
                        val netUsdt = WalletLimits.netBetPrizeUsdt(selectedBetUsdt)
                        Column {
                            Text("Winner Payout", color = EmeraldSoftText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "Pot: $${"%.2f".format(grossUsdt)} − ৳10 ($${"%.2f".format(WalletLimits.adminFeeUsdt)}) fee",
                                color = EmeraldBright.copy(alpha = 0.85f),
                                fontSize = 10.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "$${"%.2f".format(netUsdt)} USDT",
                                color = GoldLight,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "≈ ৳${kotlin.math.round(WalletLimits.usdtToBdt(netUsdt)).toInt()}",
                                color = EmeraldSoftText.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                GoldMetallicButton(
                    text = "Join Bet Table",
                    icon = Icons.Filled.Bolt,
                    onClick = onStartOnline,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_online_game_button"
                )

                TextButton(
                    onClick = onOpenDeposit,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Need more demo USDT? Deposit", color = EmeraldBright, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text(
            text = "Note: No real money or crypto transactions happen in this game; all balances are virtual/demo only.",
            style = MaterialTheme.typography.bodySmall,
            color = EmeraldSoftText.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun LobbyBottomNavigationBar(
    selectedTab: LobbyTab,
    onSelectTab: (LobbyTab) -> Unit
) {
    Surface(
        color = Color(0xEB041D14),
        border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.42f)),
        shadowElevation = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LobbyNavTabButton(
                label = "Classic Free",
                icon = if (selectedTab == LobbyTab.CLASSIC_FREE) Icons.Filled.Style else Icons.Outlined.Style,
                selected = selectedTab == LobbyTab.CLASSIC_FREE,
                onClick = { onSelectTab(LobbyTab.CLASSIC_FREE) },
                testTag = "lobby_tab_free",
                modifier = Modifier.weight(1f)
            )
            LobbyNavTabButton(
                label = "Betting",
                icon = if (selectedTab == LobbyTab.BETTING) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents,
                selected = selectedTab == LobbyTab.BETTING,
                onClick = { onSelectTab(LobbyTab.BETTING) },
                testTag = "lobby_tab_betting",
                modifier = Modifier.weight(1f)
            )
            LobbyNavTabButton(
                label = "Account",
                icon = if (selectedTab == LobbyTab.ACCOUNT) Icons.Filled.Person else Icons.Outlined.Person,
                selected = selectedTab == LobbyTab.ACCOUNT,
                onClick = { onSelectTab(LobbyTab.ACCOUNT) },
                testTag = "lobby_tab_account",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LobbyNavTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) GoldMain.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.2.dp, GoldGlow.copy(alpha = 0.85f)) else null,
        modifier = modifier
            .height(58.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) GoldLight else EmeraldSoftText.copy(alpha = 0.72f),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = if (selected) GoldLight else EmeraldSoftText.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WalletBadge(
    label: String,
    value: String,
    labelColor: Color,
    borderColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0x99000000),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(label, color = labelColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(value, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}
