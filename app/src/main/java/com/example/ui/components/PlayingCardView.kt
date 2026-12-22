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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.ui.theme.CardBackDeep
import com.example.ui.theme.CardBackMid
import com.example.ui.theme.CardBackTop
import com.example.ui.theme.CardBlack
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardBottom
import com.example.ui.theme.CardGoldInner
import com.example.ui.theme.CardMid
import com.example.ui.theme.CardRed
import com.example.ui.theme.CardRedHighlight
import com.example.ui.theme.CardRoyalBurgundy
import com.example.ui.theme.CardRoyalNavy
import com.example.ui.theme.CardTop
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain

@Composable
fun PlayingCardView(
    card: PlayingCard,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isDropTarget: Boolean = false,
    isDragging: Boolean = false,
    isCompact: Boolean = true,
    rankFontSize: TextUnit = if (isCompact) 11.sp else 14.sp,
    suitFontSize: TextUnit = if (isCompact) 12.sp else 16.sp,
    centerSuitSize: TextUnit = if (isCompact) 15.sp else 20.sp,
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
    val borderWidth = if (isHighlighted) 1.8.dp else 1.dp
    val inkColor = if (card.isRed) CardRed else CardBlack
    val accentColor = if (card.isRed) CardRoyalBurgundy else CardRoyalNavy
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
                elevation = if (isDragging) 14.dp else if (isSelected) 9.dp else 3.5.dp,
                shape = shape,
                ambientColor = if (isHighlighted) GoldGlow else Color.Black,
                spotColor = if (isHighlighted) GoldGlow else Color.Black
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to CardTop,
                        0.55f to CardMid,
                        1.0f to CardBottom
                    )
                )
            )
            .border(borderWidth, borderColor, shape)
    ) {
        val showBottomIndex = maxWidth >= 36.dp && maxHeight >= 52.dp
        val showCourtCrown = isCourt && maxHeight >= 46.dp

        // Luxury linen texture, gilded inner frame, royal sheen & corner filigree
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) return@Canvas

            // Glossy diagonal lacquer sheen on upper half
            val sheenPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.28f)
                lineTo(0f, h * 0.56f)
                close()
            }
            drawPath(
                path = sheenPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x66FFFFFF), Color(0x00FFFFFF)),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.8f, h * 0.55f)
                )
            )

            // Fine antique gold inner border frame
            val inset = (w * 0.085f).coerceIn(1.6.dp.toPx(), 3.2.dp.toPx())
            val innerW = w - inset * 2f
            val innerH = h - inset * 2f
            if (innerW > 4f && innerH > 4f) {
                val frameColor = if (isAce || isCourt) GoldMain.copy(alpha = 0.55f) else CardGoldInner
                drawRoundRect(
                    color = frameColor,
                    topLeft = Offset(inset, inset),
                    size = Size(innerW, innerH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(width = if (isAce) 0.9.dp.toPx() else 0.65.dp.toPx())
                )

                // Subtle royal tint panel inside court cards & Aces
                if (isAce) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                GoldLight.copy(alpha = 0.42f),
                                GoldMain.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 0.57f),
                            radius = innerW * 0.56f
                        ),
                        radius = innerW * 0.56f,
                        center = Offset(w * 0.5f, h * 0.57f)
                    )
                } else if (isCourt) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.13f),
                                GoldMain.copy(alpha = 0.09f),
                                accentColor.copy(alpha = 0.14f)
                            )
                        ),
                        topLeft = Offset(inset + 1f, h * 0.34f),
                        size = Size((innerW - 2f).coerceAtLeast(1f), h * 0.44f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = GoldMain.copy(alpha = 0.45f),
                        topLeft = Offset(inset + 1f, h * 0.34f),
                        size = Size((innerW - 2f).coerceAtLeast(1f), h * 0.44f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = 0.55.dp.toPx())
                    )
                } else {
                    // Subtle warm medallion glow behind number suit pip
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                (if (card.isRed) CardRedHighlight else accentColor).copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 0.62f),
                            radius = innerW * 0.46f
                        ),
                        radius = innerW * 0.46f,
                        center = Offset(w * 0.5f, h * 0.62f)
                    )
                }

                // Tiny gilded corner diamond accents (top-right and bottom-left)
                val dotR = (w * 0.032f).coerceIn(1.dp.toPx(), 1.8.dp.toPx())
                drawCircle(
                    color = GoldMain.copy(alpha = 0.65f),
                    radius = dotR,
                    center = Offset(w - inset - dotR * 1.4f, inset + dotR * 1.4f)
                )
                if (!showBottomIndex) {
                    drawCircle(
                        color = GoldMain.copy(alpha = 0.5f),
                        radius = dotR,
                        center = Offset(inset + dotR * 1.4f, h - inset - dotR * 1.4f)
                    )
                }
            }
        }

        // Top-left corner index (rank + crisp mini suit)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = if (isCompact) 2.5.dp else 4.dp, top = if (isCompact) 2.dp else 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((-3).dp)
        ) {
            Text(
                text = card.rank.label,
                color = inkColor,
                fontSize = rankFontSize,
                fontWeight = FontWeight.Black,
                lineHeight = rankFontSize
            )
            Text(
                text = card.suit.symbol,
                color = if (card.isRed) CardRedHighlight else inkColor,
                fontSize = (suitFontSize.value * 0.80f).sp,
                lineHeight = (suitFontSize.value * 0.80f).sp
            )
        }

        // Luxury center artwork (Crown for K/Q/J, gilded medallion Ace, or crisp deep-ink suit)
        if (isCourt && showCourtCrown) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showBottomIndex) 12.dp else 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-1).dp)
            ) {
                RoyalCrownEmblem(
                    isKing = card.rank == Rank.KING,
                    isQueen = card.rank == Rank.QUEEN,
                    accentColor = accentColor,
                    modifier = Modifier.size(width = 16.dp, height = 9.dp)
                )
                Text(
                    text = card.suit.symbol,
                    color = inkColor,
                    fontSize = (centerSuitSize.value * 0.90f).sp,
                    lineHeight = (centerSuitSize.value * 0.90f).sp
                )
            }
        } else if (isAce) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showBottomIndex) 11.dp else 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = card.suit.symbol,
                    color = GoldMain.copy(alpha = 0.55f),
                    fontSize = (centerSuitSize.value * 1.24f).sp,
                    lineHeight = (centerSuitSize.value * 1.24f).sp,
                    modifier = Modifier.alpha(0.65f)
                )
                Text(
                    text = card.suit.symbol,
                    color = inkColor,
                    fontSize = (centerSuitSize.value * 1.06f).sp,
                    lineHeight = (centerSuitSize.value * 1.06f).sp
                )
            }
        } else {
            Text(
                text = card.suit.symbol,
                color = inkColor,
                fontSize = centerSuitSize,
                lineHeight = centerSuitSize,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showBottomIndex) 12.dp else 6.dp)
            )
        }

        // Inverted bottom-right mini index on larger showdown / display cards
        if (showBottomIndex) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.5.dp, bottom = 2.dp)
                    .rotate(180f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-3).dp)
            ) {
                Text(
                    text = card.rank.label,
                    color = inkColor.copy(alpha = 0.85f),
                    fontSize = (rankFontSize.value * 0.68f).sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = (rankFontSize.value * 0.68f).sp
                )
                Text(
                    text = card.suit.symbol,
                    color = (if (card.isRed) CardRedHighlight else inkColor).copy(alpha = 0.85f),
                    fontSize = (suitFontSize.value * 0.58f).sp,
                    lineHeight = (suitFontSize.value * 0.58f).sp
                )
            }
        }
    }
}

