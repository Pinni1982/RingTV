package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TvDarkColorScheme = darkColorScheme(
    primary = SecurityBlue,
    onPrimary = TextPrimary,
    primaryContainer = SecurityBlueContainer,
    onPrimaryContainer = SecurityBlueBright,
    secondary = LiveGreen,
    onSecondary = ObsidianBg,
    secondaryContainer = LiveGreenContainer,
    onSecondaryContainer = LiveGreen,
    tertiary = MotionAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = MotionAmberContainer,
    onTertiaryContainer = MotionAmber,
    error = AlertCrimson,
    onError = TextPrimary,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    outlineVariant = SlateSurfaceHighest,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun RingViewTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TvDarkColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
