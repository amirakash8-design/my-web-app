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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.CardRoyalNavy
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
    rankFontSize: TextUnit = if (isCompact) 11.5.sp else 14.5.sp,
    suitFontSize: TextUnit = if (isCompact) 10.sp else 13.sp,
    centerSuitSize: TextUnit = if (isCompact) 16.sp else 22.sp,
    cornerRadius: Dp = 6.dp
) {
    val liftY by animateDpAsState(
        targetValue = if (isSelected) (-9).dp else 0.dp,
        animationSpec = spring(stiffness = 500f),
        label = "card_lift"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.14f
            isSelected -> 1.05f
            isDropTarget -> 1.04f
            else -> 1f
        },
        animationSpec = spring(stiffness = 500f),
        label = "card_scale"
    )

    val isHighlighted = isDragging || isSelected || isDropTarget
    val borderColor = if (isHighlighted) GoldGlow else CardBorder
    val borderWidth = if (isHighlighted) 2.dp else 0.9.dp
    val inkColor = if (card.isRed) CardRed else CardBlack
    val isAce = card.rank == Rank.ACE
    val isCourt = card.rank == Rank.KING || card.rank == Rank.QUEEN || card.rank == Rank.JACK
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
                elevation = if (isDragging) 14.dp else if (isSelected) 9.dp else 4.dp,
                shape = shape,
                ambientColor = if (isHighlighted) GoldGlow else Color.Black,
                spotColor = if (isHighlighted) GoldGlow else Color.Black
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to CardTop,
                        0.7f to CardMid,
                        1.0f to CardBottom
                    )
                )
            )
            .border(borderWidth, borderColor, shape)
    ) {
        val showBottomIndex = maxWidth >= 36.dp && maxHeight >= 52.dp
        val showMultiPips = maxWidth >= 28.dp && maxHeight >= 44.dp
        val isTen = card.rank == Rank.TEN
        val effRankSize = if (isTen) (rankFontSize.value * 0.86f).sp else rankFontSize

        // Classic Bicycle / Standard Casino Deck Artwork Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas

            when {
                isCourt -> drawClassicCourtCard(
                    rank = card.rank,
                    suit = card.suit,
                    inkColor = inkColor,
                    w = w,
                    h = h
                )
                isAce -> drawClassicAce(
                    suit = card.suit,
                    inkColor = inkColor,
                    w = w,
                    h = h
                )
                showMultiPips -> drawStandardPips(
                    rankValue = card.rank.value,
                    suit = card.suit,
                    inkColor = inkColor,
                    w = w,
                    h = h
                )
                else -> {
                    val r = (w * 0.24f).coerceAtLeast(3.dp.toPx())
                    drawSuitPip(card.suit, Offset(w * 0.52f, h * 0.62f), r, inkColor)
                }
            }
        }

        // Crisp Top-Left Corner Index (Classic serif rank + bold suit pip)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(
                    start = if (isCompact) 2.2.dp else 3.5.dp,
                    top = if (isCompact) 1.5.dp else 2.5.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((-2.5).dp)
        ) {
            Text(
                text = card.rank.label,
                color = inkColor,
                fontSize = effRankSize,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = if (isTen) (-1.1).sp else (-0.3).sp,
                lineHeight = effRankSize
            )
            Text(
                text = card.suit.symbol,
                color = inkColor,
                fontSize = (suitFontSize.value * 0.85f).sp,
                lineHeight = (suitFontSize.value * 0.85f).sp
            )
        }

        // Crisp Inverted Bottom-Right Corner Index on larger cards
        if (showBottomIndex) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.5.dp, bottom = 1.5.dp)
                    .rotate(180f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-2.5).dp)
            ) {
                Text(
                    text = card.rank.label,
                    color = inkColor,
                    fontSize = (effRankSize.value * 0.82f).sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    letterSpacing = if (isTen) (-1.0).sp else (-0.2).sp,
                    lineHeight = (effRankSize.value * 0.82f).sp
                )
                Text(
                    text = card.suit.symbol,
                    color = inkColor,
                    fontSize = (suitFontSize.value * 0.72f).sp,
                    lineHeight = (suitFontSize.value * 0.72f).sp
                )
            }
        }
    }
}

