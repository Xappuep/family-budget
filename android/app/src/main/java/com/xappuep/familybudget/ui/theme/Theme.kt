package com.xappuep.familybudget.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.xappuep.familybudget.data.preferences.ThemeMode

private val LightColors =
    lightColorScheme(
        primary = GreenPrimaryLight,
        onPrimary = GreenOnPrimaryLight,
        secondary = GreenSecondaryLight,
        surface = SurfaceLight,
        onSurface = OnSurfaceLight,
        background = SurfaceLight,
        onBackground = OnSurfaceLight,
    )

private val DarkColors =
    darkColorScheme(
        primary = GreenPrimaryDark,
        onPrimary = GreenOnPrimaryDark,
        secondary = GreenSecondaryDark,
        surface = SurfaceDark,
        onSurface = OnSurfaceDark,
        background = SurfaceDark,
        onBackground = OnSurfaceDark,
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
