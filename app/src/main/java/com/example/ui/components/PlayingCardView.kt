package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
import com.example.ui.theme.CardBackDeep
import com.example.ui.theme.CardBackMid
import com.example.ui.theme.CardBackTop
import com.example.ui.theme.CardBlack
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardBottom
import com.example.ui.theme.CardGoldInner
import com.example.ui.theme.CardMid
import com.example.ui.theme.CardRed
import com.example.ui.theme.CardTop
import com.example.ui.theme.GoldGlow

@Composable
fun PlayingCardView(
    card: PlayingCard,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isDropTarget: Boolean = false,
    isDragging: Boolean = false,
    isCompact: Boolean = true,
    rankFontSize: TextUnit = if (isCompact) 14.sp else 17.sp,
    suitFontSize: TextUnit = if (isCompact) 11.sp else 13.5.sp,
    centerSuitSize: TextUnit = if (isCompact) 18.sp else 24.sp,
    cornerRadius: Dp = 7.dp
) {
    val liftY by animateDpAsState(
        targetValue = if (isSelected) (-9).dp else 0.dp,
        animationSpec = spring(stiffness = 500f),
        label = "card_lift"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.12f
            isSelected -> 1.05f
            isDropTarget -> 1.04f
            else -> 1f
        },
        animationSpec = spring(stiffness = 500f),
        label = "card_scale"
    )

    val isHighlighted = isDragging || isSelected || isDropTarget
    val borderColor = if (isHighlighted) GoldGlow else CardBorder
    val borderWidth = if (isHighlighted) 2.dp else 1.dp
    val inkColor = if (card.isRed) CardRed else CardBlack
    val isAce = card.rank == Rank.ACE
    val courtResId = when (card.rank) {
        Rank.JACK -> R.drawable.img_court_jack_1798294136557
        Rank.QUEEN -> R.drawable.img_court_queen_1798294136422
        Rank.KING -> R.drawable.img_court_king_1798294137510
        else -> null
    }
    val shape = RoundedCornerShape(cornerRadius)

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                translationY = liftY.toPx()
                scaleX = scale
                scaleY = scale
                rotationZ = if (isDragging) -3f else 0f
            }
            .shadow(
                elevation = if (isDragging) 14.dp else if (isSelected) 9.dp else 5.dp,
                shape = shape,
                ambientColor = if (isHighlighted) GoldGlow else Color.Black,
                spotColor = if (isHighlighted) GoldGlow else Color.Black
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to CardTop,
                        0.76f to CardMid,
                        1.0f to CardBottom
                    )
                )
            )
            .border(borderWidth, borderColor, shape)
    ) {
        val isTen = card.rank == Rank.TEN
        val effRankSize = if (isTen) (rankFontSize.value * 0.80f).sp else rankFontSize
        val showBottomIndex = !isCompact && maxWidth >= 46.dp && maxHeight >= 66.dp
        val showFullPipLayout = !isCompact && maxWidth >= 52.dp && maxHeight >= 70.dp
        val miniPipDp = (suitFontSize.value * 0.88f).dp.coerceIn(7.dp, 13.dp)

        // Court portrait artwork (Jack / Queen / King) using crisp bundled vintage engravings
        if (courtResId != null) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(courtResId)
            } else {
                null
            }
            val startInset = (maxWidth * 0.20f).coerceIn(5.dp, 14.dp)
            val topInset = (maxHeight * 0.14f).coerceIn(4.dp, 12.dp)
            val bottomInset = if (showBottomIndex) (maxHeight * 0.10f).coerceIn(3.dp, 8.dp) else 0.dp
            AsyncImage(
                model = courtResId,
                contentDescription = "${card.rank.label} portrait",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = startInset,
                        top = topInset,
                        end = 1.dp,
                        bottom = bottomInset
                    )
            )
        } else {
            // Razor-sharp vector suit pips (A-10) scaled for crisp clarity in hand & showdown
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 4f || h <= 4f) return@Canvas

                when {
                    isAce && showFullPipLayout -> drawClassicAce(
                        suit = card.suit,
                        inkColor = inkColor,
                        w = w,
                        h = h
                    )
                    showFullPipLayout -> drawStandardPips(
                        rankValue = card.rank.value,
                        suit = card.suit,
                        inkColor = inkColor,
                        w = w,
                        h = h
                    )
                    else -> {
                        // Bold, ultra-clear main suit emblem (offset slightly right/down like reference screenshot)
                        val cx = w * if (w < 36.dp.toPx()) 0.56f else 0.54f
                        val cy = h * if (h < 46.dp.toPx()) 0.62f else 0.58f
                        val maxR = minOf(w * 0.30f, h * 0.27f)
                        val r = maxR.coerceAtLeast(3.5.dp.toPx())
                        if (isAce && card.suit == Suit.SPADES) {
                            drawSuitPip(card.suit, Offset(cx, cy), r * 1.12f, CardBlack)
                            drawSuitPip(card.suit, Offset(cx, cy - r * 0.04f), r * 0.44f, CardTop)
                            drawSuitPip(card.suit, Offset(cx, cy - r * 0.03f), r * 0.28f, CardGoldInner)
                            drawSuitPip(card.suit, Offset(cx, cy - r * 0.02f), r * 0.14f, CardBlack)
                        } else {
                            drawSuitPip(card.suit, Offset(cx, cy), r, inkColor)
                        }
                    }
                }
            }
        }

        // Crisp Top-Left Corner Index (Classic Serif Rank + Vector Suit Pip)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(
                    start = if (isCompact) 2.2.dp else 3.5.dp,
                    top = if (isCompact) 1.5.dp else 2.5.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = card.rank.label,
                color = inkColor,
                fontSize = effRankSize,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (isTen) (-1.3).sp else (-0.2).sp,
                lineHeight = (effRankSize.value * 0.96f).sp,
                maxLines = 1,
                softWrap = false
            )
            Canvas(modifier = Modifier.size(miniPipDp)) {
                val r = minOf(size.width, size.height) * 0.46f
                drawSuitPip(card.suit, Offset(size.width / 2f, size.height / 2f), r, inkColor)
            }
        }

        // Inverted Bottom-Right Corner Index on large un-overlapped cards
        if (showBottomIndex) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 3.5.dp, bottom = 2.5.dp)
                    .rotate(180f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = card.rank.label,
                    color = inkColor,
                    fontSize = (effRankSize.value * 0.86f).sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (isTen) (-1.1).sp else (-0.2).sp,
                    lineHeight = (effRankSize.value * 0.82f).sp,
                    maxLines = 1,
                    softWrap = false
                )
                Canvas(modifier = Modifier.size((miniPipDp.value * 0.84f).dp)) {
                    val r = minOf(size.width, size.height) * 0.46f
                    drawSuitPip(card.suit, Offset(size.width / 2f, size.height / 2f), r, inkColor)
                }
            }
        }
    }
}

