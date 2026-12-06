package com.xappuep.familybudget.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.xappuep.familybudget.data.preferences.ThemeMode

private val LightColors =
    lightColorScheme(
        primary = TealPrimary,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCCFBF1),
        onPrimaryContainer = Color(0xFF134E4A),
        secondary = Color(0xFF0F766E),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCFBF1),
        onSecondaryContainer = Color(0xFF134E4A),
        tertiary = SavingsAmber,
        onTertiary = Color(0xFF422006),
        tertiaryContainer = Color(0xFFFEF3C7),
        onTertiaryContainer = Color(0xFF78350F),
        background = BgLight,
        onBackground = OnLight,
        surface = SurfaceLight,
        onSurface = OnLight,
        surfaceVariant = Color(0xFFE2E8F0),
        onSurfaceVariant = OnLightMuted,
        outline = Color(0xFF94A3B8),
        error = ExpenseRed,
        onError = Color.White,
    )

private val DarkColors =
    darkColorScheme(
        primary = TealPrimaryDark,
        onPrimary = TealOnPrimary,
        primaryContainer = TealContainer,
        onPrimaryContainer = OnTealContainer,
        secondary = TealPrimary,
        onSecondary = TealOnPrimary,
        secondaryContainer = TealContainer,
        onSecondaryContainer = OnTealContainer,
        tertiary = SavingsAmber,
        onTertiary = Color(0xFF422006),
        tertiaryContainer = Color(0xFF78350F),
        onTertiaryContainer = Color(0xFFFEF3C7),
        background = BgDark,
        onBackground = OnDark,
        surface = SurfaceDark,
        onSurface = OnDark,
        surfaceVariant = CardDark,
        onSurfaceVariant = OnDarkMuted,
        outline = Color(0xFF64748B),
        error = ExpenseRed,
        onError = Color.White,
    )

@Composable
fun FamilyBudgetTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

    // Keep status/navigation bar icon contrast aligned with the *app* theme,
    // not only the OS night mode (fixes dark icons on a forced dark scaffold).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
