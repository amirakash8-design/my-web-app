package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ProRoom
import com.example.game.HazariEngine
import com.example.ui.theme.CardBlack
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.ModalEmerald
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRedLight

private val ProCyan = Color(0xFF38BDF8)

@Composable
fun MatchmakingModal(
    room: ProRoom?,
    isLoading: Boolean,
    errorMessage: String?,
    botFillCountdownSeconds: Int = 0,
    onPlayWithBotsNow: () -> Unit = {},
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "radar_pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse_scale"
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse_alpha"
    )

    val playerCount = room?.playerUids?.size ?: 0
    val playerUids = room?.playerUids ?: emptyList()

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = ProCyan.copy(alpha = 0.7f),
            cornerRadius = 26,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pulsing Radar Badge
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (errorMessage == null) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .scale(pulseScale)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .border(2.dp, ProCyan, CircleShape)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(ProCyan.copy(alpha = 0.2f))
                            .border(2.dp, ProCyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading && room == null) {
                            CircularProgressIndicator(
                                color = ProCyan,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                Icons.Filled.Groups,
                                contentDescription = null,
                                tint = ProCyan,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Text(
                    text = if (errorMessage != null) "Connection Error" else if (room?.roomType == "bet") "Bet Table Lobby" else "Finding Players...",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (errorMessage != null) UrgentRedLight else if (room?.roomType == "bet") GoldLight else ProCyan,
                    textAlign = TextAlign.Center
                )

                if (room?.roomType == "bet" && room.betUsdt > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = GoldMain.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, GoldLight.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "Stake: $${"%.2f".format(room.betUsdt)} • Win: $${"%.2f".format(com.example.data.WalletLimits.netBetPrizeUsdt(room.betUsdt))} (৳10 fee)",
                            color = GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = errorMessage
                        ?: "Found $playerCount/4 players online. The match starts as soon as 4 players join!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )

                // 4 Live Player Slots
                if (errorMessage == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (slot in 0..3) {
                            val uid = playerUids.getOrNull(slot)
                            val name = if (uid != null) room?.playerNames?.get(uid) ?: "Player" else null
                            val initial = if (uid != null) room?.playerInitials?.get(uid) ?: name?.take(1) ?: "P" else null
                            val joined = uid != null

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = if (joined) Color(0xAA0C3A2C) else Color(0x66000000),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (joined) EmeraldBright else ProCyan.copy(alpha = 0.3f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (joined) ProCyan.copy(alpha = 0.25f) else Color(0xFF1F2937))
                                            .border(1.dp, if (joined) EmeraldBright else Color.Gray, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (joined && initial != null) {
                                            Text(initial, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        } else {
                                            Icon(
                                                Icons.Filled.PersonSearch,
                                                contentDescription = null,
                                                tint = Color.Gray,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = name ?: "Searching...",
                                        color = if (joined) TextWhite else EmeraldSoftText.copy(alpha = 0.5f),
                                        fontSize = 10.sp,
                                        fontWeight = if (joined) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                if (errorMessage == null && room != null && room.status == "waiting" && playerCount < 4) {
                    if (botFillCountdownSeconds > 0) {
                        val urgent = botFillCountdownSeconds <= 5
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (urgent) GoldMain.copy(alpha = 0.22f) else Color(0x550C3A2C),
                            border = BorderStroke(
                                1.dp,
                                if (urgent) GoldLight.copy(alpha = 0.75f) else EmeraldBright.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.SmartToy,
                                    contentDescription = null,
                                    tint = if (urgent) GoldLight else EmeraldBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Auto-starting with bots in ${botFillCountdownSeconds}s",
                                    color = if (urgent) GoldLight else EmeraldSoftText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("bot_fill_countdown_text")
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (room.roomType == "bet") GoldMain.copy(alpha = 0.28f) else EmeraldBright.copy(alpha = 0.22f),
                        border = BorderStroke(1.2.dp, if (room.roomType == "bet") GoldLight.copy(alpha = 0.8f) else EmeraldBright),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onPlayWithBotsNow)
                            .testTag("play_with_bots_now_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.SmartToy,
                                contentDescription = null,
                                tint = if (room.roomType == "bet") GoldLight else EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = "Play with Bots Now",
                                color = if (room.roomType == "bet") GoldLight else TextWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                if (errorMessage != null) {
                    GoldMetallicButton(
                        text = "Try Again",
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x55EF4444),
                    border = BorderStroke(1.dp, UrgentRedLight.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCancel)
                        .testTag("cancel_matchmaking_button")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = TextWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Cancel Search", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleSignInRequiredModal(
    isLoading: Boolean,
    errorMessage: String?,
    onSignInClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldMain.copy(alpha = 0.65f),
            cornerRadius = 26,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.Groups, contentDescription = null, tint = ProCyan, modifier = Modifier.size(44.dp))
                Text(
                    "Link Google for Online Rooms",
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldLight,
                    textAlign = TextAlign.Center
                )
                Text(
                    "Your phone login is active for local play and your profile. To join real-time 4-player online or betting rooms on our secure cloud server, link your Google account once — your name and phone number stay saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
                if (errorMessage != null) {
                    Text(errorMessage, color = UrgentRedLight, fontSize = 12.sp, textAlign = TextAlign.Center)
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isLoading, onClick = onSignInClick)
                        .testTag("online_google_signin_button")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = CardBlack,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Icon(
                                Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = Color(0xFFEA4335),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                "Sign in with Google",
                                color = CardBlack,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x66000000),
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Maybe Later", color = EmeraldSoftText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