private fun DrawScope.drawClassicAce(
    suit: Suit,
    inkColor: Color,
    w: Float,
    h: Float
) {
    val cx = w * 0.50f
    val cy = h * 0.52f
    val r = (minOf(w, h) * 0.30f).coerceAtLeast(4.dp.toPx())
    if (suit == Suit.SPADES) {
        drawSuitPip(suit, Offset(cx, cy), r * 1.15f, CardBlack)
        drawSuitPip(suit, Offset(cx, cy - r * 0.04f), r * 0.50f, CardTop)
        drawSuitPip(suit, Offset(cx, cy - r * 0.03f), r * 0.34f, CardGoldInner)
        drawSuitPip(suit, Offset(cx, cy - r * 0.02f), r * 0.18f, CardBlack)
    } else {
        drawSuitPip(suit, Offset(cx, cy), r * 1.02f, inkColor)
    }
}

private fun DrawScope.drawStandardPips(
    rankValue: Int,
    suit: Suit,
    inkColor: Color,
    w: Float,
    h: Float
) {
    val L = 0.33f
    val C = 0.50f
    val R = 0.67f
    val T = 0.23f
    val M = 0.50f
    val B = 0.77f
    val U = 0.38f
    val D = 0.62f

    val pips: List<Triple<Float, Float, Boolean>> = when (rankValue) {
        2 -> listOf(Triple(C, T, false), Triple(C, B, true))
        3 -> listOf(Triple(C, T, false), Triple(C, M, false), Triple(C, B, true))
        4 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(L, B, true), Triple(R, B, true))
        5 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(C, M, false), Triple(L, B, true), Triple(R, B, true))
        6 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(L, M, false), Triple(R, M, false), Triple(L, B, true), Triple(R, B, true))
        7 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(C, 0.36f, false), Triple(L, M, false), Triple(R, M, false), Triple(L, B, true), Triple(R, B, true))
        8 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(C, 0.36f, false), Triple(L, M, false), Triple(R, M, false), Triple(C, 0.64f, true), Triple(L, B, true), Triple(R, B, true))
        9 -> listOf(Triple(L, 0.21f, false), Triple(R, 0.21f, false), Triple(L, U, false), Triple(R, U, false), Triple(C, M, false), Triple(L, D, true), Triple(R, D, true), Triple(L, 0.79f, true), Triple(R, 0.79f, true))
        10 -> listOf(Triple(L, 0.21f, false), Triple(R, 0.21f, false), Triple(C, 0.31f, false), Triple(L, U, false), Triple(R, U, false), Triple(L, D, true), Triple(R, D, true), Triple(C, 0.69f, true), Triple(L, 0.79f, true), Triple(R, 0.79f, true))
        else -> listOf(Triple(C, M, false))
    }

    val r = (w * if (rankValue >= 9) 0.088f else 0.105f).coerceAtLeast(2.dp.toPx())
    for ((nx, ny, inverted) in pips) {
        val center = Offset(w * nx, h * ny)
        if (inverted) {
            withTransform({ rotate(180f, pivot = center) }) {
                drawSuitPip(suit, center, r, inkColor)
            }
        } else {
            drawSuitPip(suit, center, r, inkColor)
        }
    }
}

