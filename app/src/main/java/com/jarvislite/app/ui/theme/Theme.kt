package com.jarvislite.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JarvisLightColorScheme = lightColorScheme(
    primary = PrimaryCobalt,
    onPrimary = Color.White,
    primaryContainer = PrimaryCobaltContainer,
    onPrimaryContainer = OnPrimaryCobaltContainer,
    secondary = SecondarySlate,
    onSecondary = Color.White,
    secondaryContainer = SecondarySlateContainer,
    onSecondaryContainer = TextPrimary,
    background = BackgroundLight,
    onBackground = TextPrimary,
    surface = SurfaceLight,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondary,
    outline = OutlineLight,
    error = KillSwitchCrimson,
    onError = Color.White,
    errorContainer = KillSwitchCrimsonBg,
    onErrorContainer = KillSwitchCrimson
)

@Composable
fun JarvisLiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisLightColorScheme,
        typography = JarvisTypography,
        content = content
    )
}
