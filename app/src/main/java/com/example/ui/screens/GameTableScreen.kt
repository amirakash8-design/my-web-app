package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.GameMode
import com.example.data.GamePhase
import com.example.data.HazariUiState
import com.example.data.RoundScoreRecord
import com.example.data.formatUsdt
import com.example.game.HazariEngine
import com.example.game.PlayerSeat
import com.example.game.PlayingCard
import com.example.game.ShowdownResult
import com.example.ui.components.CardBackView
import com.example.ui.components.HudCircleIconButton
import com.example.ui.components.PlayingCardView
import com.example.ui.components.ReadyPillButton
import com.example.ui.components.feltBackdropBrush
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.FeltCenter
import com.example.ui.theme.FeltEdge
import com.example.ui.theme.FeltInnerLine
import com.example.ui.theme.FeltMid
import com.example.ui.theme.FeltRim
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRed
import com.example.ui.theme.UrgentRedLight
import kotlin.math.roundToInt

@Composable
fun GameTableScreen(
    state: HazariUiState,
    onBackToLobby: () -> Unit,
    onCardTapped: (Int) -> Unit,
    onSwapCards: (Int, Int) -> Unit,
    onAutoSort: () -> Unit,
    onReady: () -> Unit,
    onOpenScoreboard: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenRules: () -> Unit,
    onToggleScoreNote: () -> Unit = {},
    onDismissScoreNote: () -> Unit = {}
) {
    BackHandler { onBackToLobby() }

    val human = state.humanSeat
    val seatLeft = state.seats.firstOrNull { it.index == 1 }
    val seatTop = state.seats.firstOrNull { it.index == 2 }
    val seatRight = state.seats.firstOrNull { it.index == 3 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(feltBackdropBrush())
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ==================== TOP HUD BAR ====================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    HudCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "লবিতে ফিরুন",
                        onClick = onBackToLobby,
                        testTag = "game_back_button"
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0x99000000),
                        border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "রাউন্ড ${HazariEngine.toBengaliDigits(state.roundNumber)}",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                lineHeight = 13.sp
                            )
                            Text(
                                text = when (state.gameMode) {
                                    GameMode.FREE -> "ফ্রি • টার্গেট ১০০০"
                                    GameMode.ONLINE_PRO -> "অনলাইন প্রো • ১০০০"
                                    GameMode.ONLINE_BET -> "বাজি পট: $${formatUsdt(state.tableBetUsdt * 4.0)}"
                                },
                                color = EmeraldSoftText,
                                fontSize = 9.sp,
                                lineHeight = 11.sp
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    HudCircleIconButton(
                        icon = Icons.Filled.Leaderboard,
                        contentDescription = "স্কোরবোর্ড",
                        onClick = onOpenScoreboard,
                        tint = GoldLight,
                        testTag = "game_scoreboard_button"
                    )
                    HudCircleIconButton(
                        icon = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "সাউন্ড",
                        onClick = onToggleSound,
                        tint = TextWhite,
                        testTag = "game_sound_button"
                    )
                    HudCircleIconButton(
                        icon = Icons.Filled.HelpOutline,
                        contentDescription = "নিয়মাবলি",
                        onClick = onOpenRules,
                        tint = EmeraldSoftText,
                        testTag = "game_rules_button"
                    )
                }
            }

            // ==================== OVAL EMERALD TABLE ====================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                OvalEmeraldTableCanvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 14.dp)
                )

                // Top Opponent (Seat 2)
                seatTop?.let { seat ->
                    OpponentSeatBadge(
                        seat = seat,
                        isWinner = state.activeShowdown?.winnerSeatIndex == seat.index,
                        showCardsBack = state.phase == GamePhase.ARRANGING,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 0.dp)
                    )
                }

                // Left Opponent (Seat 1)
                seatLeft?.let { seat ->
                    OpponentSeatBadge(
                        seat = seat,
                        isWinner = state.activeShowdown?.winnerSeatIndex == seat.index,
                        showCardsBack = state.phase == GamePhase.ARRANGING,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 0.dp)
                    )
                }

                // Right Opponent (Seat 3)
                seatRight?.let { seat ->
                    OpponentSeatBadge(
                        seat = seat,
                        isWinner = state.activeShowdown?.winnerSeatIndex == seat.index,
                        showCardsBack = state.phase == GamePhase.ARRANGING,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 0.dp)
                    )
                }

                // CENTER ARENA: Arranging Timer OR 4-Seat Showdown Cards
                if (state.phase == GamePhase.ARRANGING) {
                    ArrangingCenterTimer(
                        secondsLeft = state.timeRemainingSeconds,
                        readyCount = state.seats.count { it.isReady },
                        waitingForOthers = state.waitingForOnlineReady,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (state.activeShowdown != null) {
                    ShowdownTableArena(
                        showdown = state.activeShowdown,
                        seats = state.seats,
                        flyingToWinner = state.flyingToWinner,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // CORNER MINI SQUARE NOTE BUTTON (Top-Right of table)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 0.dp)
                        .zIndex(8f)
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleScoreNote)
                        .testTag("score_note_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (state.showScoreNote) GoldMain else Color(0xD90A2E22),
                        border = BorderStroke(
                            width = 1.2.dp,
                            color = if (state.showScoreNote) GoldLight else GoldMain.copy(alpha = 0.85f)
                        ),
                        shadowElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier.size(36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = "সকলের ফলাফল নোট",
                                tint = if (state.showScoreNote) GoldTextDark else GoldLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "নোট",
                                color = if (state.showScoreNote) GoldTextDark else GoldLight,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                // AUTO-HIDING NOTE POPUP (2 seconds)
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.showScoreNote,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.90f, animationSpec = tween(160)),
                    exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 52.dp, end = 4.dp)
                        .zIndex(12f)
                ) {
                    ScoreNotePopupCard(
                        roundNumber = state.roundNumber,
                        seats = state.seats,
                        history = state.roundHistory,
                        onDismiss = onDismissScoreNote
                    )
                }
            }

            // ==================== BOTTOM HUMAN HAND AREA ====================
            if (human != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xCC060C11), Color(0xF0060C11))
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Action Strip: Player info | Auto-Sort | READY pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Human Name & Score
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(GoldLight, GoldMain)))
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    human.avatarInitial,
                                    color = GoldTextDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Column {
                                Text(
                                    text = human.name,
                                    color = TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 15.sp
                                )
                                Text(
                                    text = "${HazariEngine.toBengaliDigits(human.totalScore)} / ১০০০",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp
                                )
                            }
                        }

                        // Auto-Sort + READY Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0x99000000),
                                border = BorderStroke(1.2.dp, GoldMain.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(
                                        enabled = state.phase == GamePhase.ARRANGING && !human.isReady,
                                        onClick = onAutoSort
                                    )
                                    .testTag("auto_sort_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.AutoFixHigh,
                                        contentDescription = "Sort",
                                        tint = GoldLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "Sort",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            ReadyPillButton(
                                text = if (human.isReady) "রেডি ✓" else "READY",
                                icon = if (human.isReady) null else Icons.Filled.Check,
                                onClick = onReady,
                                enabled = state.phase == GamePhase.ARRANGING && !human.isReady,
                                testTag = "game_ready_button"
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Single-Row 13 Cards (active group lifts up during showdown)
                    GroupedHandRow(
                        cards = human.cards,
                        selectedIndex = state.selectedCardIndex,
                        orderWarnings = state.orderWarnings,
                        activeShowdownGroup = if (state.phase == GamePhase.SHOWDOWN) state.showdownStep else -1,
                        interactionEnabled = state.phase == GamePhase.ARRANGING && !human.isReady,
                        onCardTapped = onCardTapped,
                        onSwapCards = onSwapCards,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OvalEmeraldTableCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val rimWidth = 10.dp.toPx()
        val inset = rimWidth / 2f
        val ovalW = size.width - rimWidth
        val ovalH = size.height - rimWidth
        if (ovalW <= 1f || ovalH <= 1f) return@Canvas

        // Outer soft drop shadow ring
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(0f, 6.dp.toPx()),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(size.width / 2f, size.height / 2f)
        )

        // Felt radial gradient inside oval
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(FeltCenter, FeltMid, FeltEdge),
                center = Offset(size.width * 0.5f, size.height * 0.42f),
                radius = maxOf(size.width, size.height) * 0.62f
            ),
            topLeft = Offset(inset, inset),
            size = Size(ovalW, ovalH),
            cornerRadius = CornerRadius(ovalW / 2f, ovalH / 2f)
        )

        // Dark charcoal bevel border
        drawRoundRect(
            color = FeltRim,
            topLeft = Offset(inset, inset),
            size = Size(ovalW, ovalH),
            cornerRadius = CornerRadius(ovalW / 2f, ovalH / 2f),
            style = Stroke(width = rimWidth)
        )

        // Inner subtle translucent white oval guide line
        val innerPadX = 22.dp.toPx()
        val innerPadY = 18.dp.toPx()
        if (size.width > innerPadX * 2 && size.height > innerPadY * 2) {
            drawRoundRect(
                color = FeltInnerLine,
                topLeft = Offset(innerPadX, innerPadY),
                size = Size(size.width - innerPadX * 2, size.height - innerPadY * 2),
                cornerRadius = CornerRadius(size.width / 2f, size.height / 2f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun OpponentSeatBadge(
    seat: PlayerSeat,
    isWinner: Boolean,
    showCardsBack: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "winner_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xBB091318),
            border = BorderStroke(
                width = if (isWinner) 2.5.dp else 1.2.dp,
                color = if (isWinner) GoldGlow.copy(alpha = pulseAlpha) else EmeraldBorder
            ),
            shadowElevation = if (isWinner) 10.dp else 3.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E3A34))
                        .border(1.2.dp, if (seat.isReady) EmeraldBright else GoldMain, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(seat.avatarInitial, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Text(seat.name, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp)
                Text(
                    text = HazariEngine.toBengaliDigits(seat.totalScore),
                    color = GoldLight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                )
                Text(
                    text = if (seat.isReady) "রেডি ✓" else "সাজাচ্ছে...",
                    color = if (seat.isReady) EmeraldBright else AmberWarn,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 10.sp
                )
            }
        }
        if (showCardsBack) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                repeat(4) { i ->
                    CardBackView(
                        modifier = Modifier
                            .size(width = 14.dp, height = 20.dp)
                            .rotate((i - 1.5f) * 6f),
                        cornerRadius = 2.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun ArrangingCenterTimer(
    secondsLeft: Int,
    readyCount: Int,
    waitingForOthers: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isUrgent = secondsLeft <= 10 && !waitingForOthers
    val infinite = rememberInfiniteTransition(label = "urgent_timer")
    val blinkAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "timer_alpha"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0x88000000),
            border = BorderStroke(
                width = 3.dp,
                color = when {
                    isUrgent -> UrgentRed
                    waitingForOthers -> EmeraldBright
                    else -> GoldGlow.copy(alpha = 0.85f)
                }
            ),
            modifier = Modifier
                .size(72.dp)
                .alpha(if (isUrgent) blinkAlpha else 1f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                val mins = secondsLeft / 60
                val secs = secondsLeft % 60
                val secsStr = secs.toString().padStart(2, '0')
                val formatted = "${HazariEngine.toBengaliDigits(mins)}:${
                    secsStr.map { ch ->
                        if (ch in '0'..'9') HazariEngine.toBengaliDigits(ch - '0') else ch.toString()
                    }.joinToString("")
                }"
                Text(
                    text = formatted,
                    color = when {
                        isUrgent -> UrgentRedLight
                        waitingForOthers -> EmeraldBright
                        else -> GoldLight
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0x80000000),
            border = BorderStroke(1.dp, if (waitingForOthers) EmeraldBright else EmeraldBorder)
        ) {
            Text(
                text = if (waitingForOthers) {
                    "রেডি: ${HazariEngine.toBengaliDigits(readyCount)}/৪ • অন্য খেলোয়াড়দের রেডির অপেক্ষায়..."
                } else {
                    "রেডি: ${HazariEngine.toBengaliDigits(readyCount)}/৪ • কার্ড ট্যাপ/ড্র্যাগ করুন"
                },
                color = if (waitingForOthers) GoldLight else EmeraldSoftText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ShowdownTableArena(
    showdown: ShowdownResult,
    seats: List<PlayerSeat>,
    flyingToWinner: Boolean,
    modifier: Modifier = Modifier
) {
    val winnerSeat = seats.firstOrNull { it.index == showdown.winnerSeatIndex }
    val flyProgress by animateFloatAsState(
        targetValue = if (flyingToWinner) 1f else 0f,
        animationSpec = tween(durationMillis = 680),
        label = "fly_progress"
    )
    val winnerTarget = when (showdown.winnerSeatIndex) {
        0 -> Offset(0f, 160f)
        1 -> Offset(-140f, 0f)
        2 -> Offset(0f, -150f)
        else -> Offset(140f, 0f)
    }

    Box(modifier = modifier) {
        // Showdown Group Header Pill in Center
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + scaleIn(spring()),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xCC041D14),
                border = BorderStroke(1.5.dp, GoldGlow),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "গ্রুপ ${HazariEngine.toBengaliDigits(showdown.groupIndex + 1)}/৪",
                        color = GoldLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    if (winnerSeat != null) {
                        Text(
                            text = "${winnerSeat.name} • ${showdown.winningHand.type.bnLabel}",
                            color = TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "+${HazariEngine.toBengaliDigits(showdown.totalTrickPoints)} পয়েন্ট",
                            color = EmeraldBright,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Seat 2 (Top)
        showdown.handsBySeat[2]?.let { cards ->
            ShowdownHandCluster(
                cards = cards,
                handLabel = showdown.evalsBySeat[2]?.type?.bnLabel ?: "",
                isWinner = showdown.winnerSeatIndex == 2,
                flyOffset = if (flyingToWinner) winnerTarget * flyProgress else Offset.Zero,
                fadeOut = if (flyingToWinner && showdown.winnerSeatIndex != 2) 1f - flyProgress else 1f,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 78.dp)
            )
        }

        // Seat 1 (Left)
        showdown.handsBySeat[1]?.let { cards ->
            ShowdownHandCluster(
                cards = cards,
                handLabel = showdown.evalsBySeat[1]?.type?.bnLabel ?: "",
                isWinner = showdown.winnerSeatIndex == 1,
                flyOffset = if (flyingToWinner) winnerTarget * flyProgress else Offset.Zero,
                fadeOut = if (flyingToWinner && showdown.winnerSeatIndex != 1) 1f - flyProgress else 1f,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 66.dp)
            )
        }

        // Seat 3 (Right)
        showdown.handsBySeat[3]?.let { cards ->
            ShowdownHandCluster(
                cards = cards,
                handLabel = showdown.evalsBySeat[3]?.type?.bnLabel ?: "",
                isWinner = showdown.winnerSeatIndex == 3,
                flyOffset = if (flyingToWinner) winnerTarget * flyProgress else Offset.Zero,
                fadeOut = if (flyingToWinner && showdown.winnerSeatIndex != 3) 1f - flyProgress else 1f,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 66.dp)
            )
        }

        // Seat 0 (Bottom - Human)
        showdown.handsBySeat[0]?.let { cards ->
            ShowdownHandCluster(
                cards = cards,
                handLabel = showdown.evalsBySeat[0]?.type?.bnLabel ?: "",
                isWinner = showdown.winnerSeatIndex == 0,
                flyOffset = if (flyingToWinner) winnerTarget * flyProgress else Offset.Zero,
                fadeOut = if (flyingToWinner && showdown.winnerSeatIndex != 0) 1f - flyProgress else 1f,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            )
        }
    }
}

@Composable
private fun ShowdownHandCluster(
    cards: List<PlayingCard>,
    handLabel: String,
    isWinner: Boolean,
    flyOffset: Offset,
    fadeOut: Float,
    modifier: Modifier = Modifier
) {
    val winnerScale by animateFloatAsState(
        targetValue = if (isWinner) 1.12f else 0.96f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "showdown_winner_scale"
    )
    Column(
        modifier = modifier
            .graphicsLayer {
                translationX = flyOffset.x
                translationY = flyOffset.y + if (isWinner && fadeOut >= 0.99f) -10f else 0f
                scaleX = winnerScale
                scaleY = winnerScale
                alpha = fadeOut
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy((-6).dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            cards.forEach { card ->
                PlayingCardView(
                    card = card,
                    isSelected = isWinner,
                    isCompact = true,
                    rankFontSize = 12.sp,
                    suitFontSize = 11.sp,
                    centerSuitSize = 17.sp,
                    cornerRadius = 6.dp,
                    modifier = Modifier.size(width = 38.dp, height = 56.dp)
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isWinner) GoldMain else Color(0xB3000000),
            border = BorderStroke(0.8.dp, if (isWinner) GoldLight else EmeraldBorder)
        ) {
            Text(
                text = handLabel,
                color = if (isWinner) GoldTextDark else TextWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun GroupedHandRow(
    cards: List<PlayingCard>,
    selectedIndex: Int?,
    orderWarnings: Set<Int>,
    activeShowdownGroup: Int = -1,
    interactionEnabled: Boolean,
    onCardTapped: (Int) -> Unit,
    onSwapCards: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (cards.size < 13) return

    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val cardGap: Dp = 1.5.dp
        // 13 cards together in one continuous row with 12 equal gaps
        val totalGaps = cardGap * 12
        val rawCardWidth = (maxWidth - totalGaps) / 13f
        val cardWidth = rawCardWidth.coerceIn(22.dp, 48.dp)
        val cardHeight = (cardWidth * 1.85f).coerceIn(58.dp, 88.dp)

        // Precompute exact X-start of each card slot in Px for smooth drag-and-drop hit testing
        val slotWidthPx = with(density) { cardWidth.toPx() }
        val cardGapPx = with(density) { cardGap.toPx() }
        val slotCentersPx = remember(slotWidthPx, cardGapPx) {
            var x = 0f
            List(13) {
                val center = x + slotWidthPx / 2f
                x += slotWidthPx + cardGapPx
                center
            }
        }
        val rowWidthPx = remember(slotCentersPx, slotWidthPx) {
            (slotCentersPx.lastOrNull() ?: 0f) + slotWidthPx / 2f
        }

        var draggedIndex by remember { mutableIntStateOf(-1) }
        var dragStartFingerX by remember { mutableFloatStateOf(0f) }
        var dragOffsetX by remember { mutableFloatStateOf(0f) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        var dropTargetIndex by remember { mutableIntStateOf(-1) }
        val currentOnSwapCards by rememberUpdatedState(onSwapCards)

        LaunchedEffect(interactionEnabled) {
            if (!interactionEnabled) {
                draggedIndex = -1
                dropTargetIndex = -1
                dragOffsetX = 0f
                dragOffsetY = 0f
            }
        }

        // Single horizontal row of ALL 13 cards with live sliding preview and exact insert-on-drop
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(with(density) { rowWidthPx.toDp() })
                .height(cardHeight + 28.dp)
                .pointerInput(interactionEnabled, slotCentersPx) {
                    if (!interactionEnabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val idx = findNearestSlot(startOffset.x, slotCentersPx)
                            if (idx in 0..12) {
                                draggedIndex = idx
                                dropTargetIndex = idx
                                dragStartFingerX = startOffset.x
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (draggedIndex != -1) {
                                change.consume()
                                dragOffsetX += dragAmount.x
                                dragOffsetY = (dragOffsetY + dragAmount.y).coerceIn(-44f, 12f)
                                val currFingerX = (dragStartFingerX + dragOffsetX)
                                    .coerceIn(slotWidthPx / 2f, rowWidthPx - slotWidthPx / 2f)
                                val target = findNearestSlot(currFingerX, slotCentersPx)
                                if (target in 0..12) {
                                    dropTargetIndex = target
                                }
                            }
                        },
                        onDragEnd = {
                            val from = draggedIndex
                            val to = dropTargetIndex
                            draggedIndex = -1
                            dropTargetIndex = -1
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            if (from in 0..12 && to in 0..12 && from != to) {
                                currentOnSwapCards(from, to)
                            }
                        },
                        onDragCancel = {
                            draggedIndex = -1
                            dropTargetIndex = -1
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                        }
                    )
                },
            contentAlignment = Alignment.BottomStart
        ) {
            val activeRange = HazariEngine.GROUP_RANGES.getOrNull(activeShowdownGroup)
            cards.forEachIndexed { idx, card ->
                key(card.id) {
                    val currentIdx by rememberUpdatedState(idx)
                    val isDragging = draggedIndex == idx
                    val isShowdownActiveCard = activeRange != null && idx in activeRange
                    val isShowdownAlreadyShown = activeRange != null && idx < activeRange.first
                    val isSelected = (selectedIndex == idx && draggedIndex == -1) || isShowdownActiveCard

                    // Compute live shifted slot so neighboring cards smoothly open the gap under your finger
                    val previewIdx = when {
                        draggedIndex == -1 -> idx
                        idx == draggedIndex -> dropTargetIndex.coerceIn(0, 12)
                        draggedIndex < dropTargetIndex && idx in (draggedIndex + 1)..dropTargetIndex -> idx - 1
                        draggedIndex > dropTargetIndex && idx in dropTargetIndex until draggedIndex -> idx + 1
                        else -> idx
                    }
                    val safePreviewIdx = previewIdx.coerceIn(0, slotCentersPx.lastIndex)
                    val targetX = slotCentersPx[safePreviewIdx] - slotWidthPx / 2f
                    val animatedX by animateFloatAsState(
                        targetValue = targetX,
                        animationSpec = spring(
                            stiffness = Spring.StiffnessMediumLow,
                            dampingRatio = 0.85f
                        ),
                        label = "card_slide_x"
                    )
                    val showdownLiftPx = with(density) { (-20).dp.toPx() }
                    val animatedShowdownY by animateFloatAsState(
                        targetValue = if (isShowdownActiveCard) showdownLiftPx else 0f,
                        animationSpec = spring(
                            stiffness = Spring.StiffnessMediumLow,
                            dampingRatio = 0.72f
                        ),
                        label = "card_showdown_lift_y"
                    )
                    val targetAlpha = when {
                        activeRange == null -> 1f
                        isShowdownActiveCard -> 1f
                        isShowdownAlreadyShown -> 0.42f
                        else -> 0.78f
                    }
                    val animatedAlpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = tween(250),
                        label = "card_showdown_alpha"
                    )

                    val safeIdx = idx.coerceIn(0, slotCentersPx.lastIndex)
                    val draggedX = (slotCentersPx[safeIdx] - slotWidthPx / 2f + dragOffsetX)
                        .coerceIn(-slotWidthPx * 0.2f, rowWidthPx - slotWidthPx * 0.8f)

                    val rankSp = if (cardWidth < 29.dp) 9.sp else 11.sp
                    val suitSp = if (cardWidth < 29.dp) 10.sp else 12.sp
                    val centerSp = if (cardWidth < 29.dp) 13.sp else 16.sp

                    PlayingCardView(
                        card = card,
                        isSelected = isSelected,
                        isDropTarget = false,
                        isDragging = isDragging,
                        isCompact = true,
                        rankFontSize = rankSp,
                        suitFontSize = suitSp,
                        centerSuitSize = centerSp,
                        cornerRadius = 4.dp,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (if (isDragging) draggedX else animatedX).roundToInt(),
                                    y = (if (isDragging) dragOffsetY - 16f else animatedShowdownY).roundToInt()
                                )
                            }
                            .alpha(animatedAlpha)
                            .zIndex(
                                when {
                                    isDragging -> 100f
                                    isShowdownActiveCard -> 60f + idx
                                    isSelected -> 40f
                                    else -> previewIdx.toFloat()
                                }
                            )
                            .size(width = cardWidth, height = cardHeight)
                            .clickable(enabled = interactionEnabled) { onCardTapped(currentIdx) }
                            .testTag("hand_card_$idx")
                    )
                }
            }
        }
    }
}

private fun findNearestSlot(x: Float, centers: List<Float>): Int {
    if (centers.isEmpty()) return -1
    var bestIdx = 0
    var bestDist = kotlin.math.abs(x - centers[0])
    for (i in 1 until centers.size) {
        val d = kotlin.math.abs(x - centers[i])
        if (d < bestDist) {
            bestDist = d
            bestIdx = i
        }
    }
    return bestIdx
}

@Composable
private fun ScoreNotePopupCard(
    roundNumber: Int,
    seats: List<PlayerSeat>,
    history: List<RoundScoreRecord>,
    onDismiss: () -> Unit
) {
    val sortedSeats = remember(seats) { seats.sortedByDescending { it.totalScore } }
    val recentHistory = remember(history) { history.takeLast(3) }
    val notePaperBg = Color(0xF8FFF8E1)
    val noteInk = Color(0xFF1B2B23)
    val noteMuted = Color(0xFF54685E)
    val noteRule = Color(0x40B8860B)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = notePaperBg,
        border = BorderStroke(1.5.dp, GoldMain),
        shadowElevation = 10.dp,
        modifier = Modifier
            .widthIn(min = 196.dp, max = 232.dp)
            .clickable(onClick = onDismiss)
            .testTag("score_note_popup")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = Color(0xFF9E6E00),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "ফলাফল নোট • রাঃ ${HazariEngine.toBengaliDigits(roundNumber)}",
                        color = noteInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0x26B8860B)
                ) {
                    Text(
                        text = "২ সেঃ",
                        color = Color(0xFF7D5600),
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = noteRule)

            sortedSeats.forEachIndexed { idx, seat ->
                val latestPts = history.lastOrNull()?.pointsBySeat?.get(seat.index) ?: seat.roundPoints
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = if (seat.isHuman) Color(0x1F0D9488) else Color.Transparent,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${HazariEngine.toBengaliDigits(idx + 1)}.",
                            color = if (idx == 0) Color(0xFFB45309) else noteMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                        Text(
                            text = seat.name + if (seat.isHuman) " *" else "",
                            color = noteInk,
                            fontWeight = if (idx == 0 || seat.isHuman) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "+${HazariEngine.toBengaliDigits(latestPts)}",
                            color = Color(0xFF047857),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = HazariEngine.toBengaliDigits(seat.totalScore),
                            color = noteInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (recentHistory.isNotEmpty()) {
                HorizontalDivider(thickness = 0.8.dp, color = noteRule)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "রাউন্ড হিসাব (মোট ${HazariEngine.toBengaliDigits(history.size)}টি)",
                        color = noteMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    recentHistory.forEach { record ->
                        val line = seats.sortedBy { it.index }.joinToString(" • ") { s ->
                            "${s.name.take(2)}:${HazariEngine.toBengaliDigits(record.pointsBySeat[s.index] ?: 0)}"
                        }
                        Text(
                            text = "রা${HazariEngine.toBengaliDigits(record.roundNumber)}: $line",
                            color = noteInk.copy(alpha = 0.88f),
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

