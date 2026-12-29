package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorElevatedHighest = androidx.compose.ui.graphics.Color(0xFF252E3C)

private val JarvisColorScheme = darkColorScheme(
    primary = CrimsonCore,
    onPrimary = TextPrimary,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = CrimsonBright,
    secondary = StarkGold,
    onSecondary = ObsidianVoid,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldBright,
    tertiary = ArcOrange,
    onTertiary = ObsidianVoid,
    tertiaryContainer = ArcOrangeContainer,
    onTertiaryContainer = ArcOrangeBright,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = GraphiteDeep,
    onSurface = TextPrimary,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = GraphiteDeep,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteElevated,
    surfaceContainerHighest = ColorElevatedHighest,
    outline = GraphiteBorder,
    outlineVariant = GraphiteBorderStrong,
    error = CrimsonBright,
    onError = ObsidianVoid,
    errorContainer = CrimsonContainer,
    onErrorContainer = TextPrimary
)

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