/**
 * Draws the classic thin-black-framed, double-headed royal illustration (red, royal yellow,
 * black ink, crisp white) inspired directly by the user's attached King of Diamonds deck.
 */
private fun DrawScope.drawClassicCourtCard(
    rank: Rank,
    suit: Suit,
    inkColor: Color,
    w: Float,
    h: Float
) {
    val frameLeft = w * 0.20f
    val frameRight = w * 0.80f
    val frameTop = h * 0.14f
    val frameBottom = h * 0.86f
    val fw = (frameRight - frameLeft).coerceAtLeast(6f)
    val fh = (frameBottom - frameTop).coerceAtLeast(10f)
    val strokeW = (w * 0.018f).coerceIn(0.6.dp.toPx(), 1.1.dp.toPx())

    // Draw top upright half and bottom 180-degree mirrored half inside the crisp frame
    drawRoyalHalf(rank, suit, inkColor, frameLeft, frameTop, fw, fh / 2f, strokeW)
    withTransform({
        rotate(degrees = 180f, pivot = Offset(w * 0.5f, h * 0.5f))
    }) {
        drawRoyalHalf(rank, suit, inkColor, frameLeft, frameTop, fw, fh / 2f, strokeW)
    }

    // Crisp classic black dividing & framing box
    drawRect(
        color = CardRoyalNavy,
        topLeft = Offset(frameLeft, frameTop),
        size = Size(fw, fh),
        style = Stroke(width = strokeW)
    )
}

