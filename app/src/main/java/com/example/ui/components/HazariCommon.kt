package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BackdropCenter
import com.example.ui.theme.BackdropEdge
import com.example.ui.theme.BackdropMid
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.HudCircleBg
import com.example.ui.theme.HudCircleBorder
import com.example.ui.theme.ReadyBorder
import com.example.ui.theme.ReadyBottom
import com.example.ui.theme.ReadyMid
import com.example.ui.theme.ReadyTop
import com.example.ui.theme.TextWhite

fun feltBackdropBrush(): Brush = Brush.radialGradient(
    colors = listOf(BackdropCenter, BackdropMid, BackdropEdge)
)

@Composable
fun GoldMetallicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = "gold_button"
) {
    val brush = Brush.linearGradient(
        colors = if (enabled) listOf(GoldLight, GoldMain, GoldDark)
        else listOf(Color(0xFF6B7280), Color(0xFF4B5563))
    )
    Box(
        modifier = modifier
            .testTag(testTag)
            .defaultMinSize(minHeight = 48.dp)
            .shadow(if (enabled) 6.dp else 0.dp, RoundedCornerShape(14.dp), ambientColor = GoldMain)
            .clip(RoundedCornerShape(14.dp))
            .background(brush)
            .border(
                width = 1.dp,
                color = if (enabled) GoldLight.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) GoldTextDark else TextWhite.copy(alpha = 0.6f),
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) GoldTextDark else TextWhite.copy(alpha = 0.6f),
                    fontSize = 15.sp
                )
            )
        }
    }
}

@Composable
fun ReadyPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String = "ready_button"
) {
    val brush = Brush.verticalGradient(
        colors = if (enabled) listOf(ReadyTop, ReadyMid, ReadyBottom)
        else listOf(Color(0xFF4B5563), Color(0xFF374151))
    )
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp, minWidth = 96.dp)
            .shadow(if (enabled) 6.dp else 0.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(brush)
            .border(
                width = 2.dp,
                color = if (enabled) ReadyBorder else Color.White.copy(alpha = 0.25f),
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TextWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextWhite,
                    fontSize = 14.sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
}

@Composable
fun HudCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextWhite,
    bgColor: Color = HudCircleBg,
    borderColor: Color = HudCircleBorder,
    badgeCount: Int = 0,
    testTag: String = "hud_btn"
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Surface(
                shape = CircleShape,
                color = bgColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDC2626))
                        .border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = GoldMain.copy(alpha = 0.35f),
    backgroundColor: Color = Color(0x73000000),
    cornerRadius: Int = 24,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius.dp),
        color = backgroundColor,
        border = BorderStroke(1.2.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}
