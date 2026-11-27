package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CourtPieceColorScheme = darkColorScheme(
    primary = GoldRoyal,
    onPrimary = EmeraldAbyss,
    primaryContainer = EmeraldFeltBright,
    onPrimaryContainer = GoldChampagne,
    secondary = GoldChampagne,
    onSecondary = EmeraldAbyss,
    secondaryContainer = EmeraldCardSurface,
    onSecondaryContainer = CreamText,
    tertiary = TeamBSilver,
    onTertiary = EmeraldAbyss,
    background = EmeraldAbyss,
    onBackground = CreamText,
    surface = EmeraldDeep,
    onSurface = CreamText,
    surfaceVariant = EmeraldCardSurface,
    onSurfaceVariant = MutedSage,
    outline = GoldAntique,
    outlineVariant = EmeraldBorder,
    error = StatusOffline,
    onError = IvoryCard
)

private val CourtPieceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CourtPieceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CourtPieceColorScheme,
        typography = CourtPieceTypography,
        shapes = CourtPieceShapes,
        content = content
    )
}
