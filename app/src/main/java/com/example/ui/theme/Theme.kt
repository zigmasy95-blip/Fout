package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MafiaNoirColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = TextPrimary,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = CrimsonOnContainer,
    secondary = ChampagneGold,
    onSecondary = NoirObsidian,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldOnContainer,
    tertiary = DetectiveSapphire,
    onTertiary = NoirObsidian,
    tertiaryContainer = DetectiveContainer,
    onTertiaryContainer = TextPrimary,
    background = NoirObsidian,
    onBackground = TextPrimary,
    surface = NoirSurface,
    onSurface = TextPrimary,
    surfaceVariant = NoirSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = NoirBorder,
    error = DangerRed,
    onError = TextPrimary
)

val MafiaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun MafiaLiveTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MafiaNoirColorScheme,
        typography = MafiaTypography,
        shapes = MafiaShapes,
        content = content
    )
}
