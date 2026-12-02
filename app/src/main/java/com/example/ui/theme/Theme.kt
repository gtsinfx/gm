package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GoogleLightColorScheme = lightColorScheme(
    primary = CyanAccent,
    onPrimary = OnCyan,
    primaryContainer = CyanMuted,
    onPrimaryContainer = TextPrimary,
    secondary = IndigoAi,
    onSecondary = Color.White,
    secondaryContainer = IndigoBg,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldValid,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldBg,
    onTertiaryContainer = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = MidnightPanel,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = TextSecondary,
    outline = BorderHairline,
    outlineVariant = BorderBright,
    error = CrimsonDanger,
    onError = Color.White,
    errorContainer = CrimsonBg,
    onErrorContainer = TextPrimary
)

private val GeoAsnShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GeoAsnTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GoogleLightColorScheme,
        typography = GeoAsnTypography,
        shapes = GeoAsnShapes,
        content = content
    )
}
