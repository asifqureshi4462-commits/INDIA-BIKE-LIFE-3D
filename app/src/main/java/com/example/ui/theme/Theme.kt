package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GameColorScheme = darkColorScheme(
    primary = BrandGold,
    onPrimary = AsphaltObsidian,
    primaryContainer = BrandGoldDeep,
    onPrimaryContainer = IndiaWhite,
    secondary = BrandCrimson,
    onSecondary = IndiaWhite,
    secondaryContainer = BrandCrimsonDark,
    onSecondaryContainer = IndiaWhite,
    tertiary = BrandSkyCyan,
    onTertiary = AsphaltObsidian,
    background = AsphaltObsidian,
    onBackground = TextPrimary,
    surface = CarbonSlate,
    onSurface = TextPrimary,
    surfaceVariant = SteelPanel,
    onSurfaceVariant = TextSecondary,
    outline = StrokeGold,
    outlineVariant = StrokeSubtle,
)

private val GameShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun IndiaBikeLifeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GameColorScheme,
        typography = GameTypography,
        shapes = GameShapes,
        content = content,
    )
}
