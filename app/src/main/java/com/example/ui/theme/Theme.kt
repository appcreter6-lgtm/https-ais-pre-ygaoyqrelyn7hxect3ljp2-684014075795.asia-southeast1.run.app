package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = BakeryOrangeBright,
    onPrimary = Color(0xFF2B1000),
    primaryContainer = PeachTintDark,
    onPrimaryContainer = Color(0xFFFFD8BD),
    secondary = CaramelAmber,
    onSecondary = Color(0xFF291700),
    secondaryContainer = Color(0xFF3E2A12),
    onSecondaryContainer = Color(0xFFFFDFB8),
    tertiary = FreshGreenDark,
    onTertiary = Color(0xFF003919),
    tertiaryContainer = Color(0xFF143821),
    onTertiaryContainer = Color(0xFFBCEFD0),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF332924),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0000),
    surfaceContainerLowest = Color(0xFF0F0C0B),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = Color(0xFF241E1A),
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF362C26)
)

private val LightColorScheme = lightColorScheme(
    primary = BakeryOrange,
    onPrimary = WarmWhite,
    primaryContainer = PeachTint,
    onPrimaryContainer = BakeryOrangeDeep,
    secondary = CaramelAmber,
    onSecondary = WarmWhite,
    secondaryContainer = Color(0xFFFFF3DC),
    onSecondaryContainer = Color(0xFF5E3700),
    tertiary = FreshGreen,
    onTertiary = WarmWhite,
    tertiaryContainer = FreshGreenContainer,
    onTertiaryContainer = Color(0xFF0B4F21),
    background = CreamBackground,
    onBackground = EspressoInk,
    surface = WarmWhite,
    onSurface = EspressoInk,
    surfaceVariant = SoftCreamSurface,
    onSurfaceVariant = CocoaMuted,
    outline = OutlineWarm,
    outlineVariant = Color(0xFFF0E4D8),
    error = StatusRed,
    onError = WarmWhite,
    surfaceContainerLowest = WarmWhite,
    surfaceContainerLow = Color(0xFFFFF9F3),
    surfaceContainer = SoftCreamSurface,
    surfaceContainerHigh = Color(0xFFFCEEE1),
    surfaceContainerHighest = Color(0xFFF7E4D3)
)

val KundanShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KundanBakersTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = KundanTypography,
        shapes = KundanShapes,
        content = content
    )
}
