package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class FocusExtendedColors(
    val success: Color = EmeraldSuccess,
    val gold: Color = AmberGold,
    val errorAccent: Color = RoseError,
    val cardElevated: Color = SlateSurfaceElevated,
    val borderSubtle: Color = SlateSurfaceBorder,
    val isCyberpunk: Boolean = false
)

val LocalFocusColors = staticCompositionLocalOf { FocusExtendedColors() }

private val DarkSlateColorScheme = darkColorScheme(
    primary = PrimaryIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF282B5E),
    onPrimaryContainer = PrimaryIndigoBright,
    secondary = SecondaryTeal,
    onSecondary = Color(0xFF001F26),
    secondaryContainer = Color(0xFF0E3442),
    onSecondaryContainer = Color(0xFF67E8F9),
    tertiary = AmberGold,
    onTertiary = Color(0xFF1F1300),
    background = SlateBackground,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = SlateSurfaceBorder,
    error = RoseError,
    onError = Color.White
)

private val CyberpunkNeonColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF04131A),
    primaryContainer = Color(0xFF0B2B3C),
    onPrimaryContainer = NeonCyan,
    secondary = NeonMagenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF3E0B29),
    onSecondaryContainer = Color(0xFFFF8EC0),
    tertiary = NeonViolet,
    onTertiary = Color.White,
    background = NeonBackground,
    onBackground = TextPrimaryDark,
    surface = NeonSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NeonSurfaceElevated,
    onSurfaceVariant = Color(0xFFA5B4FC),
    outline = Color(0xFF2B2D6E),
    error = RoseError,
    onError = Color.White
)

private val LightSlateColorScheme = lightColorScheme(
    primary = PrimaryIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = SecondaryTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF083344),
    tertiary = AmberGold,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder,
    error = RoseError,
    onError = Color.White
)

@Composable
fun FocusStudyTheme(
    darkTheme: Boolean = true,
    cyberpunkNeon: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = darkTheme || cyberpunkNeon
    val colorScheme = when {
        cyberpunkNeon -> CyberpunkNeonColorScheme
        useDark -> DarkSlateColorScheme
        else -> LightSlateColorScheme
    }

    val extended = when {
        cyberpunkNeon -> FocusExtendedColors(
            success = Color(0xFF00F59B),
            gold = Color(0xFFFFD600),
            errorAccent = NeonMagenta,
            cardElevated = NeonSurfaceElevated,
            borderSubtle = Color(0xFF2B2D6E),
            isCyberpunk = true
        )
        useDark -> FocusExtendedColors(
            success = EmeraldSuccess,
            gold = AmberGold,
            errorAccent = RoseError,
            cardElevated = SlateSurfaceElevated,
            borderSubtle = SlateSurfaceBorder,
            isCyberpunk = false
        )
        else -> FocusExtendedColors(
            success = EmeraldSuccess,
            gold = AmberGold,
            errorAccent = RoseError,
            cardElevated = LightSurfaceElevated,
            borderSubtle = LightBorder,
            isCyberpunk = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDark
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalFocusColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
