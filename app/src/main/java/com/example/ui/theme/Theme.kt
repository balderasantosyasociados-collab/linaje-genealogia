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
    primary = SageEmeraldDark,
    onPrimary = Color(0xFF0A261A),
    primaryContainer = SageContainerDark,
    onPrimaryContainer = OnSageContainerDark,
    secondary = TerracottaDark,
    onSecondary = Color(0xFF3E150A),
    secondaryContainer = TerracottaContainerDark,
    onSecondaryContainer = OnTerracottaContainerDark,
    tertiary = GoldDark,
    onTertiary = Color(0xFF342204),
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = OnGoldContainerDark,
    background = ArchiveDarkBackground,
    onBackground = CreamInkDark,
    surface = ArchiveDarkSurface,
    onSurface = CreamInkDark,
    surfaceVariant = ArchiveDarkSurfaceVariant,
    onSurfaceVariant = SageInkMutedDark,
    outline = ArchiveDarkOutline,
    outlineVariant = Color(0xFF2C3630),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410)
)

private val LightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = Color.White,
    primaryContainer = ForestEmeraldContainer,
    onPrimaryContainer = OnForestEmeraldContainer,
    secondary = SiennaTerracotta,
    onSecondary = Color.White,
    secondaryContainer = SiennaContainer,
    onSecondaryContainer = OnSiennaContainer,
    tertiary = BurnishedGold,
    onTertiary = Color.White,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = OnGoldContainer,
    background = ParchmentBackground,
    onBackground = CharcoalInk,
    surface = ParchmentSurface,
    onSurface = CharcoalInk,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = SlateInkMuted,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineSubtle,
    error = ErrorCrimson,
    onError = Color.White
)

val LinajeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LinajeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LinajeTypography,
        shapes = LinajeShapes,
        content = content
    )
}