private fun DrawScope.drawRoyalHalf(
    rank: Rank,
    suit: Suit,
    inkColor: Color,
    left: Float,
    top: Float,
    fw: Float,
    halfH: Float,
    strokeW: Float
) {
    val royalRed = CardRed
    val royalYellow = CardGoldInner
    val ink = CardBlack
    val bottom = top + halfH

    // Pure white interior behind figure
    drawRect(color = CardTop, topLeft = Offset(left, top), size = Size(fw, halfH))

    // Mini inner suit pip on the upper-left inside the royal frame (just like the reference K♦)
    drawSuitPip(
        suit = suit,
        center = Offset(left + fw * 0.18f, top + halfH * 0.24f),
        r = (fw * 0.15f).coerceAtLeast(1.6.dp.toPx()),
        color = inkColor
    )

    // Royal robe / tunic block (classic red + yellow + black patterned mantle)
    val robeTop = top + halfH * 0.44f
    val robeH = (bottom - robeTop).coerceAtLeast(2f)

    // Right shoulder/weapon pole in royal red & gold (like K♦ axe shaft)
    drawRect(
        color = royalRed,
        topLeft = Offset(left + fw * 0.78f, top + halfH * 0.16f),
        size = Size(fw * 0.13f, halfH * 0.84f)
    )
    drawRect(
        color = ink,
        topLeft = Offset(left + fw * 0.78f, top + halfH * 0.16f),
        size = Size(fw * 0.13f, halfH * 0.84f),
        style = Stroke(width = strokeW * 0.65f)
    )
    // Axe / scepter blade accent
    val blade = Path().apply {
        moveTo(left + fw * 0.78f, top + halfH * 0.30f)
        lineTo(left + fw * 0.66f, top + halfH * 0.22f)
        lineTo(left + fw * 0.66f, top + halfH * 0.44f)
        lineTo(left + fw * 0.78f, top + halfH * 0.40f)
        close()
    }
    drawPath(blade, color = if (rank == Rank.KING) royalYellow else royalRed)
    drawPath(blade, color = ink, style = Stroke(width = strokeW * 0.55f))

    // Main tunic fill (vibrant red left, yellow center sash, black trim panel)
    val tunic = Path().apply {
        moveTo(left + fw * 0.08f, bottom)
        lineTo(left + fw * 0.16f, robeTop + robeH * 0.10f)
        lineTo(left + fw * 0.48f, robeTop)
        lineTo(left + fw * 0.80f, robeTop + robeH * 0.14f)
        lineTo(left + fw * 0.86f, bottom)
        close()
    }
    drawPath(tunic, color = royalRed)

    // Classic yellow patterned center collar/panel
    val yellowBand = Path().apply {
        moveTo(left + fw * 0.32f, robeTop + robeH * 0.05f)
        lineTo(left + fw * 0.66f, robeTop + robeH * 0.08f)
        lineTo(left + fw * 0.74f, bottom)
        lineTo(left + fw * 0.26f, bottom)
        close()
    }
    drawPath(yellowBand, color = royalYellow)

    // Crisp black royal shoulder lapels / geometric diamond accents
    val leftLapel = Path().apply {
        moveTo(left + fw * 0.12f, bottom)
        lineTo(left + fw * 0.22f, robeTop + robeH * 0.24f)
        lineTo(left + fw * 0.42f, robeTop + robeH * 0.56f)
        lineTo(left + fw * 0.28f, bottom)
        close()
    }
    drawPath(leftLapel, color = ink)

    val centerDiamond = Path().apply {
        moveTo(left + fw * 0.52f, robeTop + robeH * 0.24f)
        lineTo(left + fw * 0.64f, robeTop + robeH * 0.58f)
        lineTo(left + fw * 0.52f, robeTop + robeH * 0.90f)
        lineTo(left + fw * 0.40f, robeTop + robeH * 0.58f)
        close()
    }
    drawPath(centerDiamond, color = royalRed)
    drawPath(centerDiamond, color = CardTop, style = Stroke(width = strokeW * 0.7f))

    // Outline the tunic cleanly in crisp black ink
    drawPath(tunic, color = ink, style = Stroke(width = strokeW * 0.75f))

    // Head (classic white face profile with ink outline)
    val headCenter = Offset(left + fw * 0.49f, top + halfH * 0.31f)
    val headRx = fw * 0.16f
    val headRy = halfH * 0.16f
    drawOval(
        color = CardTop,
        topLeft = Offset(headCenter.x - headRx, headCenter.y - headRy),
        size = Size(headRx * 2f, headRy * 2f)
    )
    drawOval(
        color = ink,
        topLeft = Offset(headCenter.x - headRx, headCenter.y - headRy),
        size = Size(headRx * 2f, headRy * 2f),
        style = Stroke(width = strokeW * 0.7f)
    )

    // Hair / Beard ink detail
    drawRect(
        color = ink,
        topLeft = Offset(headCenter.x + headRx * 0.45f, headCenter.y - headRy * 0.35f),
        size = Size(headRx * 0.58f, headRy * 1.45f)
    )
    if (rank == Rank.KING) {
        drawArc(
            color = ink,
            startAngle = 10f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(headCenter.x - headRx * 0.75f, headCenter.y + headRy * 0.05f),
            size = Size(headRx * 1.25f, headRy * 0.9f),
            style = Stroke(width = strokeW * 0.7f)
        )
    }
    // Crisp eye dot
    drawCircle(
        color = ink,
        radius = (fw * 0.025f).coerceAtLeast(0.7f),
        center = Offset(headCenter.x - headRx * 0.25f, headCenter.y - headRy * 0.12f)
    )

    // Royal Crown (K/Q) or Cap (J) in vivid yellow with black ink outline
    val crownPath = Path().apply {
        val cLeft = left + fw * 0.30f
        val cRight = left + fw * 0.68f
        val cBase = top + halfH * 0.19f
        val cTop = top + halfH * 0.04f
        if (rank == Rank.KING || rank == Rank.QUEEN) {
            moveTo(cLeft, cBase)
            lineTo(cLeft - fw * 0.03f, cTop + (cBase - cTop) * 0.28f)
            lineTo(cLeft + fw * 0.10f, cTop + (cBase - cTop) * 0.55f)
            lineTo((cLeft + cRight) * 0.5f, cTop)
            lineTo(cRight - fw * 0.10f, cTop + (cBase - cTop) * 0.55f)
            lineTo(cRight + fw * 0.03f, cTop + (cBase - cTop) * 0.28f)
            lineTo(cRight, cBase)
            close()
        } else {
            // Jack classic flat royal cap with red plume band
            moveTo(cLeft, cBase)
            lineTo(cLeft - fw * 0.02f, cTop + (cBase - cTop) * 0.45f)
            lineTo(cRight + fw * 0.05f, cTop + (cBase - cTop) * 0.20f)
            lineTo(cRight, cBase)
            close()
        }
    }
    drawPath(crownPath, color = if (rank == Rank.JACK) royalRed else royalYellow)
    drawPath(crownPath, color = ink, style = Stroke(width = strokeW * 0.7f))

    // Crown jeweled red band
    drawRect(
        color = if (rank == Rank.JACK) royalYellow else royalRed,
        topLeft = Offset(left + fw * 0.32f, top + halfH * 0.15f),
        size = Size(fw * 0.34f, halfH * 0.04f)
    )
}

