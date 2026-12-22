package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
import com.example.ui.components.GlassPanel
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.HudCircleIconButton
import com.example.ui.components.PlayingCardView
import com.example.ui.components.feltBackdropBrush
import com.example.ui.theme.CardBlack
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.TextWhite

@Composable
fun LoginScreen(
    onOpenGmail: () -> Unit,
    onLoginGuest: () -> Unit,
    onOpenAdminPin: () -> Unit,
    pendingDeposits: Int,
    isGoogleSignInLoading: Boolean = false,
    googleSignInError: String? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(feltBackdropBrush())
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Subtle Admin Shield button at top-right
        HudCircleIconButton(
            icon = Icons.Filled.Shield,
            contentDescription = "অ্যাডমিন প্যানেল",
            onClick = onOpenAdminPin,
            tint = GoldLight,
            bgColor = Color(0x80000000),
            borderColor = GoldMain.copy(alpha = 0.45f),
            badgeCount = pendingDeposits,
            testTag = "login_admin_button",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 56.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassPanel(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                backgroundColor = Color(0x78000000),
                borderColor = GoldMain.copy(alpha = 0.4f),
                cornerRadius = 28,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
            ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Fanned Card Logo (A♥, A♠, K♦)
                Box(
                    modifier = Modifier
                        .height(106.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    PlayingCardView(
                        card = PlayingCard("logo_ah", Suit.HEARTS, Rank.ACE),
                        isCompact = false,
                        rankFontSize = 15.sp,
                        suitFontSize = 16.sp,
                        centerSuitSize = 26.sp,
                        cornerRadius = 8.dp,
                        modifier = Modifier
                            .size(width = 62.dp, height = 88.dp)
                            .offset(x = (-28).dp, y = 4.dp)
                            .rotate(-14f)
                    )
                    PlayingCardView(
                        card = PlayingCard("logo_kd", Suit.DIAMONDS, Rank.KING),
                        isCompact = false,
                        rankFontSize = 15.sp,
                        suitFontSize = 16.sp,
                        centerSuitSize = 26.sp,
                        cornerRadius = 8.dp,
                        modifier = Modifier
                            .size(width = 62.dp, height = 88.dp)
                            .offset(x = 28.dp, y = 4.dp)
                            .rotate(14f)
                    )
                    PlayingCardView(
                        card = PlayingCard("logo_as", Suit.SPADES, Rank.ACE),
                        isCompact = false,
                        isSelected = true,
                        rankFontSize = 16.sp,
                        suitFontSize = 18.sp,
                        centerSuitSize = 28.sp,
                        cornerRadius = 8.dp,
                        modifier = Modifier
                            .size(width = 66.dp, height = 94.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "হাজারী (Hazari)",
                    style = MaterialTheme.typography.displaySmall,
                    color = GoldLight,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "প্লে স্টোর ক্লাসিক ১০০০ পয়েন্ট কার্ড গেম",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldSoftText.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(26.dp))

                // Gmail Login Button (White high-contrast)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isGoogleSignInLoading) Color(0xFFE2E8F0) else Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isGoogleSignInLoading, onClick = onOpenGmail)
                        .testTag("gmail_login_button")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        if (isGoogleSignInLoading) {
                            CircularProgressIndicator(
                                color = Color(0xFFEA4335),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = "সাইন ইন হচ্ছে...",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 15.sp,
                                    color = CardBlack,
                                    fontWeight = FontWeight.Bold
                                )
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
                                text = "জিমেইল দিয়ে লগইন",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 15.sp,
                                    color = CardBlack,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                if (!googleSignInError.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = googleSignInError,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_error_text")
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Guest Mode Gold Metallic Button
                GoldMetallicButton(
                    text = "গেস্ট মোডে খেলুন",
                    icon = Icons.Filled.PersonOutline,
                    onClick = onLoginGuest,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "guest_login_button"
                )

                Spacer(Modifier.height(22.dp))
                HorizontalDivider(color = EmeraldBorder.copy(alpha = 0.4f))
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(15.dp))
                        Text("সুরক্ষিত গেমপ্লে", color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(15.dp))
                        Text("USDT & টাকা (৳) ডেমো", color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                }
            }
        }
        }
    }
}