private fun DrawScope.drawSuitPip(
    suit: Suit,
    center: Offset,
    r: Float,
    color: Color
) {
    val cx = center.x
    val cy = center.y
    val path = Path()
    when (suit) {
        Suit.DIAMONDS -> {
            path.moveTo(cx, cy - r * 1.15f)
            path.lineTo(cx + r * 0.86f, cy)
            path.lineTo(cx, cy + r * 1.15f)
            path.lineTo(cx - r * 0.86f, cy)
            path.close()
        }
        Suit.HEARTS -> {
            path.moveTo(cx, cy + r * 1.05f)
            path.cubicTo(cx - r * 1.25f, cy + r * 0.15f, cx - r * 1.16f, cy - r * 1.10f, cx, cy - r * 0.34f)
            path.cubicTo(cx + r * 1.16f, cy - r * 1.10f, cx + r * 1.25f, cy + r * 0.15f, cx, cy + r * 1.05f)
            path.close()
        }
        Suit.SPADES -> {
            path.moveTo(cx, cy - r * 1.12f)
            path.cubicTo(cx + r * 1.16f, cy - r * 0.14f, cx + r * 1.10f, cy + r * 0.72f, cx + r * 0.16f, cy + r * 0.42f)
            path.lineTo(cx + r * 0.36f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.36f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.16f, cy + r * 0.42f)
            path.cubicTo(cx - r * 1.10f, cy + r * 0.72f, cx - r * 1.16f, cy - r * 0.14f, cx, cy - r * 1.12f)
            path.close()
        }
        Suit.CLUBS -> {
            val lobe = r * 0.46f
            drawCircle(color = color, radius = lobe, center = Offset(cx, cy - r * 0.48f))
            drawCircle(color = color, radius = lobe, center = Offset(cx - r * 0.48f, cy + r * 0.08f))
            drawCircle(color = color, radius = lobe, center = Offset(cx + r * 0.48f, cy + r * 0.08f))
            path.moveTo(cx, cy - r * 0.05f)
            path.lineTo(cx + r * 0.36f, cy + r * 1.04f)
            path.lineTo(cx - r * 0.36f, cy + r * 1.04f)
            path.close()
        }
    }
    drawPath(path = path, color = color)
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 4.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(3.dp, shape)
            .clip(shape)
            .background(CardTop)
            .border(0.8.dp, CardBorder, shape)
            .padding(1.8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape((cornerRadius - 1.5.dp).coerceAtLeast(1.dp)))
                .background(
                    Brush.linearGradient(
                        listOf(CardBackTop, CardBackMid, CardBackDeep)
                    )
                )
                .border(0.8.dp, CardTop.copy(alpha = 0.9f), RoundedCornerShape((cornerRadius - 1.5.dp).coerceAtLeast(1.dp)))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 4f || h <= 4f) return@Canvas

                // Classic white diagonal diamond lattice like a Bicycle Rider Back
                val step = (w * 0.28f).coerceAtLeast(3.5.dp.toPx())
                val gridColor = CardTop.copy(alpha = 0.32f)
                var x = -h
                while (x < w + h) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x + h, h), strokeWidth = 0.5.dp.toPx())
                    drawLine(gridColor, Offset(x + h, 0f), Offset(x, h), strokeWidth = 0.5.dp.toPx())
                    x += step
                }

                // Centered classic ornate oval medallion
                val cx = w / 2f
                val cy = h / 2f
                val rx = (w * 0.28f).coerceAtLeast(2.dp.toPx())
                val ry = (h * 0.18f).coerceAtLeast(2.dp.toPx())
                drawOval(
                    color = CardTop.copy(alpha = 0.92f),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f)
                )
                drawOval(
                    color = CardBackMid,
                    topLeft = Offset(cx - rx * 0.72f, cy - ry * 0.72f),
                    size = Size(rx * 1.44f, ry * 1.44f)
                )
            }
        }
    }
}