private fun DrawScope.drawClassicAce(
    suit: Suit,
    inkColor: Color,
    w: Float,
    h: Float
) {
    val cx = w * 0.50f
    val cy = h * 0.52f
    val r = (w * 0.28f).coerceAtLeast(4.dp.toPx())
    if (suit == Suit.SPADES) {
        // Ornate classic Ace of Spades crest
        drawSuitPip(suit, Offset(cx, cy), r * 1.18f, CardBlack)
        drawSuitPip(suit, Offset(cx, cy - r * 0.04f), r * 0.55f, CardTop)
        drawSuitPip(suit, Offset(cx, cy - r * 0.03f), r * 0.40f, CardGoldInner)
        drawSuitPip(suit, Offset(cx, cy - r * 0.02f), r * 0.22f, CardBlack)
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
    // Normalized coordinates (x, y, inverted) inside the clean white pip field
    val L = 0.34f
    val C = 0.50f
    val R = 0.66f
    val T = 0.24f
    val M = 0.50f
    val B = 0.76f
    val U = 0.38f
    val D = 0.62f

    val pips: List<Triple<Float, Float, Boolean>> = when (rankValue) {
        2 -> listOf(Triple(C, T, false), Triple(C, B, true))
        3 -> listOf(Triple(C, T, false), Triple(C, M, false), Triple(C, B, true))
        4 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(L, B, true), Triple(R, B, true))
        5 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(C, M, false), Triple(L, B, true), Triple(R, B, true))
        6 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(L, M, false), Triple(R, M, false), Triple(L, B, true), Triple(R, B, true))
        7 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(C, 0.37f, false), Triple(L, M, false), Triple(R, M, false), Triple(L, B, true), Triple(R, B, true))
        8 -> listOf(Triple(L, T, false), Triple(R, T, false), Triple(C, 0.37f, false), Triple(L, M, false), Triple(R, M, false), Triple(C, 0.63f, true), Triple(L, B, true), Triple(R, B, true))
        9 -> listOf(Triple(L, 0.21f, false), Triple(R, 0.21f, false), Triple(L, U, false), Triple(R, U, false), Triple(C, M, false), Triple(L, D, true), Triple(R, D, true), Triple(L, 0.79f, true), Triple(R, 0.79f, true))
        10 -> listOf(Triple(L, 0.21f, false), Triple(R, 0.21f, false), Triple(C, 0.31f, false), Triple(L, U, false), Triple(R, U, false), Triple(L, D, true), Triple(R, D, true), Triple(C, 0.69f, true), Triple(L, 0.79f, true), Triple(R, 0.79f, true))
        else -> listOf(Triple(C, M, false))
    }

    val r = (w * if (rankValue >= 9) 0.088f else 0.105f).coerceAtLeast(1.8.dp.toPx())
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
            path.lineTo(cx + r * 0.85f, cy)
            path.lineTo(cx, cy + r * 1.15f)
            path.lineTo(cx - r * 0.85f, cy)
            path.close()
        }
        Suit.HEARTS -> {
            path.moveTo(cx, cy + r * 1.05f)
            path.cubicTo(cx - r * 1.25f, cy + r * 0.15f, cx - r * 1.15f, cy - r * 1.10f, cx, cy - r * 0.35f)
            path.cubicTo(cx + r * 1.15f, cy - r * 1.10f, cx + r * 1.25f, cy + r * 0.15f, cx, cy + r * 1.05f)
            path.close()
        }
        Suit.SPADES -> {
            path.moveTo(cx, cy - r * 1.12f)
            path.cubicTo(cx + r * 1.15f, cy - r * 0.15f, cx + r * 1.10f, cy + r * 0.72f, cx + r * 0.16f, cy + r * 0.42f)
            path.lineTo(cx + r * 0.36f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.36f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.16f, cy + r * 0.42f)
            path.cubicTo(cx - r * 1.10f, cy + r * 0.72f, cx - r * 1.15f, cy - r * 0.15f, cx, cy - r * 1.12f)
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