@Composable
private fun RoyalCrownEmblem(
    isKing: Boolean,
    isQueen: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (isKing || isQueen) {
                moveTo(w * 0.08f, h * 0.92f)
                lineTo(w * 0.02f, h * 0.28f)
                lineTo(w * 0.28f, h * 0.58f)
                lineTo(w * 0.50f, if (isKing) h * 0.04f else h * 0.18f)
                lineTo(w * 0.72f, h * 0.58f)
                lineTo(w * 0.98f, h * 0.28f)
                lineTo(w * 0.92f, h * 0.92f)
                close()
            } else {
                // Jack royal diamond chevron emblem
                moveTo(w * 0.50f, h * 0.06f)
                lineTo(w * 0.88f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.94f)
                lineTo(w * 0.12f, h * 0.50f)
                close()
            }
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(GoldLight, GoldMain, GoldDark))
        )
        drawPath(
            path = path,
            color = accentColor.copy(alpha = 0.55f),
            style = Stroke(width = 0.6.dp.toPx())
        )
    }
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
            .background(
                Brush.linearGradient(
                    listOf(CardTop, CardBottom)
                )
            )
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
                .border(0.8.dp, GoldMain.copy(alpha = 0.85f), RoundedCornerShape((cornerRadius - 1.5.dp).coerceAtLeast(1.dp)))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 4f || h <= 4f) return@Canvas

                // Fine golden diagonal diamond guilloché lattice
                val step = (w * 0.34f).coerceAtLeast(4.dp.toPx())
                val gridColor = GoldLight.copy(alpha = 0.22f)
                var x = -h
                while (x < w + h) {
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x + h, h),
                        strokeWidth = 0.5.dp.toPx()
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(x + h, 0f),
                        end = Offset(x, h),
                        strokeWidth = 0.5.dp.toPx()
                    )
                    x += step
                }

                // Centered golden medallion diamond
                val cx = w / 2f
                val cy = h / 2f
                val rx = (w * 0.24f).coerceAtLeast(2.dp.toPx())
                val ry = (h * 0.16f).coerceAtLeast(2.dp.toPx())
                val diamond = Path().apply {
                    moveTo(cx, cy - ry)
                    lineTo(cx + rx, cy)
                    lineTo(cx, cy + ry)
                    lineTo(cx - rx, cy)
                    close()
                }
                drawPath(path = diamond, color = GoldMain.copy(alpha = 0.85f))
                drawCircle(
                    color = CardBackDeep,
                    radius = (rx * 0.45f).coerceAtLeast(1.dp.toPx()),
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
