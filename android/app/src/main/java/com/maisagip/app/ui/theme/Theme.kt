package com.maisagip.app.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

val LocalMaisColors = staticCompositionLocalOf { LightMaisColors }

object MaisTheme {
    val colors: MaisColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMaisColors.current
}

private fun MaisColors.toScheme() = if (isDark) {
    darkColorScheme(
        primary = kernel,
        onPrimary = onKernel,
        primaryContainer = kernelSoft,
        onPrimaryContainer = ink,
        secondary = husk,
        onSecondary = onHusk,
        secondaryContainer = surfaceHigh,
        onSecondaryContainer = ink,
        tertiary = soil,
        onTertiary = background,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = inkMuted,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHigh,
        surfaceContainerLow = surface,
        outline = outline,
        outlineVariant = outline,
        error = error,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
    )
} else {
    lightColorScheme(
        primary = kernel,
        onPrimary = onKernel,
        primaryContainer = kernelSoft,
        onPrimaryContainer = ink,
        secondary = husk,
        onSecondary = onHusk,
        secondaryContainer = surfaceHigh,
        onSecondaryContainer = ink,
        tertiary = soil,
        onTertiary = onHusk,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = inkMuted,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHigh,
        surfaceContainerLow = surface,
        outline = outline,
        outlineVariant = outline,
        error = error,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
    )
}

@Composable
fun MaisagipTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkMaisColors else LightMaisColors
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    val reducedMotion = remember(context, inspection) {
        !inspection && runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    CompositionLocalProvider(LocalMaisColors provides colors, LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = colors.toScheme(),
            typography = MaisTypography,
            shapes = MaisShapes,
            content = content,
        )
    }
}
