package com.vidconvert.presentation.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// ── Custom deep violet + amber palette ────────────────────────────────────────
private val primaryViolet      = Color(0xFF7C3AED)   // vivid violet
private val primaryContainer   = Color(0xFF4C1D95)
private val onPrimary          = Color(0xFFFFFFFF)
private val secondary          = Color(0xFFF59E0B)   // amber accent
private val secondaryContainer = Color(0xFF92400E)
private val onSecondary        = Color(0xFF1C1917)
private val background         = Color(0xFF0F0A1E)   // deep space dark
private val surface            = Color(0xFF1A1033)
private val surfaceVariant     = Color(0xFF2D1F5E)
private val onBackground       = Color(0xFFF5F3FF)
private val onSurface          = Color(0xFFE9E5FF)
private val error              = Color(0xFFFF6B6B)

private val DarkColorScheme = darkColorScheme(
    primary          = primaryViolet,
    onPrimary        = onPrimary,
    primaryContainer = primaryContainer,
    secondary        = secondary,
    onSecondary      = onSecondary,
    secondaryContainer = secondaryContainer,
    background       = background,
    onBackground     = onBackground,
    surface          = surface,
    onSurface        = onSurface,
    surfaceVariant   = surfaceVariant,
    error            = error,
    outline          = Color(0xFF6D4AFF)
)

private val LightColorScheme = lightColorScheme(
    primary          = Color(0xFF6D28D9),
    onPrimary        = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDE9FE),
    secondary        = Color(0xFFD97706),
    onSecondary      = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFEF3C7),
    background       = Color(0xFFFAF9FF),
    onBackground     = Color(0xFF1C1033),
    surface          = Color(0xFFFFFFFF),
    onSurface        = Color(0xFF1C1033),
    surfaceVariant   = Color(0xFFEDE9FE),
    error            = Color(0xFFDC2626),
    outline          = Color(0xFF8B5CF6)
)

@Composable
fun AnyToMP4Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,   // Material You on Android 12+
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColorScheme
        else      -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view)
                .isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography  = AppTypography,
        content     = content
    )
}
