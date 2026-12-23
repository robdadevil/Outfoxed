package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

// Outfoxed uses an intentional cozy parlor tabletop theme (deep forest felt + warm parchment cards)
private val OutfoxedColorScheme = darkColorScheme(
    primary = BrassGoldBright,
    onPrimary = EspressoInk,
    primaryContainer = ForestGreenLight,
    onPrimaryContainer = ParchmentCream,
    secondary = FoxRusset,
    onSecondary = ParchmentCream,
    secondaryContainer = FoxRussetDark,
    onSecondaryContainer = ParchmentCream,
    tertiary = SlateTeal,
    onTertiary = ParchmentCream,
    tertiaryContainer = SlateTealLight,
    onTertiaryContainer = EspressoInk,
    background = ForestGreenDeep,
    onBackground = ParchmentCream,
    surface = ParchmentCream,
    onSurface = EspressoInk,
    surfaceVariant = ParchmentWarm,
    onSurfaceVariant = WalnutMuted,
    outline = BrassGold,
    outlineVariant = ParchmentDark,
    error = ClueRed,
    onError = ParchmentCream,
    errorContainer = ClueRedLight,
    onErrorContainer = ClueRed,
)

val OutfoxedShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OutfoxedTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = OutfoxedColorScheme,
        typography = OutfoxedTypography,
        shapes = OutfoxedShapes,
        content = content,
    )
}
