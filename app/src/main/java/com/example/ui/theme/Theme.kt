package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HazariDarkColorScheme = darkColorScheme(
    primary = GoldMain,
    onPrimary = GoldTextDark,
    primaryContainer = ModalEmerald,
    onPrimaryContainer = GoldLight,
    secondary = EmeraldBright,
    onSecondary = TextWhite,
    secondaryContainer = FeltEdge,
    onSecondaryContainer = EmeraldSoftText,
    tertiary = ReadyTop,
    onTertiary = GoldTextDark,
    background = BackdropEdge,
    onBackground = TextWhite,
    surface = ModalEmerald,
    onSurface = TextWhite,
    surfaceVariant = FeltMid,
    onSurfaceVariant = EmeraldSoftText,
    error = UrgentRed,
    onError = TextWhite,
    outline = GoldBorderSubtle
)

@Composable
fun HazariTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HazariDarkColorScheme,
        typography = HazariTypography,
        content = content
    )
}
