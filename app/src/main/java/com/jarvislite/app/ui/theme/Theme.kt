package com.jarvislite.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalStarkHudTheme = staticCompositionLocalOf { true }

private val JarvisStarkDarkColorScheme = darkColorScheme(
    primary = StarkNeonCyan,
    onPrimary = StarkBgDeep,
    primaryContainer = StarkSurfaceElevated,
    onPrimaryContainer = StarkNeonCyan,
    secondary = StarkArcBlue,
    onSecondary = StarkBgDeep,
    secondaryContainer = StarkSurface,
    onSecondaryContainer = StarkTextPrimary,
    background = StarkBgDeep,
    onBackground = StarkTextPrimary,
    surface = StarkSurface,
    onSurface = StarkTextPrimary,
    surfaceVariant = StarkSurfaceElevated,
    onSurfaceVariant = StarkTextSecondary,
    outline = StarkBorderCyan,
    error = StarkCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF3B0D14),
    onErrorContainer = Color(0xFFFCA5A5)
)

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
fun JarvisLiteTheme(
    starkHud: Boolean = true,
    content: @Composable () -> Unit
) {
    val scheme = if (starkHud) JarvisStarkDarkColorScheme else JarvisLightColorScheme
    CompositionLocalProvider(LocalStarkHudTheme provides starkHud) {
        MaterialTheme(
            colorScheme = scheme,
            typography = JarvisTypography,
            content = content
        )
    }
}
