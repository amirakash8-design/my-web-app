package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HazariUiState
import com.example.ui.components.GlassPanel
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.HudCircleIconButton
import com.example.ui.components.feltBackdropBrush
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldButton
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldDark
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
    onStartFree: () -> Unit,
    onStartOnlinePro: () -> Unit,
    onSelectBet: (Double) -> Unit,
    onStartOnline: () -> Unit,
    onOpenDeposit: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenAdminPin: () -> Unit,
    onOpenRules: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccountData: () -> Unit = {}
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(feltBackdropBrush())
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Profile & Wallet Bar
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
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(GoldLight, GoldDark)))
                                    .border(2.dp, GoldLight.copy(alpha = 0.8f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Person,
                                    contentDescription = "প্লেয়ার",
                                    tint = GoldTextDark,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = state.user?.name ?: "আপনি",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextWhite
                                )
                                Text(
                                    text = if (state.user?.isGuest == true) "গেস্ট মোড" else (state.user?.email ?: "জিমেইল ইউজার"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldBright
                                )
                            }
                        }

                        // Action Icons: Rules, Sound, Admin, Logout
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HudCircleIconButton(
                                icon = Icons.Filled.HelpOutline,
                                contentDescription = "খেলার নিয়ম",
                                onClick = onOpenRules,
                                tint = EmeraldSoftText,
                                testTag = "lobby_rules_button"
                            )
                            HudCircleIconButton(
                                icon = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "সাউন্ড",
                                onClick = onToggleSound,
                                tint = GoldLight,
                                testTag = "lobby_sound_button"
                            )
                            HudCircleIconButton(
                                icon = Icons.Filled.Shield,
                                contentDescription = "অ্যাডমিন প্যানেল",
                                onClick = onOpenAdminPin,
                                tint = GoldLight,
                                bgColor = GoldMain.copy(alpha = 0.16f),
                                borderColor = GoldMain.copy(alpha = 0.45f),
                                badgeCount = state.pendingDepositCount,
                                testTag = "lobby_admin_button"
                            )
                            HudCircleIconButton(
                                icon = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "লগআউট",
                                onClick = onLogout,
                                tint = UrgentRedLight,
                                bgColor = Color(0x33DC2626),
                                borderColor = Color(0x66EF4444),
                                testTag = "lobby_logout_button"
                            )
                        }
                    }

                    // Balances & Deposit Button
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletBadge(
                            label = "USDT:",
                            value = "%.2f".format(state.wallet.usdtBalance),
                            labelColor = EmeraldBright,
                            borderColor = EmeraldBorder
                        )
                        WalletBadge(
                            label = "৳:",
                            value = "%.0f".format(state.wallet.bdtBalance),
                            labelColor = GoldLight,
                            borderColor = GoldMain.copy(alpha = 0.45f)
                        )
                        GoldMetallicButton(
                            text = "ডিপোজিট",
                            icon = Icons.Filled.AccountBalanceWallet,
                            onClick = onOpenDeposit,
                            testTag = "lobby_deposit_button"
                        )
                    }
                }
            }

            // Section Title
            Text(
                text = "গেম মোড নির্বাচন করুন",
                style = MaterialTheme.typography.titleLarge,
                color = GoldLight,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            // 1. Free Mode Card (vs 3 Smart Bots)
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
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(EmeraldBright.copy(alpha = 0.18f))
                                .border(1.dp, EmeraldBright.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.SmartToy, contentDescription = null, tint = EmeraldSoftText, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ফ্রি মোড (বট)", style = MaterialTheme.typography.titleLarge, color = TextWhite)
                            Text(
                                "কোনো ডিপোজিট ছাড়াই ৩ জন স্মার্ট বটের সাথে ফ্রিতে খেলুন।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldSoftText.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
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
                            "ফ্রিতে খেলা শুরু করুন",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, color = TextWhite)
                        )
                    }
                }
            }

            // 2. Online Pro Mode Card
            val proCyan = Color(0xFF38BDF8)
            val proBlue = Color(0xFF0284C7)
            GlassPanel(
                borderColor = proCyan.copy(alpha = 0.6f),
                backgroundColor = Color(0x78000000),
                cornerRadius = 22,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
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
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(proCyan.copy(alpha = 0.18f))
                                .border(1.dp, proCyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = proCyan, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অনলাইন প্রো", style = MaterialTheme.typography.titleLarge, color = proCyan)
                            Text(
                                "অনলাইনে ৪ জন খেলোয়াড় খুঁজে সাথে সাথে রিয়েল-টাইম ১০০০ পয়েন্ট ম্যাচ।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldSoftText.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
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
                            "অনলাইনে ৪ জন খুঁজুন",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, color = TextWhite)
                        )
                    }
                }
            }

            // 3. Online Baji (Bet) Mode Card (USDT Demo)
            GlassPanel(
                borderColor = GoldMain.copy(alpha = 0.6f),
                backgroundColor = Color(0x78000000),
                cornerRadius = 22,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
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
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GoldMain.copy(alpha = 0.2f))
                                .border(1.dp, GoldLight.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = GoldLight, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অনলাইন বাজি মোড", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                            Text(
                                "বাজি নির্বাচন করুন এবং জিতে নিন ৪ গুণ পুরস্কার (ভার্চুয়াল/ডেমো USDT)!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldSoftText.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    // Bet Selector Pills: $0.50, $1, $2
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            0.50 to "$0.50",
                            1.0 to "$1",
                            2.0 to "$2"
                        ).forEach { (amt, label) ->
                            val selected = state.selectedBetUsdt == amt
                            val tagSuffix = if (amt == 0.50) "0_50" else amt.toInt().toString()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) GoldMain else Color(0x70000000),
                                border = BorderStroke(1.2.dp, if (selected) GoldGlow else GoldMain.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectBet(amt) }
                                    .testTag("bet_option_$tagSuffix")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$label USDT",
                                        color = if (selected) GoldTextDark else GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    GoldMetallicButton(
                        text = "বাজি টেবিলে যোগ দিন",
                        icon = Icons.Filled.Bolt,
                        onClick = onStartOnline,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_online_game_button"
                    )
                }
            }

            // Play Store Virtual/Demo Disclosure & Account Data Deletion Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "নোট: এই গেমে কোনো আসল টাকা বা ক্রিপ্টো লেনদেন হয় না; সব ব্যালেন্স শুধুমাত্র ভার্চুয়াল/ডেমো।",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSoftText.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("delete_account_data_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "ডেটা ও অ্যাকাউন্ট মুছুন",
                        tint = UrgentRedLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = "ডেটা ও অ্যাকাউন্ট মুছুন",
                        color = UrgentRedLight,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                containerColor = Color(0xFF0A241B),
                titleContentColor = TextWhite,
                textContentColor = EmeraldSoftText,
                title = {
                    Text(
                        text = "ডেটা ও অ্যাকাউন্ট মুছে ফেলবেন?",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                },
                text = {
                    Text(
                        text = "এটি আপনার সব লোকাল প্রোফাইল, ডেমো ওয়ালেট ব্যালেন্স, ডিপোজিট ইতিহাস এবং সংরক্ষিত লগইন তথ্য মুছে ফেলবে।",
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
                        Text("মুছে ফেলুন", color = TextWhite, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteConfirm = false },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("বাতিল", color = EmeraldSoftText)
                    }
                }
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
