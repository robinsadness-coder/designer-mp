package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = Obsidian,
    onPrimary = Alabaster,
    primaryContainer = WarmTravertine,
    onPrimaryContainer = EspressoInk,
    secondary = ChampagneGold,
    onSecondary = Obsidian,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = EspressoInk,
    tertiary = DeepBronze,
    onTertiary = PureIvory,
    background = Alabaster,
    onBackground = EspressoInk,
    surface = Alabaster,
    onSurface = EspressoInk,
    surfaceVariant = WarmTravertine,
    onSurfaceVariant = MutedTaupe,
    surfaceContainerLowest = PureIvory,
    surfaceContainerLow = SoftParchment,
    surfaceContainer = WarmTravertine,
    outline = StoneBorder,
    outlineVariant = WarmTravertine,
    error = CrimsonSuspended,
    onError = PureIvory,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonSuspended
)

private val ColorErrorDark = androidx.compose.ui.graphics.Color(0xFFF2B8B5)

private val DarkColorScheme = darkColorScheme(
    primary = BrightChampagne,
    onPrimary = Obsidian,
    primaryContainer = DarkCharcoalCard,
    onPrimaryContainer = Alabaster,
    secondary = ChampagneGold,
    onSecondary = Obsidian,
    secondaryContainer = DarkCharcoalCard,
    onSecondaryContainer = BrightChampagne,
    tertiary = BrightChampagne,
    onTertiary = Obsidian,
    background = Obsidian,
    onBackground = Alabaster,
    surface = DarkObsidianSurface,
    onSurface = Alabaster,
    surfaceVariant = DarkCharcoalCard,
    onSurfaceVariant = StoneBorder,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = DarkObsidianSurface,
    surfaceContainer = DarkCharcoalCard,
    outline = DarkOutline,
    outlineVariant = DarkCharcoalCard,
    error = ColorErrorDark,
    onError = Obsidian,
    errorContainer = CrimsonSuspended,
    onErrorContainer = CrimsonContainer
)

val AtelierShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AtelierKurasiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AtelierTypography,
        shapes = AtelierShapes,
        content = content
    )
}
