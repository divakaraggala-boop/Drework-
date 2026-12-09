package com.drestone.drework.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DreWorkColorScheme = lightColorScheme(
    primary = DreElectricBlue,
    onPrimary = DreWhite,
    primaryContainer = DreBlueTint,
    onPrimaryContainer = DreNavy,
    secondary = DreCyan,
    onSecondary = DreNavy,
    secondaryContainer = ColorTokens.CyanContainer,
    onSecondaryContainer = DreNavy,
    tertiary = DreNavySurface,
    onTertiary = DreWhite,
    background = DreCoolBg,
    onBackground = DreTextPrimary,
    surface = DreWhite,
    onSurface = DreTextPrimary,
    surfaceVariant = ColorTokens.SurfaceAlt,
    onSurfaceVariant = DreTextMuted,
    outline = DreCardBorder,
    error = DreRose,
    onError = DreWhite,
    errorContainer = DreRoseBg,
    onErrorContainer = ColorTokens.ErrorText,
)

private object ColorTokens {
    val CyanContainer = androidx.compose.ui.graphics.Color(0xFFD6F7FF)
    val SurfaceAlt = androidx.compose.ui.graphics.Color(0xFFEEF2F8)
    val ErrorText = androidx.compose.ui.graphics.Color(0xFF991B1B)
}

val DreWorkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun DreWorkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DreWorkColorScheme,
        typography = DreWorkTypography,
        shapes = DreWorkShapes,
        content = content,
    )
}
