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
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = OchreTertiary,
    onTertiary = OchreOnTertiary,
    tertiaryContainer = OchreContainer,
    onTertiaryContainer = OchreOnContainer,
    background = AlabasterBackground,
    onBackground = CharcoalOnBackground,
    surface = AlabasterSurface,
    onSurface = CharcoalOnBackground,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = SlateOnSurfaceVariant,
    surfaceContainerLowest = AlabasterCard,
    surfaceContainerLow = AlabasterSurfaceContainer,
    surfaceContainer = AlabasterSurfaceContainer,
    surfaceContainerHigh = AlabasterSurfaceVariant,
    outline = WarmOutline,
    error = ErrorRed,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = MintDarkPrimary,
    onPrimary = MintDarkOnPrimary,
    primaryContainer = MintDarkPrimaryContainer,
    onPrimaryContainer = MintDarkOnPrimaryContainer,
    secondary = CoralDarkSecondary,
    onSecondary = CoralDarkOnSecondary,
    secondaryContainer = CoralDarkContainer,
    onSecondaryContainer = CoralDarkOnContainer,
    tertiary = AmberDarkTertiary,
    onTertiary = AmberDarkOnTertiary,
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = AmberDarkOnContainer,
    background = ForestDarkBackground,
    onBackground = CreamOnDark,
    surface = ForestDarkSurface,
    onSurface = CreamOnDark,
    surfaceVariant = ForestDarkSurfaceVariant,
    onSurfaceVariant = SageOnDarkVariant,
    surfaceContainerLowest = ForestDarkSurface,
    surfaceContainerLow = ForestDarkSurfaceContainer,
    surfaceContainer = ForestDarkSurfaceContainer,
    surfaceContainerHigh = ForestDarkSurfaceVariant,
    outline = ForestDarkOutline
)

val ZabalduShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ZabalduTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZabalduTypography,
        shapes = ZabalduShapes,
        content = content
    )
}
